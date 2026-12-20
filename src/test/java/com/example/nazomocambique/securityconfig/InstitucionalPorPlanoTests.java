package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import java.math.BigDecimal;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.model.FreteConfig;
import com.example.nazomocambique.service.FreteConfigService;

/** Plano básico (só retirada): as páginas institucionais não podem prometer entrega nem citar transportadora. */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:institucional-plano", "loja.plano=basico" })
@AutoConfigureMockMvc
class InstitucionalPorPlanoTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	FreteConfigService frete;

	FreteConfig original;

	@BeforeEach
	void retiradaConfigurada() throws Exception {
		original = frete.obter();
		frete.salvar(new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, true, "Rua Teste, 123 - Centro"));
	}

	@AfterEach
	void restaura() throws Exception {
		frete.salvar(original);
	}

	@Test
	void paginasFalamSoDeRetirada() throws Exception {
		mvc.perform(get("/termos-e-condicoes"))
				.andExpect(content().string(containsString("Esta loja não faz entregas")))
				.andExpect(content().string(containsString("Rua Teste, 123 - Centro")))
				.andExpect(content().string(not(containsString("transportadora"))));
		mvc.perform(get("/politica-de-privacidade"))
				.andExpect(content().string(not(containsString("Melhor Envio"))));
		mvc.perform(get("/frete-e-entrega"))
				.andExpect(content().string(containsString("Retire o seu pedido na loja")))
				.andExpect(content().string(not(containsString("Prefere buscar na loja?"))));
		mvc.perform(get("/trocas-e-devolucoes"))
				.andExpect(content().string(not(containsString("durante o transporte"))));
	}

	@Test
	void vitrineTiraOCheckoutEMandaOPedidoProWhatsapp() throws Exception {
		frete.salvar(new FreteConfig(false, "sandbox", "", Set.of(), BigDecimal.ZERO, 0, false, "", "vitrine"));
		mvc.perform(get("/frete-e-entrega"))
				.andExpect(content().string(containsString("Pedido pelo WhatsApp")))
				.andExpect(content().string(not(containsString("Retire o seu pedido na loja"))));
		mvc.perform(get("/politica-de-privacidade"))
				.andExpect(content().string(not(containsString("Asaas (pagamentos)"))));
		mvc.perform(get("/home")).andExpect(content().string(containsString("Pedir pelo WhatsApp")));
		mvc.perform(get("/checkout").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("cliente").roles("USUARIO")))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/home"));
	}
}
