package com.example.nazomocambique.config;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.example.nazomocambique.model.Aparencia;
import com.example.nazomocambique.model.Campanha;
import com.example.nazomocambique.model.Recursos;
import com.example.nazomocambique.service.AparenciaService;
import com.example.nazomocambique.service.CampanhaService;
import com.example.nazomocambique.service.RecursosService;
import com.example.nazomocambique.service.PersonalizacaoService;
import com.example.nazomocambique.repository.ConfiguracaoCashbackRepository;

/**
 * Disponibiliza em todos os templates:
 *   site               identidade visual (cor e logo)
 *   txt                textos do site (personalizados ou padrão), por chave: ${txt['pg.login.h2']}
 *   anuncios           avisos da barra do topo que não estão em branco
 *   personalizacaoCss  cores personalizadas de cada item e de cada página
 */
@ControllerAdvice
public class AparenciaAdvice {

	private final AparenciaService aparenciaService;
	private final PersonalizacaoService personalizacaoService;
	private final ConfiguracaoCashbackRepository cashbackRepository;
	private final RecursosService recursosService;
	private final CampanhaService campanhaService;

	public AparenciaAdvice(AparenciaService aparenciaService, PersonalizacaoService personalizacaoService, ConfiguracaoCashbackRepository cashbackRepository,
			RecursosService recursosService, CampanhaService campanhaService) {
		this.recursosService = recursosService;
		this.campanhaService = campanhaService;
		this.aparenciaService = aparenciaService;
		this.personalizacaoService = personalizacaoService;
		this.cashbackRepository = cashbackRepository;
	}

	/** Endereço público do site (https no Render), para links absolutos das prévias de compartilhamento. */
	@ModelAttribute("siteBaseUrl")
	public String siteBaseUrl() {
		try {
			return org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
		} catch (IllegalStateException semRequisicao) {
			return "";
		}
	}

	@ModelAttribute("site")
	public Aparencia site() {
		return aparenciaService.obter();
	}

	@ModelAttribute("txt")
	public Map<String, String> txt() {
		return personalizacaoService.textos();
	}

	@ModelAttribute("anuncios")
	public List<String> anuncios() {
		return personalizacaoService.anuncios();
	}

	@ModelAttribute("cashbackAtivo")
	public boolean cashbackAtivo() {
		return cashbackRepository.findById(1L).map(c -> c.isAtivo()).orElse(false);
	}

	@ModelAttribute("personalizacaoCss")
	public String personalizacaoCss() {
		return personalizacaoService.css(aparenciaService.obter());
	}

	/** Recursos ligados/desligados e opções de acessibilidade (ver Configurações > Recursos e acessibilidade). */
	@ModelAttribute("recursos")
	public Recursos recursos() {
		return recursosService.obter();
	}

	/** Banners do carrossel da home: campanhas no ar. */
	@ModelAttribute("campanhasHome")
	public List<Campanha> campanhasHome() {
		return campanhaService.noCarrossel();
	}

	/** Cor de destaque de cada campanha (CSS gerado só com valores validados). */
	@ModelAttribute("campanhasCss")
	public String campanhasCss() {
		return campanhaService.cssAcentos();
	}
}
