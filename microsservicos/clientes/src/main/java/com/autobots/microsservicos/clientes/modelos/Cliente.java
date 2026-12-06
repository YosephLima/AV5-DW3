package com.autobots.microsservicos.clientes.modelos;

import java.util.List;

import org.springframework.hateoas.server.core.Relation;

import com.autobots.microsservicos.comum.modelos.Pessoa;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.Getter;

// Cliente com os dados cadastrais completos e os veículos dele
@Getter
@Relation(itemRelation = "cliente", collectionRelation = "clientes")
public class Cliente extends Pessoa<Cliente> {
	private final List<Veiculo> veiculos;

	public Cliente(JsonNode usuario, List<Veiculo> veiculos, ObjectMapper mapeador) {
		super(usuario, mapeador);
		this.veiculos = veiculos;
	}
}
