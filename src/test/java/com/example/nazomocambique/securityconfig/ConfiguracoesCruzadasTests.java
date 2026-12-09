package com.example.nazomocambique.securityconfig;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.example.nazomocambique.model.CatalogoPersonalizacao;
import com.example.nazomocambique.model.FreteConfig;
import com.example.nazomocambique.model.Recursos;
import com.example.nazomocambique.model.RegrasFrete;
import com.example.nazomocambique.service.FreteConfigService;
import com.example.nazomocambique.service.PersonalizacaoService;
import com.example.nazomocambique.service.RecursosService;

/**
 * Cruzamento entre o que se configura no painel e o que a loja mostra: textos que citam frete e parcelamento acompanham
 * a regra salva, o menu e o rodapé listam as coleções de Campanhas, e os links do rodapé só aparecem quando válidos.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:config-cruzadas")
@AutoConfigureMockMvc
class ConfiguracoesCruzadasTests {

	@Autowired
	MockMvc mvc;
	@Autowired
	FreteConfigService freteConfigService;
	@Autowired
	RecursosService recursosService;
	@Autowired
	PersonalizacaoService personalizacaoService;

	@Test
	void padraoMostraParcelamentoEFreteIguaisAosDoPainel() throws Exception {
		mvc.perform(get("/home")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Frete grátis a partir de R$ 99 para a região Sul")))
				.andExpect(content().string(containsString("Parcele em até 3x sem juros")))
				.andExpect(content().string(containsString("Até 3x de R$")))
				.andExpect(content().string(not(containsString("12x"))))
				.andExpect(content().string(not(containsString("{freteSul}"))));
	}

	@Test
	void freteGratisNovoApareceNoAvisoEnaPaginaDoProduto() throws Exception {
		try {
			freteConfigService.salvar(FreteConfig.padrao(),
					new RegrasFrete(new BigDecimal("150"), new BigDecimal("320"), new BigDecimal("22.50")));
			mvc.perform(get("/home")).andExpect(status().isOk())
					.andExpect(content().string(containsString("Frete grátis a partir de R$ 150 para a região Sul")))
					.andExpect(content().string(not(containsString("a partir de R$ 99"))));
			mvc.perform(get("/detalhes/1")).andExpect(status().isOk())
					.andExpect(content().string(containsString("a partir de R$ 150 no Sul e de R$ 320 nas demais regiões")));
		} finally {
			freteConfigService.restaurarPadrao();
		}
	}

	@Test
	void parcelamentoDesligadoSomeDosCardsEDoAviso() throws Exception {
		Recursos p = Recursos.padrao();
		try {
			recursosService.salvar(new Recursos(p.noturno(), p.favoritos(), p.carrossel(), p.acessBotao(), p.daltonismo(),
					p.audio(), p.contraste(), p.fonte(), p.animacoes(), 1));
			mvc.perform(get("/home")).andExpect(status().isOk())
					.andExpect(content().string(not(containsString("class=\"parcelamento\""))))
					.andExpect(content().string(not(containsString("Parcele em até"))));
			recursosService.salvar(new Recursos(p.noturno(), p.favoritos(), p.carrossel(), p.acessBotao(), p.daltonismo(),
					p.audio(), p.contraste(), p.fonte(), p.animacoes(), 6));
			mvc.perform(get("/home")).andExpect(status().isOk())
					.andExpect(content().string(containsString("Até 6x de R$")))
					.andExpect(content().string(containsString("Parcele em até 6x sem juros")));
		} finally {
			recursosService.restaurarPadrao();
		}
	}

	@Test
	void menuERodapeListamAsColecoesDeCampanhas() throws Exception {
		mvc.perform(get("/home")).andExpect(status().isOk())
				.andExpect(content().string(containsString("Coleção Vice City")))
				.andExpect(content().string(containsString("href=\"/colecao/tricolor\">Imortal Tricolor</a>")))
				.andExpect(content().string(containsString("href=\"/colecao/urban-culture\">Nazo · Urban Culture</a>")));
	}

	@Test
	void redesEWhatsappSoViramLinkQuandoValidos() throws Exception {
		var textos = CatalogoPersonalizacao.secao("textos");
		try {
			mvc.perform(get("/home")).andExpect(status().isOk())
					.andExpect(content().string(not(containsString("href=\"#\" aria-label=\"Instagram\""))))
					.andExpect(content().string(not(containsString("aria-label=\"Instagram\""))));
			personalizacaoService.salvarSecao(textos, Map.of("geral.redeInstagram", "https://instagram.com/nazo",
					"geral.redeFacebook", "javascript:alert(1)", "geral.whatsappNumero", "(51) 99999-8888"));
			mvc.perform(get("/home")).andExpect(status().isOk())
					.andExpect(content().string(containsString("href=\"https://instagram.com/nazo\"")))
					.andExpect(content().string(not(containsString("javascript:alert"))))
					.andExpect(content().string(not(containsString("aria-label=\"Facebook\""))))
					.andExpect(content().string(containsString("href=\"https://wa.me/5551999998888\"")));
		} finally {
			personalizacaoService.restaurarSecao(textos);
		}
	}

	@Test
	void nenhumTextoDoCatalogoFicaSemUso() {
		// Campos que existiam no painel mas não apareciam em lugar nenhum foram retirados
		Set<String> retirados = Set.of("geral.menuConfiguracoes", "geral.menuPedidos", "geral.menuProdutos",
				"geral.rodapeNovidades", "geral.rodapeCamisetas", "geral.rodapeOversized", "geral.rodapeCalcas",
				"geral.rodapeAcessorios", "geral.rodapeViceCity", "geral.rodapeTricolor", "geral.rodapeUrbanCulture",
				"pg.detalhes.precoAntigo", "pg.perfil.dadosConta", "pg.perfil.alterarEmail", "pg.perfil.btnEmail");
		for (String chave : retirados) {
			org.junit.jupiter.api.Assertions.assertNull(CatalogoPersonalizacao.campo(chave), chave);
		}
	}
}
