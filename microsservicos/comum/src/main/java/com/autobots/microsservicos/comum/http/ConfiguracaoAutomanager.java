package com.autobots.microsservicos.comum.http;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

// O automanager, de onde vêm os dados de todos os microsserviços
@Configuration
public class ConfiguracaoAutomanager {
	public static final String NOME = "automanager";

	@Bean(NOME)
	ServicoRemoto automanager(@Value("${automanager.url}") String url, RestTemplate restTemplate,
			ObjectMapper mapeador) {
		return new ServicoRemoto(NOME, url, restTemplate, mapeador);
	}
}
