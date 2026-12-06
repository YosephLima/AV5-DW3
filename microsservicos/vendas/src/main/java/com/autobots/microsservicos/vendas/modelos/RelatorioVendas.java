package com.autobots.microsservicos.vendas.modelos;

import java.time.LocalDate;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RelatorioVendas extends RepresentationModel<RelatorioVendas> {
	private final Long empresaId;
	private final LocalDate inicio;
	private final LocalDate fim;
	private final int quantidadeVendas;
	private final double valorTotal;
	private final List<ItemVendido> itensVendidos;
	private final List<Venda> vendas;
}
