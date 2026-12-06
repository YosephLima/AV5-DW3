package com.autobots.microsservicos.vendas.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.autobots.microsservicos.comum.hal.Hal;
import com.autobots.microsservicos.comum.hal.LinksMicrosservicos;
import com.autobots.microsservicos.comum.http.ConfiguracaoAutomanager;
import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.autobots.microsservicos.vendas.modelos.Item;
import com.autobots.microsservicos.vendas.modelos.ItemVendido;
import com.autobots.microsservicos.vendas.modelos.RelatorioVendas;
import com.autobots.microsservicos.vendas.modelos.Venda;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Serviços e peças vendidos por uma empresa em um período: as vendas, cada uma com os itens e o
 * preço da época, e a soma de cada item no período. O filtro de período é feito pelo automanager
 * (GET /empresas/{id}/vendas?inicio=&fim=), que devolve só as vendas dele. Sem inicio ou fim, o
 * período fica aberto daquele lado.
 */
@RestController
public class VendaControle {
	private final ServicoRemoto automanager;
	private final LinksMicrosservicos links;

	public VendaControle(@Qualifier(ConfiguracaoAutomanager.NOME) ServicoRemoto automanager, LinksMicrosservicos links) {
		this.automanager = automanager;
		this.links = links;
	}

	@GetMapping("/empresas/{empresaId}/vendas")
	public RelatorioVendas obter(@PathVariable long empresaId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
		Map<String, Object> periodo = new HashMap<>();
		periodo.put("inicio", inicio);
		periodo.put("fim", fim);
		JsonNode resposta = automanager.obter("/empresas/{id}/vendas", periodo, empresaId);
		List<Venda> vendas = Hal.colecao(resposta, "vendas").stream().map(venda -> venda(empresaId, venda))
				.collect(Collectors.toList());

		double valorTotal = vendas.stream().mapToDouble(Venda::getValorTotal).sum();
		RelatorioVendas relatorio = new RelatorioVendas(empresaId, inicio, fim, vendas.size(), arredondar(valorTotal),
				somaPorItem(vendas), vendas);
		relatorio.add(linkTo(methodOn(VendaControle.class).obter(empresaId, inicio, fim)).withSelfRel());
		return relatorio;
	}

	private Venda venda(long empresaId, JsonNode venda) {
		List<Item> itens = new ArrayList<>();
		for (JsonNode item : venda.path("itens")) {
			String tipo = item.path("tipo").asText();
			Long id = Hal.idDoLink(item, "MERCADORIA".equals(tipo) ? "mercadoria" : "servico");
			itens.add(new Item(tipo, id, item.path("nome").asText(), item.path("quantidade").asLong(),
					item.path("valorUnitario").asDouble(), item.path("valorTotal").asDouble()));
		}
		Long clienteId = Hal.idDoLink(venda, "cliente");
		Long funcionarioId = Hal.idDoLink(venda, "funcionario");
		Long veiculoId = Hal.idDoLink(venda, "veiculo");
		Venda resultado = new Venda(venda.path("id").asLong(), venda.path("identificacao").asText(),
				venda.path("cadastro").asText(), clienteId, funcionarioId, veiculoId, itens,
				venda.path("valorTotal").asDouble());
		resultado.add(links.cliente(empresaId, clienteId));
		resultado.add(links.funcionario(empresaId, funcionarioId));
		if (veiculoId != null) {
			resultado.add(links.veiculo(empresaId, veiculoId));
		}
		return resultado;
	}

	private static List<ItemVendido> somaPorItem(List<Venda> vendas) {
		Map<String, ItemVendido> soma = new LinkedHashMap<>();
		for (Venda venda : vendas) {
			for (Item item : venda.getItens()) {
				soma.merge(item.tipo() + "-" + item.id(),
						new ItemVendido(item.tipo(), item.id(), item.nome(), item.quantidade(), item.valorTotal()),
						(atual, mais) -> new ItemVendido(atual.tipo(), atual.id(), atual.nome(),
								atual.quantidade() + mais.quantidade(), arredondar(atual.valorTotal() + mais.valorTotal())));
			}
		}
		return soma.values().stream()
				.sorted(Comparator.comparing(ItemVendido::tipo).thenComparing(ItemVendido::nome))
				.collect(Collectors.toList());
	}

	private static double arredondar(double valor) {
		return Math.round(valor * 100) / 100.0;
	}
}
