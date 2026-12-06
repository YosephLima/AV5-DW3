package com.autobots.microsservicos.comum;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.autobots.microsservicos.comum.http.ConfiguracaoAutomanager;
import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.fasterxml.jackson.databind.JsonNode;

// Aplicação mínima para testar o módulo comum: uma rota que repassa a consulta ao automanager
@SpringBootApplication
public class AplicacaoTeste {
	@RestController
	static class Eco {
		private final ServicoRemoto automanager;

		Eco(@Qualifier(ConfiguracaoAutomanager.NOME) ServicoRemoto automanager) {
			this.automanager = automanager;
		}

		@GetMapping("/usuarios/{id}")
		JsonNode usuario(@PathVariable long id) {
			return automanager.obter("/usuarios/{id}", id);
		}
	}
}
