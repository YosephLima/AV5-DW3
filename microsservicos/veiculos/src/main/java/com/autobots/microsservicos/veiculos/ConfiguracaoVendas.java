package com.autobots.microsservicos.veiculos;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.fasterxml.jackson.databind.ObjectMapper;

// O microsserviço de vendas, de onde este serviço tira os atendimentos
@Configuration
public class ConfiguracaoVendas {
	public static final String NOME = "vendas";

	@Bean(NOME)
	ServicoRemoto vendas(@Value("${vendas.url}") String url, RestTemplate restTemplate, ObjectMapper mapeador) {
		return new ServicoRemoto("microsserviço de vendas", url, restTemplate, mapeador);
	}
}
