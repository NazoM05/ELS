package com.example.nazomocambique.service;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.nazomocambique.config.FiscalProperties;
import com.example.nazomocambique.model.StatusNotaFiscal;

/**
 * Cliente REST da API v2 do Focus NFe (NF-e). Autenticação: Basic, com o token como usuário e senha vazia.
 * Endpoints: POST /v2/nfe?ref=, GET /v2/nfe/{ref}, DELETE /v2/nfe/{ref} (com justificativa).
 * O token nunca é registrado em log. Confirme os campos na documentação do provedor antes de produção.
 */
@Service
public class FocusNfeClient implements EmissorNotaFiscal {

	private static final Logger log = LoggerFactory.getLogger(FocusNfeClient.class);
	private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
	};
	private static final Pattern MENSAGEM = Pattern.compile("\"mensagem\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

	private final FiscalProperties props;
	private final RestClient http;
	private final EmissorSimulado simulado = new EmissorSimulado();

	public FocusNfeClient(FiscalProperties props) {
		this.props = props;
		HttpClient jdk = HttpClient.newBuilder().connectTimeout(props.timeout()).build();
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdk);
		factory.setReadTimeout(props.timeout());
		this.http = RestClient.builder().baseUrl(props.baseUrl()).requestFactory(factory).build();
	}

	private String autorizacao() {
		return "Basic " + Base64.getEncoder().encodeToString((props.token() + ":").getBytes(StandardCharsets.UTF_8));
	}

	@Override
	public Resultado emitir(String referencia, Map<String, Object> payload) {
		if (props.simulado()) return simulado.emitir(referencia, payload); // modo de estudo: nada sai da loja
		try {
			Map<String, Object> r = http.post().uri(u -> u.path("/v2/nfe").queryParam("ref", referencia).build())
					.header("Authorization", autorizacao()).contentType(MediaType.APPLICATION_JSON).body(payload)
					.retrieve().body(MAP);
			return converter(r, props.baseUrl(), StatusNotaFiscal.PROCESSANDO);
		} catch (RestClientResponseException e) {
			log.warn("Focus NFe recusou a nota {}: HTTP {} - {}", referencia, e.getStatusCode().value(),
					resumo(e.getResponseBodyAsString()));
			throw new NotaFiscalException("O provedor fiscal recusou a nota: " + mensagemDe(e.getResponseBodyAsString()), e);
		} catch (RestClientException e) {
			log.warn("Sem resposta do Focus NFe ao emitir {}: {}", referencia, e.getMessage());
			throw new SemRespostaException("Não houve resposta do provedor fiscal. A nota pode ou não ter sido recebida: use \"Atualizar situação\".", e);
		}
	}

	@Override
	public Optional<Resultado> consultar(String referencia) {
		if (props.simulado()) return simulado.consultar(referencia);
		try {
			Map<String, Object> r = http.get().uri("/v2/nfe/{ref}", referencia).header("Authorization", autorizacao())
					.retrieve().body(MAP);
			return r == null ? Optional.empty() : Optional.of(converter(r, props.baseUrl(), StatusNotaFiscal.PROCESSANDO));
		} catch (HttpClientErrorException.NotFound e) {
			return Optional.empty();
		} catch (RestClientResponseException e) {
			throw new NotaFiscalException("O provedor fiscal não respondeu à consulta: " + mensagemDe(e.getResponseBodyAsString()), e);
		} catch (RestClientException e) {
			throw new NotaFiscalException("Não foi possível falar com o provedor fiscal agora.", e);
		}
	}

	@Override
	public Resultado cancelar(String referencia, String justificativa) {
		if (props.simulado()) return simulado.cancelar(referencia, justificativa);
		try {
			Map<String, Object> r = http.method(HttpMethod.DELETE).uri("/v2/nfe/{ref}", referencia)
					.header("Authorization", autorizacao()).contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("justificativa", justificativa)).retrieve().body(MAP);
			return converter(r, props.baseUrl(), StatusNotaFiscal.AUTORIZADA);
		} catch (RestClientResponseException e) {
			log.warn("Focus NFe recusou o cancelamento de {}: HTTP {} - {}", referencia, e.getStatusCode().value(),
					resumo(e.getResponseBodyAsString()));
			throw new NotaFiscalException("O cancelamento foi recusado: " + mensagemDe(e.getResponseBodyAsString()), e);
		} catch (RestClientException e) {
			throw new NotaFiscalException("Não foi possível falar com o provedor fiscal agora. Confira a situação antes de tentar de novo.", e);
		}
	}

	/** Falha de rede/timeout no envio: a nota pode ter chegado ao provedor (estado incerto). */
	public static class SemRespostaException extends NotaFiscalException {
		private static final long serialVersionUID = 1L;

		public SemRespostaException(String mensagem, Throwable causa) {
			super(mensagem, causa);
		}
	}

	/** Converte a resposta do Focus; "padrao" vale quando a resposta não traz status reconhecido. */
	static Resultado converter(Map<String, Object> r, String baseUrl, StatusNotaFiscal padrao) {
		if (r == null) {
			return new Resultado(padrao, "", "", "", "", "", "");
		}
		String status = texto(r.get("status"));
		StatusNotaFiscal s = switch (status) {
			case "autorizado" -> StatusNotaFiscal.AUTORIZADA;
			case "processando_autorizacao" -> StatusNotaFiscal.PROCESSANDO;
			case "erro_autorizacao", "denegado" -> StatusNotaFiscal.REJEITADA;
			case "cancelado" -> StatusNotaFiscal.CANCELADA;
			case "erro_cancelamento" -> StatusNotaFiscal.AUTORIZADA; // continua válida: o cancelamento falhou
			default -> padrao;
		};
		String mensagem = texto(r.get("mensagem_sefaz"));
		if (mensagem.isEmpty()) {
			mensagem = texto(r.get("mensagem"));
		}
		return new Resultado(s, texto(r.get("numero")), texto(r.get("serie")), texto(r.get("chave_nfe")),
				url(baseUrl, texto(r.get("caminho_danfe"))), url(baseUrl, texto(r.get("caminho_xml_nota_fiscal"))),
				mensagem.length() > 500 ? mensagem.substring(0, 500) : mensagem);
	}

	/** Os caminhos vêm relativos ao servidor do provedor; só devolve URL http(s) montada a partir da base configurada. */
	static String url(String baseUrl, String caminho) {
		if (caminho.isEmpty()) {
			return "";
		}
		if (caminho.startsWith("https://")) {
			return caminho;
		}
		return caminho.startsWith("/") ? baseUrl + caminho : "";
	}

	static String mensagemDe(String corpo) {
		if (corpo == null || corpo.isBlank()) {
			return "sem detalhes.";
		}
		Matcher m = MENSAGEM.matcher(corpo);
		return m.find() ? m.group(1).replace("\\\"", "\"") : resumo(corpo);
	}

	private static String texto(Object o) {
		return o == null ? "" : o.toString().trim();
	}

	private static String resumo(String s) {
		return s == null ? "" : s.substring(0, Math.min(s.length(), 300));
	}
}
