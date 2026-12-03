package com.example.nazomocambique.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.web.multipart.MultipartFile;

/**
 * Validação de imagens enviadas pelo painel. O que vale é o CONTEÚDO do arquivo (assinatura dos bytes e,
 * quando o Java sabe ler o formato, o cabeçalho da imagem). Nome, extensão e Content-Type vêm do cliente e
 * nunca são usados: a extensão gravada sai do formato detectado. SVG fica de fora de propósito (pode carregar script),
 * e HTML/JS renomeado para .png é recusado.
 */
public final class ImagemUpload {

	public static final String FORMATOS_ACEITOS = "PNG, JPG, WEBP ou GIF";
	/** Teto de pixels (largura x altura) para não aceitar imagem pequena em bytes mas gigante ao decodificar. */
	private static final long MAX_PIXELS = 40_000_000L;

	private ImagemUpload() {
	}

	/** Extensão pelo conteúdo ("png", "jpg", "webp", "gif") ou null se os bytes não são um desses formatos. */
	public static String detectarExtensao(byte[] b) {
		if (b == null) {
			return null;
		}
		if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
				&& b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
			return "png";
		}
		if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
			return "jpg";
		}
		if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
				&& b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
			return "webp";
		}
		if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
				&& (b[4] == '7' || b[4] == '9') && b[5] == 'a') {
			return "gif";
		}
		return null;
	}

	/**
	 * Confere o arquivo pelo conteúdo e grava em {@code pasta} com nome novo (UUID + extensão detectada).
	 * @param rotulo como a mensagem chama o arquivo ("imagem", "logo")
	 * @return o nome do arquivo gravado
	 * @throws IllegalArgumentException com mensagem pronta para o admin
	 */
	public static String gravar(MultipartFile arquivo, Path pasta, long tamanhoMaximo, String rotulo) throws IOException {
		if (arquivo.getSize() > tamanhoMaximo) {
			throw new IllegalArgumentException("A " + rotulo + " deve ter no máximo " + (tamanhoMaximo / (1024 * 1024)) + " MB.");
		}
		byte[] bytes = arquivo.getBytes();
		if (bytes.length > tamanhoMaximo) {
			throw new IllegalArgumentException("A " + rotulo + " deve ter no máximo " + (tamanhoMaximo / (1024 * 1024)) + " MB.");
		}
		String extensao = detectarExtensao(bytes);
		if (extensao == null) {
			throw new IllegalArgumentException("Formato não aceito. Envie a " + rotulo + " em " + FORMATOS_ACEITOS + ".");
		}
		if (!"webp".equals(extensao)) {
			conferirCabecalho(bytes);
		}
		String nome = UUID.randomUUID() + "." + extensao;
		Files.createDirectories(pasta);
		Files.write(pasta.resolve(nome), bytes);
		return nome;
	}

	/** PNG/JPG/GIF: o Java precisa conseguir ler o cabeçalho e as dimensões não podem ser absurdas. */
	private static void conferirCabecalho(byte[] bytes) throws IOException {
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			Iterator<ImageReader> leitores = in == null ? null : ImageIO.getImageReaders(in);
			if (leitores == null || !leitores.hasNext()) {
				throw new IllegalArgumentException("O arquivo não é uma imagem válida.");
			}
			ImageReader leitor = leitores.next();
			try {
				leitor.setInput(in, true, true);
				long pixels = (long) leitor.getWidth(0) * leitor.getHeight(0);
				if (pixels <= 0 || pixels > MAX_PIXELS) {
					throw new IllegalArgumentException("As dimensões da imagem não são aceitas.");
				}
			} catch (IllegalArgumentException e) {
				throw e;
			} catch (RuntimeException | IOException e) {
				throw new IllegalArgumentException("O arquivo não é uma imagem válida.");
			} finally {
				leitor.dispose();
			}
		}
	}
}
