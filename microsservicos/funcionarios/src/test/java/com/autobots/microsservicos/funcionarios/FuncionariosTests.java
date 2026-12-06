package com.autobots.microsservicos.funcionarios;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class FuncionariosTests {
	private static final String USUARIOS = """
			{"_embedded":{"usuarios":[
			  {"id":1,"nome":"Pedro","perfis":["VENDEDOR"],"telefones":[{"ddd":"011","numero":"9854633728"}],"documentos":[],"emails":[]},
			  {"id":2,"nome":"Fornecedor","perfis":["FORNECEDOR"],"telefones":[],"documentos":[],"emails":[]},
			  {"id":3,"nome":"Cliente","perfis":["CLIENTE"],"telefones":[],"documentos":[],"emails":[]},
			  {"id":4,"nome":"Administrador","perfis":["ADMINISTRADOR"],"telefones":[],"documentos":[],"emails":[]},
			  {"id":5,"nome":"Gerente","perfis":["VENDEDOR","GERENTE"],"telefones":[],"documentos":[],"emails":[]}
			]}}""";

	@Autowired
	private MockMvc mvc;
	@Autowired
	private RestTemplate restTemplate;
	private MockRestServiceServer automanager;

	@BeforeEach
	void servidor() {
		automanager = MockRestServiceServer.bindTo(restTemplate).build();
		automanager.expect(ExpectedCount.manyTimes(), requestTo("http://localhost:8080/empresas/1/usuarios"))
				.andRespond(withSuccess(USUARIOS, MediaType.parseMediaType("application/hal+json")));
	}

	private static JwtRequestPostProcessor diretor() {
		return jwt().authorities(new SimpleGrantedAuthority("ROLE_DIRETOR"));
	}

	@Test
	void listaAdministradoresGerentesEVendedoresComPerfis() throws Exception {
		mvc.perform(get("/empresas/1/funcionarios").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$._embedded.funcionarios[*].id", contains(1, 4, 5)))
				.andExpect(jsonPath("$._embedded.funcionarios[2].perfis", contains("GERENTE", "VENDEDOR")))
				.andExpect(jsonPath("$._embedded.funcionarios[0].telefones[0].numero").value("9854633728"));
	}

	@Test
	void filtraPorPerfil() throws Exception {
		mvc.perform(get("/empresas/1/funcionarios?perfil=VENDEDOR").with(diretor()))
				.andExpect(jsonPath("$._embedded.funcionarios[*].id", contains(1, 5)))
				.andExpect(jsonPath("$._links.self.href").value("http://localhost/empresas/1/funcionarios?perfil=VENDEDOR"));
		mvc.perform(get("/empresas/1/funcionarios?perfil=ADMINISTRADOR").with(diretor()))
				.andExpect(jsonPath("$._embedded.funcionarios", hasSize(1)));
	}

	@Test
	void perfilQueNaoEDeFuncionarioRecebe400() throws Exception {
		mvc.perform(get("/empresas/1/funcionarios?perfil=CLIENTE").with(diretor())).andExpect(status().isBadRequest());
	}

	@Test
	void obtemUmFuncionarioERecusaQuemNaoE() throws Exception {
		mvc.perform(get("/empresas/1/funcionarios/4").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Administrador"));
		mvc.perform(get("/empresas/1/funcionarios/2").with(diretor())).andExpect(status().isNotFound());
	}
}
