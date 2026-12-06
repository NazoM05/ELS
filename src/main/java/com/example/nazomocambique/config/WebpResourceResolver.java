package com.example.nazomocambique.config;

import java.util.List;
import java.util.Locale;

import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.AbstractResourceResolver;
import org.springframework.web.servlet.resource.ResourceResolverChain;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Entrega a versão .webp de uma imagem .png/.jpg quando ela existe ao lado da original e o navegador aceita WebP
 * (cabeçalho Accept com image/webp). O endereço continua o mesmo (/img/produto.png), então nada muda nas páginas nem
 * no banco; navegador antigo e imagem sem .webp (ex.: enviada pelo admin) recebem a original.
 * As fotos dos produtos caem de ~330 KB para ~15 KB. O filtro {@link VaryAcceptFilter} avisa os caches com Vary: Accept.
 */
public class WebpResourceResolver extends AbstractResourceResolver {

	@Override
	protected Resource resolveResourceInternal(HttpServletRequest request, String requestPath,
			List<? extends Resource> locations, ResourceResolverChain chain) {
		if (request != null && aceitaWebp(request)) {
			String webp = versaoWebp(requestPath);
			if (webp != null) {
				Resource r = chain.resolveResource(request, webp, locations);
				if (r != null) {
					return r;
				}
			}
		}
		return chain.resolveResource(request, requestPath, locations);
	}

	@Override
	protected String resolveUrlPathInternal(String resourceUrlPath, List<? extends Resource> locations,
			ResourceResolverChain chain) {
		return chain.resolveUrlPath(resourceUrlPath, locations);
	}

	static boolean aceitaWebp(HttpServletRequest request) {
		String accept = request.getHeader("Accept");
		return accept != null && accept.toLowerCase(Locale.ROOT).contains("image/webp");
	}

	static String versaoWebp(String caminho) {
		String minusculo = caminho.toLowerCase(Locale.ROOT);
		for (String ext : new String[] { ".png", ".jpg", ".jpeg" }) {
			if (minusculo.endsWith(ext)) {
				return caminho.substring(0, caminho.length() - ext.length()) + ".webp";
			}
		}
		return null;
	}
}
