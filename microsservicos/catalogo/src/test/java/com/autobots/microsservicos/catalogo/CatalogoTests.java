package com.autobots.microsservicos.catalogo;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogoTests {
	private static final MediaType HAL = MediaType.parseMediaType("application/hal+json");

	@Autowired
	private MockMvc mvc;
	@Autowired
	private RestTemplate restTemplate;

	@Test
	void listaMercadoriasComEstoqueENaValidadeETodosOsServicos() throws Exception {
		MockRestServiceServer automanager = MockRestServiceServer.bindTo(restTemplate).build();
		automanager.expect(requestTo("http://localhost:8080/empresas/2/mercadorias")).andRespond(withSuccess("""
				{"_embedded":{"mercadorias":[
				  {"id":3,"nome":"Óleo","valor":45.0,"quantidade":88,"cadastro":"2026-09-01T12:00:00.000+00:00","validade":"2099-06-30T03:00:00.000+00:00"},
				  {"id":4,"nome":"Filtro","valor":35.0,"quantidade":0,"validade":"2099-06-30T03:00:00.000+00:00"},
				  {"id":5,"nome":"Aditivo vencido","valor":20.0,"quantidade":10,"validade":"2020-01-01T03:00:00.000+00:00"},
				  {"id":2,"nome":"Pastilha","descricao":"Jogo de pastilhas","valor":180.0,"quantidade":39,"validade":"2099-06-30T03:00:00.000+00:00"}
				]}}""", HAL));
		automanager.expect(requestTo("http://localhost:8080/empresas/2/servicos")).andRespond(withSuccess("""
				{"_embedded":{"servicos":[
				  {"id":5,"nome":"Troca de óleo","valor":60.0,"cadastro":"2026-09-01T12:00:00.000+00:00"},
				  {"id":4,"nome":"Revisão","valor":350.0}
				]}}""", HAL));

		mvc.perform(get("/empresas/2/catalogo").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.empresaId").value(2))
				.andExpect(jsonPath("$.mercadorias[*].nome", contains("Pastilha", "Óleo")))
				.andExpect(jsonPath("$.mercadorias[0].descricao").value("Jogo de pastilhas"))
				.andExpect(jsonPath("$.mercadorias[1].cadastro").value("2026-09-01T12:00:00.000+00:00"))
				.andExpect(jsonPath("$.servicos[*].nome", contains("Revisão", "Troca de óleo")))
				.andExpect(jsonPath("$._links.self.href").value("http://localhost/empresas/2/catalogo"));
		automanager.verify();
	}
}
