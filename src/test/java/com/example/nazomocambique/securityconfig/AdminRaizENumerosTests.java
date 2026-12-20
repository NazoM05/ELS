package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.repository.ProdutoRepository;

/** /admin leva ao painel; preço e percentual do cashback aparecem sem casas estranhas ("54.9", "5.000"). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:admin-raiz-numeros")
@AutoConfigureMockMvc
class AdminRaizENumerosTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	ProdutoRepository produtos;

	@Test
	void adminSozinhoVaiProPainel() throws Exception {
		mvc.perform(get("/admin").with(user("admin").roles("ADMIN"))).andExpect(redirectedUrl("/admin/dashboard"));
	}

	@Test
	void precoComDuasCasasEPercentualSemZerosSobrando() throws Exception {
		var p = produtos.findAll().stream().filter(x -> x.getPreco() != null).findFirst().orElseThrow();
		String esperado = p.getPreco().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
		mvc.perform(get("/admin/produto/editar/" + p.getId()).with(user("admin").roles("ADMIN")))
				.andExpect(content().string(containsString("value=\"" + esperado + "\"")));
		mvc.perform(get("/admin/cashback").with(user("admin").roles("ADMIN")))
				.andExpect(content().string(containsString("name=\"percentual\" min=\"0\" max=\"100\" step=\"0.001\" required value=\"5\"")));
	}
}
