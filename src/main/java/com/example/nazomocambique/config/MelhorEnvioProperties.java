package com.example.nazomocambique.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Integração com a API do Melhor Envio (cotação de frete de várias transportadoras). O token NUNCA fica no código,
 * no banco nem na tela de Configurações: vem da variável de ambiente MELHOR_ENVIO_TOKEN. O resto (ligar, ambiente,
 * CEP de origem, transportadoras) é escolhido em Configurações > Frete e entrega.
 */
@ConfigurationProperties(prefix = "melhor-envio")
public record MelhorEnvioProperties(String token, String contato, Duration timeout) {

	@ConstructorBinding
	public MelhorEnvioProperties {
		token = token == null ? "" : token.trim();
		contato = contato == null || contato.isBlank() ? "loja@estilolondon.com.br" : contato.trim();
		timeout = timeout == null ? Duration.ofSeconds(6) : timeout;
	}

	public boolean configurado() {
		return !token.isEmpty();
	}
}
