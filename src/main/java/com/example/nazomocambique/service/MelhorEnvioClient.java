package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.example.nazomocambique.config.MelhorEnvioProperties;
import com.example.nazomocambique.model.FreteConfig;
import com.example.nazomocambique.model.Pacote;

/**
 * Cliente da API do Melhor Envio: POST /api/v2/me/shipment/calculate. Autenticação por token Bearer (variável de
 * ambiente). Guarda cada cotação por 10 minutos para o cliente que mexe no carrinho não bater na API a cada clique.
 */
@Service
public class MelhorEnvioClient implements CotacaoMelhorEnvio {

	private static final Logger log = LoggerFactory.getLogger(MelhorEnvioClient.class);
	private static final String URL_SANDBOX = "https://sandbox.melhorenvio.com.br";
	private static final String URL_PRODUCAO = "https://melhorenvio.com.br";
	private static final Duration VALIDADE = Duration.ofMinutes(10);
	private static final int MAX_EM_CACHE = 500;
	private static final ParameterizedTypeReference<List<Map<String, Object>>> LISTA = new ParameterizedTypeReference<>() {
	};

	private record Guardada(List<ServicoEnvio> servicos, Instant expira) {
	}

	private final MelhorEnvioProperties props;
	private final Map<String, RestClient> clientes = new ConcurrentHashMap<>();
	private final Map<String, Guardada> cache = new ConcurrentHashMap<>();

	public MelhorEnvioClient(MelhorEnvioProperties props) {
		this.props = props;
	}

	@Override
	public boolean configurado() {
		return props.configurado();
	}

	@Override
	public List<ServicoEnvio> cotar(String ambiente, String cepOrigem, String cepDestino, Pacote pacote,
			BigDecimal valorSegurado) {
		if (!props.configurado()) {
			throw new MelhorEnvioIndisponivelException("O token do Melhor Envio (MELHOR_ENVIO_TOKEN) não está configurado.");
		}
		String chave = ambiente + "|" + cepOrigem + "|" + cepDestino + "|" + pacote + "|" + valorSegurado;
		Guardada guardada = cache.get(chave);
		if (guardada != null && guardada.expira().isAfter(Instant.now())) {
			return guardada.servicos();
		}
		Map<String, Object> corpo = montarCorpo(cepOrigem, cepDestino, pacote, valorSegurado);
		try {
			List<Map<String, Object>> resposta = cliente(ambiente).post().uri("/api/v2/me/shipment/calculate")
					.contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON).body(corpo).retrieve()
					.body(LISTA);
			List<ServicoEnvio> servicos = interpretar(resposta);
			if (cache.size() >= MAX_EM_CACHE) {
				cache.clear();
			}
			cache.put(chave, new Guardada(servicos, Instant.now().plus(VALIDADE)));
			return servicos;
		} catch (HttpClientErrorException e) {
			int codigo = e.getStatusCode().value();
			String motivo = codigo == 401 || codigo == 403 ? "o token foi recusado (confira o token e se ele é do ambiente "
					+ ambiente + ")" : "HTTP " + codigo;
			throw new MelhorEnvioIndisponivelException("O Melhor Envio recusou a cotação: " + motivo + ".", e);
		} catch (RestClientException e) {
			throw new MelhorEnvioIndisponivelException("Não foi possível falar com o Melhor Envio.", e);
		}
	}

	private RestClient cliente(String ambiente) {
		return clientes.computeIfAbsent(ambiente, a -> {
			HttpClient jdk = HttpClient.newBuilder().connectTimeout(props.timeout()).build();
			JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(jdk);
			fabrica.setReadTimeout(props.timeout());
			return RestClient.builder().baseUrl(FreteConfig.PRODUCAO.equals(a) ? URL_PRODUCAO : URL_SANDBOX)
					.requestFactory(fabrica).defaultHeader("Authorization", "Bearer " + props.token())
					// a API exige o nome da aplicação e um e-mail de contato no User-Agent
					.defaultHeader("User-Agent", "Estilo London Store (" + props.contato() + ")").build();
		});
	}

	/** Corpo do POST. Estático e sem rede para os testes conferirem. A API quer o peso em kg e mede em cm. */
	static Map<String, Object> montarCorpo(String cepOrigem, String cepDestino, Pacote p, BigDecimal valorSegurado) {
		Map<String, Object> pacote = new LinkedHashMap<>();
		// mínimos aceitos pelas transportadoras
		pacote.put("height", Math.max(2, p.alturaCm()));
		pacote.put("width", Math.max(11, p.larguraCm()));
		pacote.put("length", Math.max(16, p.comprimentoCm()));
		pacote.put("weight", BigDecimal.valueOf(Math.max(100, p.pesoGramas())).movePointLeft(3));
		Map<String, Object> opcoes = new LinkedHashMap<>();
		opcoes.put("receipt", false);
		opcoes.put("own_hand", false);
		opcoes.put("insurance_value", valorSegurado == null ? BigDecimal.ZERO : valorSegurado.setScale(2, RoundingMode.HALF_UP));
		Map<String, Object> corpo = new LinkedHashMap<>();
		corpo.put("from", Map.of("postal_code", cepOrigem));
		corpo.put("to", Map.of("postal_code", cepDestino));
		corpo.put("package", pacote);
		corpo.put("options", opcoes);
		return corpo;
	}

	/** Lê a lista da API. Serviços com "error" (não atendem o CEP ou o pacote) são ignorados. */
	static List<ServicoEnvio> interpretar(List<Map<String, Object>> resposta) {
		if (resposta == null) {
			throw new MelhorEnvioIndisponivelException("O Melhor Envio devolveu uma resposta vazia.");
		}
		List<ServicoEnvio> servicos = new ArrayList<>();
		for (Map<String, Object> item : resposta) {
			if (item == null || item.get("error") != null) {
				continue;
			}
			BigDecimal valor = decimal(item.get("custom_price"));
			if (valor == null) {
				valor = decimal(item.get("price"));
			}
			Integer prazo = inteiro(item.get("custom_delivery_time"));
			if (prazo == null) {
				prazo = inteiro(item.get("delivery_time"));
			}
			Integer id = inteiro(item.get("id"));
			Object empresa = item.get("company") instanceof Map<?, ?> m ? m.get("name") : null;
			if (valor == null || prazo == null || id == null || valor.signum() <= 0 || empresa == null
					|| item.get("name") == null) {
				continue;
			}
			servicos.add(new ServicoEnvio(id, item.get("name").toString().trim(), empresa.toString().trim(),
					valor.setScale(2, RoundingMode.HALF_UP), Math.max(1, prazo)));
		}
		return servicos;
	}

	private static BigDecimal decimal(Object o) {
		if (o == null) {
			return null;
		}
		try {
			return new BigDecimal(o.toString().trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer inteiro(Object o) {
		BigDecimal d = decimal(o);
		return d == null ? null : d.setScale(0, RoundingMode.HALF_UP).intValue();
	}
}
