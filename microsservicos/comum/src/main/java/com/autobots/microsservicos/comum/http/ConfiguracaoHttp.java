package com.autobots.microsservicos.comum.http;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.RestTemplate;

/**
 * Clientes HTTP dos microsserviços. O principal repassa o token de quem chamou em cada
 * requisição a outro serviço: o automanager e os outros microsserviços conferem de novo quem
 * é o usuário, e nada é consultado com mais permissão do que ele tem. O de chaves busca só a
 * chave pública, sem token.
 */
@Configuration
public class ConfiguracaoHttp {
	public static final String CHAVES = "restTemplateChaves";

	@Value("${http.timeout-conexao}")
	private long timeoutConexao;
	@Value("${http.timeout-leitura}")
	private long timeoutLeitura;

	@Bean
	@Primary
	RestTemplate restTemplate(RestTemplateBuilder construtor) {
		return construtor.setConnectTimeout(Duration.ofMillis(timeoutConexao))
				.setReadTimeout(Duration.ofMillis(timeoutLeitura))
				.additionalInterceptors((requisicao, corpo, execucao) -> {
					Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
					if (autenticacao instanceof JwtAuthenticationToken) {
						requisicao.getHeaders().setBearerAuth(((JwtAuthenticationToken) autenticacao).getToken().getTokenValue());
					}
					return execucao.execute(requisicao, corpo);
				}).build();
	}

	@Bean(CHAVES)
	RestTemplate restTemplateChaves(RestTemplateBuilder construtor) {
		return construtor.setConnectTimeout(Duration.ofMillis(timeoutConexao))
				.setReadTimeout(Duration.ofMillis(timeoutLeitura)).build();
	}
}
