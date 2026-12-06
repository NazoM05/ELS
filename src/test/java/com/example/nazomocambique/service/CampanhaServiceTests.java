package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import com.example.nazomocambique.model.Campanha;
import com.example.nazomocambique.model.Campanha.Estado;

class CampanhaServiceTests {

	@TempDir
	Path pasta;

	private CampanhaService novo() {
		CampanhaService s = new CampanhaService(pasta.resolve("config/campanhas.properties"), pasta.resolve("campanhas"));
		s.carregar();
		return s;
	}

	private static MockMultipartFile png() throws IOException {
		BufferedImage img = new BufferedImage(1800, 600, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(img, "png", saida);
		return new MockMultipartFile("imagem", "banner.png", "image/png", saida.toByteArray());
	}

	private Campanha criar(CampanhaService s, String nome, String slug, String inicio, String fim) throws IOException {
		return s.salvar(null, nome, "Frase", "Ver coleção", "#ffb84d", slug, inicio, fim, "3,1,3", true, true, png());
	}

	@Test
	void semArquivoSalvoValemAsTresCampanhasOriginais() {
		CampanhaService s = novo();
		assertEquals(3, s.todas().size());
		assertTrue(s.todas().stream().allMatch(Campanha::fixa));
		assertEquals(3, s.noCarrossel().size());
		assertTrue(s.cssAcentos().contains("--pm-acento:#7CC4F2"));
	}

	@Test
	void criaCampanhaNovaGravaImagemEMantemDepoisDeRecarregar() throws IOException {
		CampanhaService s = novo();
		Campanha c = criar(s, "Verão Neon", "", "", "");

		assertEquals("verao-neon", c.slug());
		assertEquals("VERÃO", c.titulo1());
		assertEquals("NEON.", c.titulo2());
		assertEquals("3,1", c.produtos()); // sem repetidos, na ordem escolhida
		assertEquals(c.id(), s.todas().get(0).id());
		assertTrue(Files.isRegularFile(pasta.resolve("campanhas").resolve(c.imagem())));
		assertEquals("/campanha-img/" + c.imagem(), c.imagemUrl());

		CampanhaService recarregado = novo();
		assertEquals(4, recarregado.todas().size());
		assertEquals("verao-neon", recarregado.paginaNoAr("verao-neon").orElseThrow().slug());
	}

	@Test
	void recusaEnderecoReservadoRepetidoEInvalido() throws IOException {
		CampanhaService s = novo();
		assertThrows(IllegalArgumentException.class, () -> criar(s, "Qualquer", "tricolor", "", ""));
		criar(s, "Primeira", "primeira", "", "");
		assertThrows(IllegalArgumentException.class, () -> criar(s, "Outra", "primeira", "", ""));
		assertThrows(IllegalArgumentException.class, () -> criar(s, "Outra", "Com Espaço", "", ""));
	}

	@Test
	void exigeImagemNaCriacaoEDatasCoerentes() throws IOException {
		CampanhaService s = novo();
		assertThrows(IllegalArgumentException.class,
				() -> s.salvar(null, "Sem imagem", "", "Ver", "#112233", "", "", "", "", true, true, null));
		assertThrows(IllegalArgumentException.class, () -> criar(s, "Datas", "", "2027-02-10", "2027-02-01"));
		assertThrows(IllegalArgumentException.class, () -> criar(s, "Datas", "", "nao-e-data", ""));
		assertThrows(IllegalArgumentException.class,
				() -> s.salvar(null, "Cor ruim", "", "Ver", "azul", "", "", "", "", true, true, png()));
		assertEquals(3, s.todas().size());
	}

	@Test
	void estadoDependeDeAtivaEDatas() throws IOException {
		CampanhaService s = novo();
		LocalDate hoje = LocalDate.of(2026, 12, 10);
		Campanha futura = criar(s, "Futura", "futura", "2026-12-20", "");
		Campanha passada = criar(s, "Passada", "passada", "2026-01-01", "2026-02-01");
		Campanha ativa = criar(s, "Ativa", "ativa", "2026-12-01", "2026-12-31");
		assertEquals(Estado.AGENDADA, futura.estado(hoje));
		assertEquals(Estado.ENCERRADA, passada.estado(hoje));
		assertEquals(Estado.NO_AR, ativa.estado(hoje));
	}

	@Test
	void rascunhoNaoApareceNoCarrosselNemTemPagina() throws IOException {
		CampanhaService s = novo();
		Campanha c = criar(s, "Rascunho", "rascunho", "", "");
		assertTrue(s.paginaNoAr("rascunho").isPresent());
		s.definirAtiva(c.id(), false);
		assertTrue(s.paginaNoAr("rascunho").isEmpty());
		assertFalse(s.noCarrossel().stream().anyMatch(x -> x.id().equals(c.id())));
		assertEquals(Estado.RASCUNHO, s.porId(c.id()).orElseThrow().estado(LocalDate.now()));
	}

	@Test
	void excluirApagaAImagemEnviadaMasNuncaAEstatica() throws IOException {
		CampanhaService s = novo();
		Campanha c = criar(s, "Para apagar", "para-apagar", "", "");
		Path arquivo = pasta.resolve("campanhas").resolve(c.imagem());
		s.excluir(c.id());
		assertFalse(Files.exists(arquivo));
		s.excluir("a0000001"); // fixa: a imagem do projeto não é apagada nem dá erro
		assertEquals(2, s.todas().size());
	}

	@Test
	void campanhaFixaNaoMudaEnderecoNemProdutos() throws IOException {
		CampanhaService s = novo();
		Campanha c = s.salvar("a0000001", "Imortal Tricolor", "Novo texto", "Ver", "#7cc4f2", "outro", "", "", "9,8", true, true, null);
		assertEquals("tricolor", c.slug());
		assertEquals("", c.produtos());
		assertEquals("Novo texto", c.texto());
		assertEquals("NOVO MANTO", c.titulo1()); // mesmo nome: mantém o título original
		assertTrue(c.imagem().startsWith("static:"));
	}

	@Test
	void restaurarOriginaisVoltaAsTresEApagaAsCriadas() throws IOException {
		CampanhaService s = novo();
		Campanha c = criar(s, "Extra", "extra", "", "");
		s.restaurarOriginais();
		assertEquals(3, s.todas().size());
		assertFalse(Files.exists(pasta.resolve("campanhas").resolve(c.imagem())));
		assertEquals(3, novo().todas().size());
	}

	@Test
	void tituloEEnderecoSaemDoNome() {
		assertEquals("A RUA", CampanhaService.dividirTitulo("A rua é")[0]);
		assertEquals("verao-neon-2027", CampanhaService.slugify("Verão Neon 2027!"));
		assertEquals("NEON.", CampanhaService.dividirTitulo("Neon")[1]);
		assertEquals("", CampanhaService.dividirTitulo("Neon")[0]);
	}

	@Test
	void fraseAntigaDaUrbanCultureETrocadaMasTextoEditadoFica() throws IOException {
		CampanhaService s = novo();
		Campanha urban = s.fixaPorSlug("urban-culture").orElseThrow();
		assertEquals(CampanhaService.TEXTO_URBAN_CULTURE, urban.texto());
		assertTrue(urban.texto().length() <= 70, "cabe no limite do formulário");

		// Arquivo gravado antes da mudança, ainda com a frase antiga: ao carregar vira a nova
		s.salvar(urban.id(), urban.nome(), CampanhaService.TEXTO_URBAN_CULTURE_ANTIGO, urban.botao(), urban.acento(), urban.slug(),
				"", "", "", true, true, null);
		assertEquals(CampanhaService.TEXTO_URBAN_CULTURE, novo().fixaPorSlug("urban-culture").orElseThrow().texto());

		// Frase escrita pelo admin não é mexida
		s.salvar(urban.id(), urban.nome(), "Oversized de verdade.", urban.botao(), urban.acento(), urban.slug(),
				"", "", "", true, true, null);
		assertEquals("Oversized de verdade.", novo().fixaPorSlug("urban-culture").orElseThrow().texto());
	}
}
