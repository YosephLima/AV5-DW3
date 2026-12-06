package com.autobots.microsservicos.vendas.modelos;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;

import lombok.AllArgsConstructor;
import lombok.Getter;

// Os ids de cliente, funcionário e veículo também vão nos links, para as APIs de cada um
@Getter
@AllArgsConstructor
public class Venda extends RepresentationModel<Venda> {
	private final Long id;
	private final String identificacao;
	private final String cadastro;
	private final Long clienteId;
	private final Long funcionarioId;
	private final Long veiculoId;
	private final List<Item> itens;
	private final double valorTotal;
}
