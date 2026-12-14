package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.nazomocambique.config.AsaasProperties;

/** Cliente REST do Asaas. A API Key é enviada exclusivamente no header access_token. */
@Service
public class AsaasClient implements GatewayPagamento {

    /**
     * Quando ligado (ASAAS_DESATIVAR_NOTIFICACOES=true), os clientes do Asaas são criados/atualizados com
     * notificationDisabled=true: o Asaas deixa de mandar e-mail/SMS de cobrança e de pagamento confirmado, e quem avisa
     * o cliente é a própria loja (e-mails de pedido, ligados em Admin). Desligado por padrão.
     */
    @org.springframework.beans.factory.annotation.Value("${asaas.desativar-notificacoes:true}")
    private boolean desativarNotificacoes;

    /** Cliente que o Asaas acabou de devolver ainda recebe notificações? Então desliga (vale para clientes antigos). */
    private void silenciarCliente(Map<String,Object> cliente, String customerId) {
        if (!desativarNotificacoes || cliente == null || customerId == null || customerId.isBlank()) return;
        if (Boolean.TRUE.equals(cliente.get("notificationDisabled"))) return;
        Map<String,Object> corpo = new LinkedHashMap<>();
        corpo.put("notificationDisabled", true);
        http.put().uri("/customers/{id}", customerId).headers(h -> h.set("access_token", props.apiKey()))
            .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toBodilessEntity();
    }

    private static final Logger log = LoggerFactory.getLogger(AsaasClient.class);
    private static final ParameterizedTypeReference<Map<String,Object>> MAP = new ParameterizedTypeReference<>() {};
    private final AsaasProperties props;
    private final RestClient http;

    public AsaasClient(AsaasProperties props) {
        this.props = props;
        HttpClient jdk = HttpClient.newBuilder().connectTimeout(props.timeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdk);
        factory.setReadTimeout(props.timeout());
        this.http = RestClient.builder().baseUrl(props.baseUrl()).requestFactory(factory).build();
    }

    @Override public Pix criarPix(SolicitacaoPix s) { return criarPix(s, false); }

    /** Se a conta ainda não tem chave Pix, cria uma chave aleatória (EVP) e tenta de novo uma única vez. */
    private Pix criarPix(SolicitacaoPix s, boolean jaTentouCriarChave) {
        try {
            String customerReference = "NAZO-" + s.referencia();
            Map<String,Object> customerResp = localizarCliente(customerReference);
            if (customerResp == null) {
                Map<String,Object> customer = new LinkedHashMap<>();
                customer.put("name", s.nome() == null || s.nome().isBlank() ? "Cliente Nazo" : s.nome().trim());
                if (s.email() != null && !s.email().isBlank()) customer.put("email", s.email().trim());
                String cpf = s.cpf() == null ? "" : s.cpf().replaceAll("\\D", "");
                if (cpf.length() == 11 || cpf.length() == 14) customer.put("cpfCnpj", cpf);
                customer.put("externalReference", customerReference);
                if (desativarNotificacoes) customer.put("notificationDisabled", true);
                customerResp = http.post().uri("/customers")
                    .headers(h -> h.set("access_token", props.apiKey())).contentType(MediaType.APPLICATION_JSON)
                    .body(customer).retrieve().body(MAP);
            }
            String customerId = text(customerResp == null ? null : customerResp.get("id"));
            if (customerId.isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o cadastro do cliente.");
            silenciarCliente(customerResp, customerId);

            // Clientes já existentes no Asaas podem ter sido criados antes da coleta obrigatória do CPF.
            String cpfInformado = s.cpf() == null ? "" : s.cpf().replaceAll("\\D", "");
            String cpfNoAsaas = text(customerResp.get("cpfCnpj")).replaceAll("\\D", "");
            if ((cpfNoAsaas.length() != 11 && cpfNoAsaas.length() != 14)
                    && (cpfInformado.length() == 11 || cpfInformado.length() == 14)) {
                Map<String,Object> atualizacao = new LinkedHashMap<>();
                atualizacao.put("cpfCnpj", cpfInformado);
                http.put().uri("/customers/{id}", customerId)
                    .headers(h -> h.set("access_token", props.apiKey()))
                    .contentType(MediaType.APPLICATION_JSON).body(atualizacao).retrieve().toBodilessEntity();
            }

            Map<String,Object> payment = localizarCobranca(s.referencia());
            if (payment == null) {
                Map<String,Object> charge = new LinkedHashMap<>();
                charge.put("customer", customerId);
                charge.put("billingType", "PIX");
                charge.put("value", s.valor().setScale(2, RoundingMode.HALF_UP));
                charge.put("dueDate", LocalDate.now(ZoneId.of("America/Sao_Paulo")).toString());
                charge.put("description", s.descricao());
                charge.put("externalReference", s.referencia());
                payment = http.post().uri("/payments")
                    .headers(h -> h.set("access_token", props.apiKey())).contentType(MediaType.APPLICATION_JSON)
                    .body(charge).retrieve().body(MAP);
            }
            String id = text(payment == null ? null : payment.get("id"));
            if (id.isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o identificador da cobrança.");

            Map<String,Object> qr = http.get().uri("/payments/{id}/pixQrCode", id)
                .headers(h -> h.set("access_token", props.apiKey())).retrieve().body(MAP);
            String payload = text(qr == null ? null : qr.get("payload"));
            String encoded = text(qr == null ? null : qr.get("encodedImage"));
            if (payload.isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o Pix Copia e Cola.");
            OffsetDateTime expiry;
            try {
                String rawExpiry = text(qr.get("expirationDate"));
                try { expiry = OffsetDateTime.parse(rawExpiry); }
                catch (RuntimeException ignored) { expiry = LocalDateTime.parse(rawExpiry, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).atZone(ZoneId.of("America/Sao_Paulo")).toOffsetDateTime(); }
            } catch (RuntimeException ex) { expiry = OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")).plusMinutes(props.pixExpiracaoMinutos()); }
            return new Pix(id, text(payment.get("status")), payload, encoded, expiry);
        } catch (RestClientResponseException e) {
            if (!jaTentouCriarChave && semChavePix(e)) {
                log.warn("A conta Asaas não tem chave Pix; criando uma chave aleatória (EVP) e repetindo o pedido {}.", s.referencia());
                criarChaveEvp();
                return criarPix(s, true);
            }
            log.warn("Asaas recusou a cobrança do pedido {}: HTTP {} - {}", s.referencia(), e.getStatusCode().value(), resumo(e.getResponseBodyAsString()));
            throw new PagamentoIndisponivelException("Não foi possível gerar o Pix no Asaas. Confira os dados do cliente e tente novamente.", e);
        } catch (RestClientException e) {
            log.warn("Falha de comunicação com Asaas ao gerar Pix do pedido {}: {}", s.referencia(), e.getMessage());
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    private static boolean semChavePix(RestClientResponseException e) {
        String corpo = e.getResponseBodyAsString();
        return e.getStatusCode().value() == 400 && corpo != null && corpo.toLowerCase().contains("chave pix");
    }

    private void criarChaveEvp() {
        try {
            http.post().uri("/pix/addressKeys").headers(h -> h.set("access_token", props.apiKey()))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("type", "EVP")).retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            log.warn("Não foi possível criar a chave Pix EVP no Asaas: HTTP {} - {}", e.getStatusCode().value(), resumo(e.getResponseBodyAsString()));
            throw new PagamentoIndisponivelException("A conta Asaas não tem chave Pix e não foi possível criá-la automaticamente.", e);
        } catch (RestClientException e) {
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    /**
     * PUT /customers/{id} com os campos de contato vazios. Nome e CPF ficam (cobranças pagas dependem deles).
     * Cliente que não existe no Asaas (pedido nunca cobrado lá) é ignorado.
     */
    @Override public void apagarContatoDoCliente(String referenciaExterna) {
        try {
            Map<String,Object> cliente = localizarCliente(referenciaExterna);
            String customerId = text(cliente == null ? null : cliente.get("id"));
            if (customerId.isBlank()) return;
            Map<String,Object> corpo = new LinkedHashMap<>();
            for (String campo : List.of("email", "phone", "mobilePhone", "additionalEmails", "address", "addressNumber",
                    "complement", "province", "postalCode")) {
                corpo.put(campo, "");
            }
            corpo.put("notificationDisabled", true);
            http.put().uri("/customers/{id}", customerId).headers(h -> h.set("access_token", props.apiKey()))
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().toBodilessEntity();
        } catch (RestClientException e) { throw new PagamentoIndisponivelException("Não foi possível atualizar o cliente no Asaas.", e); }
    }

    private Map<String,Object> localizarCliente(String externalReference) {
        Map<String,Object> response = http.get().uri(uri -> uri.path("/customers").queryParam("externalReference", externalReference).build())
            .headers(h -> h.set("access_token", props.apiKey())).retrieve().body(MAP);
        return primeiro(response);
    }

    private Map<String,Object> localizarCobranca(String externalReference) {
        Map<String,Object> response = http.get().uri(uri -> uri.path("/payments").queryParam("externalReference", externalReference).build())
            .headers(h -> h.set("access_token", props.apiKey())).retrieve().body(MAP);
        return primeiro(response);
    }

    @SuppressWarnings("unchecked")
    private static Map<String,Object> primeiro(Map<String,Object> response) {
        if (response == null || !(response.get("data") instanceof List<?> data) || data.isEmpty()) return null;
        Object first = data.get(0);
        return first instanceof Map<?,?> map ? (Map<String,Object>) map : null;
    }

    /** Cliente do Asaas usado nas cobranças com cartão salvo: um fixo por conta (o token só vale para o cliente que o gerou). */
    private static String clienteDaConta(Long usuarioId) { return "NAZO-USR-" + usuarioId; }

    /** Localiza (ou cria) o cliente do Asaas pela referência externa e atualiza os dados de contato. Devolve o id do cliente. */
    private String garantirCliente(String customerReference, SolicitacaoCobranca s) {
        Map<String,Object> customerResp = localizarCliente(customerReference);
        if (customerResp == null) {
            Map<String,Object> customer = new LinkedHashMap<>();
            customer.put("name", s.nome() == null || s.nome().isBlank() ? "Cliente Nazo" : s.nome().trim());
            if (s.email() != null && !s.email().isBlank()) customer.put("email", s.email().trim());
            preencherDadosCliente(customer, s);
            customer.put("externalReference", customerReference);
                if (desativarNotificacoes) customer.put("notificationDisabled", true);
            customerResp = http.post().uri("/customers").headers(h -> h.set("access_token", props.apiKey()))
                .contentType(MediaType.APPLICATION_JSON).body(customer).retrieve().body(MAP);
        }
        String customerId = text(customerResp == null ? null : customerResp.get("id"));
        if (customerId.isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o cadastro do cliente.");
        silenciarCliente(customerResp, customerId);
        if (customerResp != null) {
            Map<String,Object> atualizacao = new LinkedHashMap<>();
            preencherDadosCliente(atualizacao, s);
            if (!atualizacao.isEmpty()) {
                http.put().uri("/customers/{id}", customerId).headers(h -> h.set("access_token", props.apiKey()))
                    .contentType(MediaType.APPLICATION_JSON).body(atualizacao).retrieve().toBodilessEntity();
            }
        }
        return customerId;
    }

    @Override public Cobranca criarCobrancaHospedada(SolicitacaoCobranca s) {
        return criarCobranca(s, "NAZO-" + s.referencia());
    }

    private Cobranca criarCobranca(SolicitacaoCobranca s, String customerReference) {
        try {
            String customerId = garantirCliente(customerReference, s);

            Map<String,Object> payment = localizarCobranca(s.referencia());
            if (payment == null) {
                Map<String,Object> charge = new LinkedHashMap<>();
                charge.put("customer", customerId);
                charge.put("billingType", s.billingType());
                charge.put("value", s.valor().setScale(2, RoundingMode.HALF_UP));
                charge.put("dueDate", s.vencimento().toString());
                charge.put("description", s.descricao());
                charge.put("externalReference", s.referencia());
                payment = http.post().uri("/payments").headers(h -> h.set("access_token", props.apiKey()))
                    .contentType(MediaType.APPLICATION_JSON).body(charge).retrieve().body(MAP);
            }
            String id = text(payment == null ? null : payment.get("id"));
            if (id.isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o identificador da cobrança.");
            return new Cobranca(id, text(payment.get("status")), text(payment.get("invoiceUrl")), text(payment.get("bankSlipUrl")));
        } catch (RestClientResponseException e) {
            log.warn("Asaas recusou a cobrança {} do pedido {}: HTTP {} - {}", s.billingType(), s.referencia(), e.getStatusCode().value(), resumo(e.getResponseBodyAsString()));
            throw new PagamentoIndisponivelException(motivoCobranca(e), e);
        } catch (RestClientException e) {
            log.warn("Falha de comunicação com Asaas ao gerar cobrança do pedido {}: {}", s.referencia(), e.getMessage());
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    /**
     * Cartão de crédito direto pela API: garante cliente e cobrança (mesma lógica da fatura hospedada, billingType
     * CREDIT_CARD) e então chama POST /payments/{id}/payWithCreditCard com os dados do cartão e do titular.
     * Se o cartão for recusado a cobrança continua PENDING, então o cliente pode tentar de novo no mesmo pedido.
     * Número, validade e CVV nunca vão para o log.
     */
    @Override public Pagamento pagarComCartao(SolicitacaoCartao s) {
        if (s.parcelamento() != null && s.parcelamento().vezes() > 1) {
            Map<String,Object> dados = new LinkedHashMap<>();
            dados.put("creditCard", dadosDoCartao(s));
            dados.put("creditCardHolderInfo", titularDoCartao(s));
            return pagarParcelado(s.cobranca(), "NAZO-" + s.cobranca().referencia(), dados, s.parcelamento(), s.ip());
        }
        Cobranca cobranca = criarCobrancaHospedada(s.cobranca());
        String situacao = cobranca.status();
        if ("CONFIRMED".equals(situacao) || "RECEIVED".equals(situacao)) {
            // Já estava paga (reenvio do formulário): não cobra duas vezes.
            return new Pagamento(cobranca.paymentId(), situacao, s.cobranca().referencia(), s.cobranca().valor().setScale(2, RoundingMode.HALF_UP));
        }
        try {
            Map<String,Object> body = new LinkedHashMap<>();
            body.put("creditCard", dadosDoCartao(s));
            body.put("creditCardHolderInfo", titularDoCartao(s));
            body.put("remoteIp", s.ip());
            return pagarCobrancaComCartao(cobranca.paymentId(), body, s.cobranca().referencia());
        } catch (RestClientResponseException e) {
            throw erroDeCartao(e, s.cobranca().referencia());
        } catch (RestClientException e) {
            log.warn("Falha de comunicação com Asaas ao pagar com cartão o pedido {}: {}", s.cobranca().referencia(), e.getMessage());
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    /**
     * Cartão salvo na carteira: a cobrança nasce no cliente fixo da conta (o mesmo que tokenizou o cartão) e é paga só
     * com o token (sem número nem CVV). Recusado: a cobrança continua PENDING e o cliente pode tentar outro cartão.
     */
    @Override public Pagamento pagarComCartaoSalvo(SolicitacaoCartaoSalvo s) {
        String referencia = s.cobranca().referencia();
        if (s.parcelamento() != null && s.parcelamento().vezes() > 1) {
            return pagarParcelado(s.cobranca(), clienteDaConta(s.usuarioId()), Map.of("creditCardToken", s.token()),
                s.parcelamento(), s.ip());
        }
        Cobranca cobranca = criarCobranca(s.cobranca(), clienteDaConta(s.usuarioId()));
        String situacao = cobranca.status();
        if ("CONFIRMED".equals(situacao) || "RECEIVED".equals(situacao)) {
            return new Pagamento(cobranca.paymentId(), situacao, referencia, s.cobranca().valor().setScale(2, RoundingMode.HALF_UP));
        }
        try {
            Map<String,Object> body = new LinkedHashMap<>();
            body.put("creditCardToken", s.token());
            body.put("remoteIp", s.ip());
            return pagarCobrancaComCartao(cobranca.paymentId(), body, referencia);
        } catch (RestClientResponseException e) {
            throw erroDeCartao(e, referencia);
        } catch (RestClientException e) {
            log.warn("Falha de comunicação com Asaas ao pagar com cartão salvo o pedido {}: {}", referencia, e.getMessage());
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    private static Map<String,Object> dadosDoCartao(SolicitacaoCartao s) {
        Map<String,Object> card = new LinkedHashMap<>();
        card.put("holderName", s.cartao().nome());
        card.put("number", s.cartao().numero());
        card.put("expiryMonth", s.cartao().mesValidade());
        card.put("expiryYear", s.cartao().anoValidade());
        card.put("ccv", s.cartao().cvv());
        return card;
    }

    private static Map<String,Object> titularDoCartao(SolicitacaoCartao s) {
        Map<String,Object> holder = new LinkedHashMap<>();
        holder.put("name", s.cobranca().nome() == null || s.cobranca().nome().isBlank() ? s.cartao().nome() : s.cobranca().nome().trim());
        holder.put("email", s.titularEmail());
        holder.put("cpfCnpj", somenteDigitos(s.titularCpf()));
        holder.put("postalCode", somenteDigitos(s.titularCep()));
        holder.put("addressNumber", s.titularNumero());
        if (s.titularComplemento() != null && !s.titularComplemento().isBlank()) holder.put("addressComplement", s.titularComplemento().trim());
        holder.put("mobilePhone", somenteDigitos(s.titularTelefone()));
        return holder;
    }

    /**
     * Cartão parcelado: o Asaas cria o parcelamento e cobra o cartão na mesma chamada (POST /payments com
     * installmentCount e totalValue). Recusado, nada fica gravado no Asaas e o cliente pode tentar de novo.
     * Se o pedido já tem cobrança paga, não cobra de novo; uma cobrança à vista pendente de uma tentativa anterior é
     * removida para não ficar uma fatura solta em aberto.
     */
    private Pagamento pagarParcelado(SolicitacaoCobranca c, String customerReference, Map<String,Object> dadosCartao,
            Parcelamento parcelamento, String ip) {
        String referencia = c.referencia();
        try {
            Map<String,Object> existente = localizarCobranca(referencia);
            if (existente != null) {
                String situacao = text(existente.get("status"));
                if ("CONFIRMED".equals(situacao) || "RECEIVED".equals(situacao)) {
                    BigDecimal valor = existente.get("value") instanceof Number n ? new BigDecimal(n.toString()).setScale(2, RoundingMode.HALF_UP) : null;
                    return new Pagamento(text(existente.get("id")), situacao, referencia, valor, text(existente.get("installment")));
                }
                if ("PENDING".equals(situacao) && text(existente.get("installment")).isBlank()) {
                    excluirCobrancaSemFalhar(text(existente.get("id")), referencia);
                }
            }
            String customerId = garantirCliente(customerReference, c);
            Map<String,Object> body = new LinkedHashMap<>();
            body.put("customer", customerId);
            body.put("billingType", "CREDIT_CARD");
            body.put("installmentCount", parcelamento.vezes());
            body.put("totalValue", parcelamento.total().setScale(2, RoundingMode.HALF_UP));
            body.put("dueDate", c.vencimento().toString());
            body.put("description", c.descricao());
            body.put("externalReference", referencia);
            body.putAll(dadosCartao);
            body.put("remoteIp", ip);
            Map<String,Object> r = http.post().uri("/payments").headers(h -> h.set("access_token", props.apiKey()))
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(MAP);
            if (r == null || text(r.get("id")).isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o resultado do pagamento.");
            BigDecimal valor = r.get("value") instanceof Number n ? new BigDecimal(n.toString()).setScale(2, RoundingMode.HALF_UP) : null;
            return new Pagamento(text(r.get("id")), text(r.get("status")), text(r.get("externalReference")), valor, text(r.get("installment")));
        } catch (RestClientResponseException e) {
            throw erroDeCartao(e, referencia);
        } catch (RestClientException e) {
            log.warn("Falha de comunicação com Asaas ao pagar parcelado o pedido {}: {}", referencia, e.getMessage());
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    private void excluirCobrancaSemFalhar(String paymentId, String referencia) {
        if (paymentId == null || paymentId.isBlank()) return;
        try {
            http.delete().uri("/payments/{id}", paymentId).headers(h -> h.set("access_token", props.apiKey()))
                .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.info("Não foi possível remover a cobrança pendente {} do pedido {}: {}", paymentId, referencia, e.getMessage());
        }
    }

    private Pagamento pagarCobrancaComCartao(String paymentId, Map<String,Object> body, String referencia) {
        Map<String,Object> r = http.post().uri("/payments/{id}/payWithCreditCard", paymentId)
            .headers(h -> h.set("access_token", props.apiKey())).contentType(MediaType.APPLICATION_JSON)
            .body(body).retrieve().body(MAP);
        if (r == null || text(r.get("id")).isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o resultado do pagamento.");
        BigDecimal value = r.get("value") instanceof Number n ? new BigDecimal(n.toString()).setScale(2, RoundingMode.HALF_UP) : null;
        return new Pagamento(text(r.get("id")), text(r.get("status")), text(r.get("externalReference")), value);
    }

    /** 400/422 do Asaas = cartão não aprovado (mensagem segura para o cliente); outros códigos = serviço com problema. */
    private PagamentoIndisponivelException erroDeCartao(RestClientResponseException e, String referencia) {
        int codigo = e.getStatusCode().value();
        log.warn("Asaas não aprovou o cartão do pedido {}: HTTP {}", referencia, codigo);
        if (codigo == 400 || codigo == 422) {
            return new CartaoRecusadoException(mensagemRecusa(e.getResponseBodyAsString()), e);
        }
        return new PagamentoIndisponivelException("Não foi possível processar o cartão agora. Tente novamente em instantes.", e);
    }

    /**
     * Guardar cartão: garante o cliente fixo da conta no Asaas e chama POST /creditCard/tokenizeCreditCard.
     * Número, validade e CVV nunca vão para o log; só o token, a bandeira e os 4 últimos dígitos voltam.
     */
    @Override public CartaoTokenizado tokenizarCartao(SolicitacaoTokenizacao s) {
        try {
            SolicitacaoCobranca contato = new SolicitacaoCobranca(null, BigDecimal.ZERO, "Cartão salvo", s.email(), s.nome(),
                s.cpf(), s.telefone(), s.cep(), s.endereco(), s.numero(), s.complemento(), s.bairro(), "CREDIT_CARD", LocalDate.now());
            String customerId = garantirCliente(clienteDaConta(s.usuarioId()), contato);

            Map<String,Object> card = new LinkedHashMap<>();
            card.put("holderName", s.cartao().nome());
            card.put("number", s.cartao().numero());
            card.put("expiryMonth", s.cartao().mesValidade());
            card.put("expiryYear", s.cartao().anoValidade());
            card.put("ccv", s.cartao().cvv());

            Map<String,Object> holder = new LinkedHashMap<>();
            holder.put("name", s.nome() == null || s.nome().isBlank() ? s.cartao().nome() : s.nome().trim());
            holder.put("email", s.email());
            holder.put("cpfCnpj", somenteDigitos(s.cpf()));
            holder.put("postalCode", somenteDigitos(s.cep()));
            holder.put("addressNumber", s.numero());
            if (s.complemento() != null && !s.complemento().isBlank()) holder.put("addressComplement", s.complemento().trim());
            holder.put("mobilePhone", somenteDigitos(s.telefone()));

            Map<String,Object> body = new LinkedHashMap<>();
            body.put("customer", customerId);
            body.put("creditCard", card);
            body.put("creditCardHolderInfo", holder);
            body.put("remoteIp", s.ip());

            Map<String,Object> r = http.post().uri("/creditCard/tokenizeCreditCard")
                .headers(h -> h.set("access_token", props.apiKey())).contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(MAP);
            String token = text(r == null ? null : r.get("creditCardToken"));
            if (token.isBlank()) throw new PagamentoIndisponivelException("O Asaas não retornou o token do cartão.");
            String finalCartao = somenteDigitos(text(r.get("creditCardNumber")));
            if (finalCartao.length() > 4) finalCartao = finalCartao.substring(finalCartao.length() - 4);
            if (finalCartao.length() < 4) {
                String numero = s.cartao().numero();
                finalCartao = numero.substring(numero.length() - 4);
            }
            return new CartaoTokenizado(token, nomeBandeira(text(r.get("creditCardBrand")), s.cartao()), finalCartao);
        } catch (RestClientResponseException e) {
            int codigo = e.getStatusCode().value();
            log.warn("Asaas não aceitou guardar o cartão da conta {}: HTTP {}", s.usuarioId(), codigo);
            if (codigo == 400 || codigo == 422) {
                throw new CartaoRecusadoException(mensagemRecusa(e.getResponseBodyAsString()), e);
            }
            throw new PagamentoIndisponivelException("Não foi possível guardar o cartão agora. Tente novamente em instantes.", e);
        } catch (RestClientException e) {
            log.warn("Falha de comunicação com Asaas ao guardar cartão da conta {}: {}", s.usuarioId(), e.getMessage());
            throw new PagamentoIndisponivelException("Não foi possível comunicar com o Asaas agora.", e);
        }
    }

    /** Nome amigável da bandeira (o Asaas manda MASTER, VISA, ELO...). Sem resposta útil, usa a detecção pelo número. */
    static String nomeBandeira(String doAsaas, com.example.nazomocambique.model.DadosCartao cartao) {
        String b = doAsaas == null ? "" : doAsaas.trim().toUpperCase();
        switch (b) {
            case "MASTER": case "MASTERCARD": return "Mastercard";
            case "VISA": return "Visa";
            case "ELO": return "Elo";
            case "AMEX": return "Amex";
            case "HIPERCARD": return "Hipercard";
            case "DINERS": return "Diners";
            default: break;
        }
        String detectada = cartao.bandeira();
        return detectada.isBlank() ? "Cartão" : detectada;
    }

    /** Pega a descrição do primeiro erro devolvido pelo Asaas (ex.: "Transação não autorizada...") para mostrar ao cliente. */
    static String mensagemRecusa(String corpo) {
        if (corpo != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"description\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(corpo);
            if (m.find()) {
                String d = m.group(1).replace("\\\"", "\"").trim();
                if (!d.isEmpty() && d.length() <= 200) return d;
            }
        }
        return "O cartão não foi aprovado. Confira os dados ou use outro cartão.";
    }

    /** Motivo mostrado ao cliente/equipe quando o Asaas recusa a criação da cobrança (boleto ou cartão). */
    static String motivoCobranca(RestClientResponseException e) {
        int codigo = e.getStatusCode().value();
        if (codigo == 401 || codigo == 403) {
            return "O Asaas recusou a chave de API (KEY_ASAAS). Confira se a chave é do ambiente Sandbox e está correta no Render.";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"description\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            .matcher(e.getResponseBodyAsString() == null ? "" : e.getResponseBodyAsString());
        if (m.find()) {
            String d = m.group(1).replace("\\\"", "\"").trim();
            if (!d.isEmpty() && d.length() <= 200) return "O Asaas recusou a cobrança: " + d;
        }
        return "Não foi possível gerar a cobrança no Asaas (HTTP " + codigo + "). Confira os dados do cliente e tente novamente.";
    }

    private static String somenteDigitos(String s) { return s == null ? "" : s.replaceAll("\\D", ""); }

    private static void preencherDadosCliente(Map<String,Object> customer, SolicitacaoCobranca s) {
        String cpf = s.cpf() == null ? "" : s.cpf().replaceAll("\\D", "");
        if (cpf.length() == 11 || cpf.length() == 14) customer.put("cpfCnpj", cpf);
        String phone = s.telefone() == null ? "" : s.telefone().replaceAll("\\D", "");
        if (!phone.isBlank()) customer.put("mobilePhone", phone);
        if (s.cep() != null && !s.cep().isBlank()) customer.put("postalCode", s.cep().replaceAll("\\D", ""));
        if (s.endereco() != null && !s.endereco().isBlank()) customer.put("address", s.endereco().trim());
        if (s.numero() != null && !s.numero().isBlank()) customer.put("addressNumber", s.numero().trim());
        if (s.complemento() != null && !s.complemento().isBlank()) customer.put("complement", s.complemento().trim());
        if (s.bairro() != null && !s.bairro().isBlank()) customer.put("province", s.bairro().trim());
    }

    @Override public Optional<Pagamento> consultar(String paymentId) {
        try {
            Map<String,Object> r = http.get().uri("/payments/{id}", paymentId)
                .headers(h -> h.set("access_token", props.apiKey())).retrieve().body(MAP);
            if (r == null || text(r.get("id")).isBlank()) return Optional.empty();
            BigDecimal value = r.get("value") instanceof Number n ? new BigDecimal(n.toString()).setScale(2, RoundingMode.HALF_UP) : null;
            return Optional.of(new Pagamento(text(r.get("id")), text(r.get("status")), text(r.get("externalReference")), value,
                text(r.get("installment"))));
        } catch (HttpClientErrorException.NotFound e) { return Optional.empty(); }
        catch (RestClientException e) { throw new PagamentoIndisponivelException("Falha ao consultar a cobrança no Asaas.", e); }
    }

    @Override public void estornar(String paymentId) {
        try {
            // Parcela de um parcelamento no cartão: estorna o parcelamento inteiro (todas as parcelas), não só esta.
            String parcelamento = consultar(paymentId).map(Pagamento::parcelamentoId).orElse("");
            if (parcelamento != null && !parcelamento.isBlank()) {
                http.post().uri("/installments/{id}/refund", parcelamento).headers(h -> h.set("access_token", props.apiKey()))
                    .contentType(MediaType.APPLICATION_JSON).retrieve().toBodilessEntity();
                return;
            }
            http.post().uri("/payments/{id}/refund", paymentId).headers(h -> h.set("access_token", props.apiKey()))
                .contentType(MediaType.APPLICATION_JSON).retrieve().toBodilessEntity();
        } catch (RestClientException e) { throw new PagamentoIndisponivelException("Não foi possível solicitar o estorno no Asaas.", e); }
    }
    /** POST /payments/{id}/bankSlip/refund: o Asaas não devolve boleto pelo /refund; responde com o link para o comprador informar a conta. */
    @Override public String estornarBoleto(String paymentId) {
        try {
            Map<?, ?> r = http.post().uri("/payments/{id}/bankSlip/refund", paymentId).headers(h -> h.set("access_token", props.apiKey()))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).retrieve().body(Map.class);
            String link = r == null ? "" : text(r.get("requestUrl"));
            if (!link.startsWith("https://")) throw new PagamentoIndisponivelException("O Asaas não devolveu o link do reembolso do boleto.");
            return link;
        } catch (RestClientException e) { throw new PagamentoIndisponivelException("Não foi possível solicitar o reembolso do boleto no Asaas.", e); }
    }
    private static String text(Object o) { return o == null ? "" : o.toString().trim(); }
    private static String resumo(String s) { return s == null ? "" : s.substring(0, Math.min(s.length(), 350)); }
}
