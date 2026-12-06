package com.autobots.microsservicos.vendas;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class VendasTests {
	private static final MediaType HAL = MediaType.parseMediaType("application/hal+json");
	private static final String AM = "http://localhost:8080";

	// Duas vendas como o automanager devolve: participantes e itens do catálogo só nos links
	private static final String VENDAS = """
			{"_embedded":{"vendas":[
			  {"id":4,"identificacao":"VW-2026-0002","cadastro":"2026-11-10T17:00:00.000+00:00","valorTotal":420.0,
			   "itens":[
			     {"id":9,"tipo":"MERCADORIA","nome":"Pastilha","quantidade":1,"valorUnitario":180.0,"valorTotal":180.0,"_links":{"mercadoria":{"href":"http://am/mercadorias/2"}}},
			     {"id":10,"tipo":"SERVICO","nome":"Troca de óleo","quantidade":1,"valorUnitario":60.0,"valorTotal":60.0,"_links":{"servico":{"href":"http://am/servicos/5"}}},
			     {"id":11,"tipo":"MERCADORIA","nome":"Óleo","quantidade":4,"valorUnitario":45.0,"valorTotal":180.0,"_links":{"mercadoria":{"href":"http://am/mercadorias/3"}}}],
			   "_links":{"cliente":{"href":"http://am/usuarios/9"},"funcionario":{"href":"http://am/usuarios/7"},"veiculo":{"href":"http://am/veiculos/3"}}},
			  {"id":5,"identificacao":"VW-2026-0003","cadastro":"2026-11-28T19:45:00.000+00:00","valorTotal":222.0,
			   "itens":[
			     {"id":12,"tipo":"SERVICO","nome":"Troca de óleo","quantidade":1,"valorUnitario":60.0,"valorTotal":60.0,"_links":{"servico":{"href":"http://am/servicos/5"}}},
			     {"id":13,"tipo":"MERCADORIA","nome":"Óleo","quantidade":4,"valorUnitario":40.5,"valorTotal":162.0,"_links":{"mercadoria":{"href":"http://am/mercadorias/3"}}}],
			   "_links":{"cliente":{"href":"http://am/usuarios/8"},"funcionario":{"href":"http://am/usuarios/7"}}}
			]}}""";

	@Autowired
	private MockMvc mvc;
	@Autowired
	private RestTemplate restTemplate;
	private MockRestServiceServer automanager;

	@BeforeEach
	void servidor() {
		automanager = MockRestServiceServer.bindTo(restTemplate).build();
	}

	private static JwtRequestPostProcessor diretor() {
		return jwt().authorities(new SimpleGrantedAuthority("ROLE_DIRETOR"));
	}

	@Test
	void relatorioDoPeriodoComVendasESomaPorItem() throws Exception {
		// O período vai para o automanager, que filtra as vendas
		automanager.expect(requestTo(AM + "/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30"))
				.andRespond(withSuccess(VENDAS, HAL));

		mvc.perform(get("/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30").with(diretor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.inicio").value("2026-11-01"))
				.andExpect(jsonPath("$.fim").value("2026-11-30"))
				.andExpect(jsonPath("$.quantidadeVendas").value(2))
				.andExpect(jsonPath("$.valorTotal").value(642.0))
				// Mercadorias antes de serviços, por nome; o óleo soma os dois preços praticados
				.andExpect(jsonPath("$.itensVendidos", hasSize(3)))
				.andExpect(jsonPath("$.itensVendidos[0].nome").value("Pastilha"))
				.andExpect(jsonPath("$.itensVendidos[1].nome").value("Óleo"))
				.andExpect(jsonPath("$.itensVendidos[1].id").value(3))
				.andExpect(jsonPath("$.itensVendidos[1].quantidade").value(8))
				.andExpect(jsonPath("$.itensVendidos[1].valorTotal").value(342.0))
				.andExpect(jsonPath("$.itensVendidos[2].tipo").value("SERVICO"))
				.andExpect(jsonPath("$.itensVendidos[2].quantidade").value(2))
				.andExpect(jsonPath("$.vendas[0].clienteId").value(9))
				.andExpect(jsonPath("$.vendas[0].veiculoId").value(3))
				.andExpect(jsonPath("$.vendas[0].itens[1].id").value(5))
				// Links para as outras APIs, nunca para o automanager
				.andExpect(jsonPath("$.vendas[0]._links.cliente.href").value("http://localhost:8081/empresas/2/clientes/9"))
				.andExpect(jsonPath("$.vendas[0]._links.funcionario.href").value("http://localhost:8082/empresas/2/funcionarios/7"))
				.andExpect(jsonPath("$.vendas[0]._links.veiculo.href").value("http://localhost:8085/empresas/2/veiculos/3"))
				.andExpect(jsonPath("$.vendas[1].veiculoId").doesNotExist())
				.andExpect(jsonPath("$.vendas[1]._links.veiculo").doesNotExist())
				.andExpect(jsonPath("$._links.self.href").value("http://localhost/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30"));
		automanager.verify();
	}

	@Test
	void semPeriodoConsultaTodasAsVendas() throws Exception {
		automanager.expect(requestTo(AM + "/empresas/2/vendas")).andRespond(withSuccess("{}", HAL));
		mvc.perform(get("/empresas/2/vendas").with(diretor())).andExpect(status().isOk())
				.andExpect(jsonPath("$.quantidadeVendas").value(0))
				.andExpect(jsonPath("$.vendas", hasSize(0)));
	}

	@Test
	void dataForaDoFormatoRecebe400SemConsultarOAutomanager() throws Exception {
		mvc.perform(get("/empresas/2/vendas?inicio=01/11/2026").with(diretor())).andExpect(status().isBadRequest());
		automanager.verify();
	}

	@Test
	void periodoInvertidoRepassaO400DoAutomanager() throws Exception {
		automanager.expect(requestTo(AM + "/empresas/2/vendas?inicio=2026-12-01&fim=2026-11-01"))
				.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
						.body("{\"message\":\"Período inválido: inicio é depois de fim\"}"));
		mvc.perform(get("/empresas/2/vendas?inicio=2026-12-01&fim=2026-11-01").with(diretor()))
				.andExpect(status().isBadRequest())
				.andExpect(status().reason("automanager: Período inválido: inicio é depois de fim"));
	}
}
