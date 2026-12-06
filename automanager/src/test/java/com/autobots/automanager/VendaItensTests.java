package com.autobots.automanager;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Itens da venda com preço congelado, estoque das mercadorias e filtro de período (ATVV), sobre
 * a loja VW do seed: cliente 8 (Mariana), vendedor 7, mercadorias 2 (pastilha, 39 em estoque,
 * R$ 180), 3 (óleo, 88, R$ 45) e 4 (filtro, esgotado), serviços 4 e 5, vendas 3 (15/10/2026),
 * 4 (10/11/2026) e 5 (28/11/2026).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VendaItensTests {
	@Autowired
	private MockMvc mvc;

	private String admin;

	@BeforeEach
	void login() throws Exception {
		admin = mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"nomeUsuario\":\"admin\",\"senha\":\"123456\"}")).andReturn().getResponse()
				.getHeader(HttpHeaders.AUTHORIZATION);
	}

	private ResultActions obter(String rota) throws Exception {
		return mvc.perform(get(rota).header(HttpHeaders.AUTHORIZATION, admin));
	}

	private ResultActions enviar(String metodo, String rota, String corpo) throws Exception {
		var requisicao = "POST".equals(metodo) ? post(rota) : put(rota);
		return mvc.perform(requisicao.header(HttpHeaders.AUTHORIZATION, admin)
				.contentType(MediaType.APPLICATION_JSON).content(corpo));
	}

	private static String venda(String identificacao, String itens) {
		return "{\"identificacao\":\"" + identificacao + "\",\"clienteId\":8,\"funcionarioId\":7,\"itens\":" + itens + "}";
	}

	// ------------------------------------------------------------ itens e preço

	@Test
	void itemGuardaNomeQuantidadePrecoELinkDoCatalogo() throws Exception {
		obter("/vendas/4").andExpect(status().isOk())
				.andExpect(jsonPath("$.itens", hasSize(3)))
				.andExpect(jsonPath("$.itens[2].tipo").value("MERCADORIA"))
				.andExpect(jsonPath("$.itens[2].quantidade").value(4))
				.andExpect(jsonPath("$.itens[2].valorUnitario").value(45.0))
				.andExpect(jsonPath("$.itens[2].valorTotal").value(180.0))
				.andExpect(jsonPath("$.itens[2]._links.mercadoria.href").value("http://localhost/mercadorias/3"))
				.andExpect(jsonPath("$.itens[1].tipo").value("SERVICO"))
				.andExpect(jsonPath("$.itens[1]._links.servico.href").value("http://localhost/servicos/5"))
				.andExpect(jsonPath("$.valorTotal").value(420.0));
	}

	@Test
	void mudarOPrecoDoCatalogoNaoMudaVendasAntigas() throws Exception {
		enviar("PUT", "/mercadorias/3", "{\"valor\":50.0}").andExpect(status().isOk());

		obter("/vendas/4").andExpect(jsonPath("$.itens[2].valorUnitario").value(45.0))
				.andExpect(jsonPath("$.valorTotal").value(420.0));
		// A venda 3 guardou o preço de antes do seed (42), diferente do catálogo
		obter("/vendas/3").andExpect(jsonPath("$.itens[1].valorUnitario").value(42.0));
		enviar("POST", "/empresas/2/vendas", venda("NOVA", "[{\"mercadoriaId\":3}]"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.itens[0].valorUnitario").value(50.0));
	}

	@Test
	void quantidadeAusenteValeUm() throws Exception {
		enviar("POST", "/empresas/2/vendas", venda("UM", "[{\"servicoId\":4}]"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.itens[0].quantidade").value(1))
				.andExpect(jsonPath("$.valorTotal").value(350.0));
	}

	@Test
	void itensInvalidosRecebem400() throws Exception {
		enviar("POST", "/empresas/2/vendas", venda("A", "[{\"mercadoriaId\":2,\"servicoId\":4}]"))
				.andExpect(status().isBadRequest());
		enviar("POST", "/empresas/2/vendas", venda("B", "[{\"quantidade\":2}]")).andExpect(status().isBadRequest());
		enviar("POST", "/empresas/2/vendas", venda("C", "[{\"servicoId\":4,\"quantidade\":0}]"))
				.andExpect(status().isBadRequest());
		enviar("POST", "/empresas/2/vendas", venda("D", "[{\"servicoId\":4},{\"servicoId\":4}]"))
				.andExpect(status().isBadRequest());
		// Mercadoria 1 é do catálogo da loja Toyota
		enviar("POST", "/empresas/2/vendas", venda("E", "[{\"mercadoriaId\":1}]")).andExpect(status().isBadRequest());
		enviar("POST", "/empresas/2/vendas", venda("F", "[]")).andExpect(status().isBadRequest());
	}

	// ------------------------------------------------------------ estoque

	@Test
	void vendaDaBaixaNoEstoque() throws Exception {
		enviar("POST", "/empresas/2/vendas", venda("BAIXA", "[{\"mercadoriaId\":2,\"quantidade\":3}]"))
				.andExpect(status().isCreated());
		obter("/mercadorias/2").andExpect(jsonPath("$.quantidade").value(36));
	}

	@Test
	void estoqueInsuficienteRecebe409ENaoMudaNada() throws Exception {
		enviar("POST", "/empresas/2/vendas", venda("FALTA", "[{\"mercadoriaId\":2,\"quantidade\":40}]"))
				.andExpect(status().isConflict())
				.andExpect(status().reason(containsString("39 disponíveis")));
		enviar("POST", "/empresas/2/vendas", venda("ESGOTADO", "[{\"mercadoriaId\":4}]")).andExpect(status().isConflict());
		obter("/mercadorias/2").andExpect(jsonPath("$.quantidade").value(39));
	}

	@Test
	void trocarOsItensDevolveOAntigoERetiraONovo() throws Exception {
		// A venda 5 tinha 4 litros de óleo: eles voltam, e saem 2 pastilhas
		enviar("PUT", "/vendas/5", "{\"itens\":[{\"mercadoriaId\":2,\"quantidade\":2}]}").andExpect(status().isOk())
				.andExpect(jsonPath("$.itens", hasSize(1)));
		obter("/mercadorias/3").andExpect(jsonPath("$.quantidade").value(92));
		obter("/mercadorias/2").andExpect(jsonPath("$.quantidade").value(37));
	}

	@Test
	void aVendaPodeUsarOQueElaMesmaDevolve() throws Exception {
		// 88 em estoque + 4 da própria venda 5 = 92 disponíveis para ela
		enviar("PUT", "/vendas/5", "{\"itens\":[{\"mercadoriaId\":3,\"quantidade\":92}]}").andExpect(status().isOk());
		obter("/mercadorias/3").andExpect(jsonPath("$.quantidade").value(0));
		enviar("PUT", "/vendas/4", "{\"itens\":[{\"mercadoriaId\":3,\"quantidade\":5}]}").andExpect(status().isConflict());
	}

	@Test
	void excluirAVendaDevolveOEstoque() throws Exception {
		mvc.perform(delete("/vendas/4").header(HttpHeaders.AUTHORIZATION, admin)).andExpect(status().isNoContent());
		obter("/mercadorias/2").andExpect(jsonPath("$.quantidade").value(40));
		obter("/mercadorias/3").andExpect(jsonPath("$.quantidade").value(92));
	}

	// ------------------------------------------------------------ período

	@Test
	void filtraAsVendasDaEmpresaPorPeriodoEmOrdemDeData() throws Exception {
		obter("/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30").andExpect(status().isOk())
				.andExpect(jsonPath("$._embedded.vendas", hasSize(2)))
				.andExpect(jsonPath("$._embedded.vendas[0].identificacao").value("VW-2026-0002"))
				.andExpect(jsonPath("$._embedded.vendas[1].identificacao").value("VW-2026-0003"))
				.andExpect(jsonPath("$._links.self.href")
						.value("http://localhost/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30"));
		// Os dias são inclusivos: a venda das 16h45 do dia 28 entra com fim=2026-11-28
		obter("/empresas/2/vendas?inicio=2026-11-28&fim=2026-11-28").andExpect(jsonPath("$._embedded.vendas", hasSize(1)));
		obter("/empresas/2/vendas?fim=2026-10-31").andExpect(jsonPath("$._embedded.vendas", hasSize(1)));
		obter("/empresas/2/vendas").andExpect(jsonPath("$._embedded.vendas", hasSize(3)));
		obter("/empresas/2/vendas?inicio=2027-01-01").andExpect(status().isOk())
				.andExpect(jsonPath("$._embedded").doesNotExist());
	}

	@Test
	void periodoInvalidoRecebe400() throws Exception {
		obter("/empresas/2/vendas?inicio=2026-12-01&fim=2026-11-01").andExpect(status().isBadRequest());
		obter("/empresas/2/vendas?inicio=01/11/2026").andExpect(status().isBadRequest())
				.andExpect(status().reason(containsString("aaaa-mm-dd")));
	}

	@Test
	void linkDeVendasDaEmpresaAnunciaOFiltro() throws Exception {
		obter("/empresas/2").andExpect(jsonPath("$._links.vendas.href").value("http://localhost/empresas/2/vendas{?inicio,fim}"))
				.andExpect(jsonPath("$._links.vendas.templated").value(true));
	}

	@Test
	void servicoNovoRecebeDataDeCadastro() throws Exception {
		enviar("POST", "/empresas/2/servicos", "{\"nome\":\"Lavagem\",\"valor\":40}").andExpect(status().isCreated())
				.andExpect(jsonPath("$.cadastro", notNullValue()));
	}
}
