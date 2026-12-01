package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

/** Upload de imagem: vale o conteúdo do arquivo, nunca o nome nem o Content-Type enviados pelo cliente. */
class ImagemUploadTests {

	private static final long MAX = 2L * 1024 * 1024;

	@TempDir
	Path pasta;

	private static byte[] pngReal() throws IOException {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", saida);
		return saida.toByteArray();
	}

	private static byte[] jpgReal() throws IOException {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "jpg", saida);
		return saida.toByteArray();
	}

	private static MockMultipartFile arquivo(String nome, String tipo, byte[] bytes) {
		return new MockMultipartFile("arquivo", nome, tipo, bytes);
	}

	@Test
	void pngRealEhAceitoEExtensaoVemDoConteudo() throws IOException {
		// o cliente diz que é .html/text, mas os bytes são PNG: grava como .png
		String nome = ImagemUpload.gravar(arquivo("qualquer.html", "text/html", pngReal()), pasta, MAX, "imagem");

		assertTrue(nome.endsWith(".png"));
		assertTrue(Files.isRegularFile(pasta.resolve(nome)));
	}

	@Test
	void jpgRealEhAceito() throws IOException {
		assertTrue(ImagemUpload.gravar(arquivo("foto.png", "image/png", jpgReal()), pasta, MAX, "imagem").endsWith(".jpg"));
	}

	@Test
	void htmlComNomePngEContentTypeImagemEhRecusado() throws IOException {
		byte[] html = "<html><script>alert(document.cookie)</script></html>".getBytes(StandardCharsets.UTF_8);

		assertThrows(IllegalArgumentException.class,
				() -> ImagemUpload.gravar(arquivo("logo.png", "image/png", html), pasta, MAX, "imagem"));
		try (var arquivos = Files.list(pasta)) {
			assertEquals(0, arquivos.count(), "nada pode ser gravado quando o conteúdo é recusado");
		}
	}

	@Test
	void svgEhRecusadoPorqueVemComScript() {
		byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8);

		assertThrows(IllegalArgumentException.class,
				() -> ImagemUpload.gravar(arquivo("x.svg", "image/svg+xml", svg), pasta, MAX, "imagem"));
	}

	@Test
	void soAAssinaturaSemImagemPorTrasEhRecusada() {
		byte[] soAssinatura = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3 };

		assertThrows(IllegalArgumentException.class,
				() -> ImagemUpload.gravar(arquivo("x.png", "image/png", soAssinatura), pasta, MAX, "imagem"));
	}

	@Test
	void arquivoMaiorQueOLimiteEhRecusadoComMensagemDoRotulo() throws IOException {
		byte[] grande = new byte[(int) MAX + 1];
		byte[] png = pngReal();
		System.arraycopy(png, 0, grande, 0, png.length);

		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> ImagemUpload.gravar(arquivo("x.png", "image/png", grande), pasta, MAX, "logo"));
		assertTrue(e.getMessage().startsWith("A logo"));
	}

	@Test
	void arquivoVazioOuSemFormatoConhecidoEhRecusado() {
		assertThrows(IllegalArgumentException.class,
				() -> ImagemUpload.gravar(arquivo("x.png", "image/png", new byte[0]), pasta, MAX, "imagem"));
		assertTrue(ImagemUpload.detectarExtensao(null) == null);
	}
}
