package com.autobots.microsservicos.veiculos;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

/**
 * Os atendimentos vêm do microsserviço de vendas (porta 8084) e os dados do veículo, do
 * automanager (porta 8080). Os dois são simulados pelo mesmo MockRestServiceServer.
 */
@SpringBootTest
@AutoConfigureMockMvc
class VeiculosTests {
	private static final MediaType HAL = MediaType.parseMediaType("application/hal+json");

	// Relatório do microsserviço de vendas: o Polo (2) em duas vendas, o T-Cross (3) em uma, e uma venda sem veículo
	private static final String RELATORIO = """
			{"empresaId":2,"quantidadeVendas":4,"vendas":[
			  {"id":3,"cadastro":"2026-10-15T13:30:00.000+00:00","veiculoId":2,"valorTotal":518.0},
			  {"id":4,"cadastro":"2026-11-10T17:00:00.000+00:00","veiculoId":3,"valorTotal":420.0},
			  {"id":5,"cadastro":"2026-11-28T19:45:00.000+00:00","veiculoId":2,"valorTotal":240.0},
			  {"id":6,"cadastro":"2026-11-29T12:00:00.000+00:00","valorTotal":60.0}
			]}""";

	@Autowired
	private MockMvc mvc;
	@Autowired
	private RestTemplate restTemplate;
	private MockRestServiceServer servicos;

	@BeforeEach
	void servidor() {
		servicos = MockRestServiceServer.bindTo(restTemplate).ignoreExpectOrder(true).build();
	}

	private static JwtRequestPostProcessor diretor() {
		return jwt().jwt(token -> token.tokenValue("token-do-diretor")).authorities(new SimpleGrantedAuthority("ROLE_DIRETOR"));
	}

	private void veiculosNoAutomanager() {
		servicos.expect(manyTimes(), requestTo("http://localhost:8080/veiculos/2")).andRespond(withSuccess(
				"{\"id\":2,\"tipo\":\"HATCH\",\"modelo\":\"polo\",\"placa\":\"VWB-2024\",\"_links\":{\"up\":{\"href\":\"http://am/usuarios/8\"}}}", HAL));
		servicos.expect(manyTimes(), requestTo("http://localhost:8080/veiculos/3")).andRespond(withSuccess(
				"{\"id\":3,\"tipo\":\"SUV\",\"modelo\":\"t-cross\",\"placa\":\"VWC-3030\",\"_links\":{\"up\":{\"href\":\"http://am/usuarios/9\"}}}", HAL));
	}

	@Test
	void consultaAsVendasNoOutroMicrosservicoComOMesmoToken() throws Exception {
		servicos.expect(requestTo("http://localhost:8084/empresas/2/vendas?inicio=2026-10-01"))
				.andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-do-diretor"))
				.andRespond(withSuccess(RELATORIO, HAL));
		veiculosNoAutomanager();

		mvc.perform(get("/empresas/2/veiculos?inicio=2026-10-01").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$._embedded.veiculos", hasSize(2)))
				.andExpect(jsonPath("$._embedded.veiculos[0].placa").value("VWB-2024"))
				.andExpect(jsonPath("$._embedded.veiculos[0].proprietarioId").value(8))
				.andExpect(jsonPath("$._embedded.veiculos[0].atendimentos").value(2))
				.andExpect(jsonPath("$._embedded.veiculos[0].ultimoAtendimento").value("2026-11-28T19:45:00.000+00:00"))
				.andExpect(jsonPath("$._embedded.veiculos[0].valorTotal").value(758.0))
				.andExpect(jsonPath("$._embedded.veiculos[0]._links.self.href").value("http://localhost/empresas/2/veiculos/2"))
				.andExpect(jsonPath("$._embedded.veiculos[0]._links.proprietario.href").value("http://localhost:8081/empresas/2/clientes/8"))
				.andExpect(jsonPath("$._embedded.veiculos[1].atendimentos").value(1));
		servicos.verify();
	}

	@Test
	void veiculoNuncaAtendidoRecebe404() throws Exception {
		servicos.expect(manyTimes(), requestTo("http://localhost:8084/empresas/2/vendas")).andRespond(withSuccess(RELATORIO, HAL));
		veiculosNoAutomanager();
		mvc.perform(get("/empresas/2/veiculos/3").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$.modelo").value("t-cross"));
		mvc.perform(get("/empresas/2/veiculos/4").with(diretor())).andExpect(status().isNotFound());
	}

	@Test
	void microsservicoDeVendasForaDoArVira503() throws Exception {
		servicos.expect(requestTo("http://localhost:8084/empresas/2/vendas")).andRespond(request -> {
			throw new IOException("conexão recusada");
		});
		mvc.perform(get("/empresas/2/veiculos").with(diretor())).andExpect(status().isServiceUnavailable())
				.andExpect(status().reason(containsString("microsserviço de vendas indisponível")));
	}
}
