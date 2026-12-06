package com.autobots.microsservicos.comum.seguranca;

import java.io.IOException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

/**
 * Respostas 401, 403 e 503 com o corpo de erro padrão do Spring Boot, igual ao do automanager.
 */
class RespostasSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler, AuthenticationFailureHandler {

	// Sem token, token malformado, expirado, de outro emissor ou com assinatura que não confere
	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException excecao)
			throws IOException {
		response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		response.sendError(HttpStatus.UNAUTHORIZED.value(), "Autenticação necessária: envie o cabeçalho "
				+ "Authorization: Bearer <token>, obtido em POST /login no automanager");
	}

	// Token válido de um perfil que não consulta as APIs (gerente, vendedor ou cliente)
	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException excecao)
			throws IOException {
		response.sendError(HttpStatus.FORBIDDEN.value(),
				"Acesso negado: as APIs dos microsserviços são para os perfis ADMINISTRADOR e DIRETOR");
	}

	// O Spring Security usa AuthenticationServiceException quando não conseguiu conferir o token,
	// aqui porque a chave pública do automanager não pôde ser obtida
	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException excecao) throws IOException {
		if (excecao instanceof AuthenticationServiceException) {
			response.sendError(HttpStatus.SERVICE_UNAVAILABLE.value(),
					"Não foi possível conferir o token: a chave pública do automanager está indisponível");
			return;
		}
		commence(request, response, excecao);
	}
}
