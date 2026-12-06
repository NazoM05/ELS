package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Mesma URL da imagem: WebP para quem aceita, original para os demais. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:imagens-webp")
@AutoConfigureMockMvc
class ImagensWebpTests {

	@Autowired
	MockMvc mvc;

	@Test
	void navegadorQueAceitaWebpRecebeWebp() throws Exception {
		mvc.perform(get("/img/mascote-perdido.png").header("Accept", "image/avif,image/webp,image/*,*/*;q=0.8"))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "image/webp"))
				.andExpect(header().string("Vary", containsString("Accept")));
	}

	@Test
	void navegadorAntigoRecebeAOriginal() throws Exception {
		mvc.perform(get("/img/mascote-perdido.png").header("Accept", "image/png,*/*"))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "image/png"));
	}

	@Test
	void imagemSemWebpContinuaFuncionando() throws Exception {
		mvc.perform(get("/img/faixa-urban-culture.jpg").header("Accept", "image/webp"))
				.andExpect(status().isOk());
		mvc.perform(get("/img/nao-existe.png").header("Accept", "image/webp"))
				.andExpect(result -> {
					if (result.getResponse().getStatus() == 200) throw new AssertionError("não deveria existir");
				});
	}
}
