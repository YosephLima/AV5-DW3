package com.autobots.microsservicos.veiculos.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autobots.microsservicos.comum.hal.Hal;
import com.autobots.microsservicos.comum.hal.LinksMicrosservicos;
import com.autobots.microsservicos.comum.http.ConfiguracaoAutomanager;
import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.autobots.microsservicos.veiculos.ConfiguracaoVendas;
import com.autobots.microsservicos.veiculos.modelos.VeiculoAtendido;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Veículos atendidos por uma empresa: os que aparecem em ao menos uma venda dela, no período
 * opcional. As vendas vêm do microsserviço de vendas (comunicação entre microsserviços, com o
 * mesmo token), e os dados de cada veículo vêm do automanager.
 */
@RestController
public class VeiculoControle {
	private final ServicoRemoto vendas;
	private final ServicoRemoto automanager;
	private final LinksMicrosservicos links;

	public VeiculoControle(@Qualifier(ConfiguracaoVendas.NOME) ServicoRemoto vendas,
			@Qualifier(ConfiguracaoAutomanager.NOME) ServicoRemoto automanager, LinksMicrosservicos links) {
		this.vendas = vendas;
		this.automanager = automanager;
		this.links = links;
	}

	@GetMapping("/empresas/{empresaId}/veiculos")
	public CollectionModel<VeiculoAtendido> listar(@PathVariable long empresaId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
		List<VeiculoAtendido> veiculos = new ArrayList<>();
		for (Atendimentos atendimentos : atendimentos(empresaId, inicio, fim).values()) {
			veiculos.add(veiculo(empresaId, atendimentos));
		}
		return CollectionModel.of(veiculos,
				linkTo(methodOn(VeiculoControle.class).listar(empresaId, inicio, fim)).withSelfRel(),
				links.vendas(empresaId));
	}

	@GetMapping("/empresas/{empresaId}/veiculos/{id}")
	public VeiculoAtendido obter(@PathVariable long empresaId, @PathVariable long id) {
		Atendimentos atendimentos = atendimentos(empresaId, null, null).get(id);
		if (atendimentos == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					"O veículo " + id + " não foi atendido pela empresa " + empresaId);
		}
		return veiculo(empresaId, atendimentos);
	}

	// Vendas da empresa agrupadas por veículo, em ordem de id do veículo
	private Map<Long, Atendimentos> atendimentos(long empresaId, LocalDate inicio, LocalDate fim) {
		Map<String, Object> periodo = new HashMap<>();
		periodo.put("inicio", inicio);
		periodo.put("fim", fim);
		JsonNode relatorio = vendas.obter("/empresas/{id}/vendas", periodo, empresaId);
		Map<Long, Atendimentos> porVeiculo = new TreeMap<>();
		for (JsonNode venda : relatorio.path("vendas")) {
			if (venda.path("veiculoId").isNumber()) {
				porVeiculo.computeIfAbsent(venda.path("veiculoId").asLong(), Atendimentos::new).somar(venda);
			}
		}
		return porVeiculo;
	}

	private VeiculoAtendido veiculo(long empresaId, Atendimentos atendimentos) {
		JsonNode veiculo = automanager.obter("/veiculos/{id}", atendimentos.veiculoId);
		// O dono do veículo é o "up" dele no automanager
		Long proprietarioId = Hal.idDoLink(veiculo, "up");
		VeiculoAtendido atendido = new VeiculoAtendido(atendimentos.veiculoId, veiculo.path("tipo").asText(),
				veiculo.path("modelo").asText(), veiculo.path("placa").asText(), proprietarioId,
				atendimentos.quantidade, atendimentos.ultimo, Math.round(atendimentos.valor * 100) / 100.0);
		atendido.add(linkTo(methodOn(VeiculoControle.class).obter(empresaId, atendimentos.veiculoId)).withSelfRel());
		atendido.add(linkTo(methodOn(VeiculoControle.class).listar(empresaId, null, null))
				.withRel(IanaLinkRelations.COLLECTION));
		if (proprietarioId != null) {
			atendido.add(links.cliente(empresaId, proprietarioId).withRel("proprietario"));
		}
		atendido.add(links.vendas(empresaId));
		return atendido;
	}

	private static final class Atendimentos {
		private final long veiculoId;
		private int quantidade;
		private String ultimo;
		private double valor;

		Atendimentos(long veiculoId) {
			this.veiculoId = veiculoId;
		}

		// As datas vêm todas em UTC e no mesmo formato, então a comparação de texto ordena por data
		void somar(JsonNode venda) {
			quantidade++;
			valor += venda.path("valorTotal").asDouble();
			String cadastro = venda.path("cadastro").asText();
			if (ultimo == null || cadastro.compareTo(ultimo) > 0) {
				ultimo = cadastro;
			}
		}
	}
}
