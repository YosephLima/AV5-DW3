package com.autobots.microsservicos.veiculos.modelos;

import org.springframework.hateoas.server.core.Relation;
import org.springframework.hateoas.RepresentationModel;

import lombok.AllArgsConstructor;
import lombok.Getter;

// Veículo com o resumo dos atendimentos dele na empresa: quantos, o último e quanto custaram
@Getter
@AllArgsConstructor
@Relation(itemRelation = "veiculo", collectionRelation = "veiculos")
public class VeiculoAtendido extends RepresentationModel<VeiculoAtendido> {
	private final Long id;
	private final String tipo;
	private final String modelo;
	private final String placa;
	private final Long proprietarioId;
	private final int atendimentos;
	private final String ultimoAtendimento;
	private final double valorTotal;
}
