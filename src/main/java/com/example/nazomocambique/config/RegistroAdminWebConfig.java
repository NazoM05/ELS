package com.example.nazomocambique.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Liga o registro das ações do painel a todas as rotas /admin/**. */
@Configuration
public class RegistroAdminWebConfig implements WebMvcConfigurer {

	private final RegistroAdminInterceptor interceptor;

	public RegistroAdminWebConfig(RegistroAdminInterceptor interceptor) {
		this.interceptor = interceptor;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(interceptor).addPathPatterns("/admin/**");
	}
}
