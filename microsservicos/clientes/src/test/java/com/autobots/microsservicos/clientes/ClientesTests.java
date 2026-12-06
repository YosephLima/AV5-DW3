package com.autobots.microsservicos.clientes;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class ClientesTests {
	private static final String AUTOMANAGER = "http://localhost:8080";
	private static final MediaType HAL = MediaType.parseMediaType("application/hal+json");

	// Usuários da empresa 2 como o automanager devolve: um vendedor e dois clientes
	private static final String USUARIOS = """
			{"_embedded":{"usuarios":[
			  {"id":9,"nome":"Rafael","nomeSocial":"Rafa","perfis":["CLIENTE"],"telefones":[{"id":6,"ddd":"011","numero":"977665544"}],
			   "documentos":[{"id":7,"tipo":"CPF","numero":"55566677788","dataEmissao":"2015-03-10T03:00:00.000+00:00"}],
			   "emails":[],"endereco":null,
			   "credenciais":[{"id":9,"nomeUsuario":"rafa","inativo":false}],"_links":{"self":{"href":"http://am/usuarios/9"}}},
			  {"id":7,"nome":"Lucas","perfis":["VENDEDOR"],"telefones":[],"documentos":[],"emails":[],"credenciais":[]},
			  {"id":8,"nome":"Mariana","perfis":["CLIENTE"],"telefones":[],"documentos":[],"emails":[{"id":6,"endereco":"mariana@email.com"}],
			   "endereco":{"id":7,"estado":"SP","cidade":"Santo André","bairro":"Jardim","rua":"Rua das Figueiras","numero":"300","codigoPostal":"09080-300"},
			   "credenciais":[]}
			]}}""";

	@Autowired
	private MockMvc mvc;
	@Autowired
	private RestTemplate restTemplate;
	private MockRestServiceServer automanager;

	@BeforeEach
	void servidor() {
		automanager = MockRestServiceServer.bindTo(restTemplate).ignoreExpectOrder(true).build();
	}

	private static JwtRequestPostProcessor diretor() {
		return jwt().jwt(token -> token.tokenValue("token-do-diretor"))
				.authorities(new SimpleGrantedAuthority("ROLE_DIRETOR"));
	}

	private void usuariosEVeiculos() {
		automanager.expect(requestTo(AUTOMANAGER + "/empresas/2/usuarios"))
				.andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-do-diretor"))
				.andRespond(withSuccess(USUARIOS, HAL));
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/8/veiculos")).andRespond(withSuccess(
				"{\"_embedded\":{\"veiculos\":[{\"id\":2,\"tipo\":\"HATCH\",\"modelo\":\"polo\",\"placa\":\"VWB-2024\"}]}}", HAL));
		// Cliente sem veículos: o automanager devolve a coleção sem _embedded
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/9/veiculos")).andRespond(withSuccess("{}", HAL));
	}

	@Test
	void listaSoOsClientesComDadosCompletosEVeiculos() throws Exception {
		usuariosEVeiculos();
		mvc.perform(get("/empresas/2/clientes").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$._embedded.clientes", hasSize(2)))
				.andExpect(jsonPath("$._embedded.clientes[0].id").value(8))
				.andExpect(jsonPath("$._embedded.clientes[0].emails[0].endereco").value("mariana@email.com"))
				.andExpect(jsonPath("$._embedded.clientes[0].endereco.cidade").value("Santo André"))
				.andExpect(jsonPath("$._embedded.clientes[0].veiculos[0].placa").value("VWB-2024"))
				.andExpect(jsonPath("$._embedded.clientes[0]._links.self.href").value("http://localhost/empresas/2/clientes/8"))
				.andExpect(jsonPath("$._embedded.clientes[1].documentos[0].tipo").value("CPF"))
				.andExpect(jsonPath("$._embedded.clientes[1].veiculos", hasSize(0)))
				// Nem credenciais nem links do automanager saem nas respostas
				.andExpect(jsonPath("$._embedded.clientes[1].credenciais").doesNotExist())
				.andExpect(jsonPath("$._embedded.clientes[1].documentos[0]._links").doesNotExist())
				.andExpect(jsonPath("$._links.self.href").value("http://localhost/empresas/2/clientes"))
				.andExpect(jsonPath("$._links.vendas.href").value("http://localhost:8084/empresas/2/vendas{?inicio,fim}"));
		automanager.verify();
	}

	@Test
	void obtemUmCliente() throws Exception {
		usuariosEVeiculos();
		mvc.perform(get("/empresas/2/clientes/9").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$.nomeSocial").value("Rafa"))
				.andExpect(jsonPath("$._links.collection.href").value("http://localhost/empresas/2/clientes"));
	}

	@Test
	void usuarioQueNaoEClienteRecebe404() throws Exception {
		usuariosEVeiculos();
		mvc.perform(get("/empresas/2/clientes/7").with(diretor())).andExpect(status().isNotFound());
	}

	@Test
	void empresaInexistenteRepassaO404DoAutomanager() throws Exception {
		automanager.expect(requestTo(AUTOMANAGER + "/empresas/99/usuarios")).andRespond(withStatus(HttpStatus.NOT_FOUND)
				.contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"Empresa 99 não encontrada\"}"));
		mvc.perform(get("/empresas/99/clientes").with(diretor())).andExpect(status().isNotFound())
				.andExpect(status().reason("automanager: Empresa 99 não encontrada"));
	}

	@Test
	void perfisSemAcessoRecebem403ESemTokenRecebe401() throws Exception {
		mvc.perform(get("/empresas/2/clientes").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GERENTE"))))
				.andExpect(status().isForbidden());
		mvc.perform(get("/empresas/2/clientes")).andExpect(status().isUnauthorized());
	}
}
