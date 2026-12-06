package com.autobots.microsservicos.funcionarios.modelos;

import java.util.ArrayList;
import java.util.List;

import org.springframework.hateoas.server.core.Relation;

import com.autobots.microsservicos.comum.modelos.Pessoa;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.Getter;

// Funcionário com os dados cadastrais completos e os perfis
@Getter
@Relation(itemRelation = "funcionario", collectionRelation = "funcionarios")
public class Funcionario extends Pessoa<Funcionario> {
	private final List<String> perfis = new ArrayList<>();

	public Funcionario(JsonNode usuario, ObjectMapper mapeador) {
		super(usuario, mapeador);
		usuario.path("perfis").forEach(perfil -> perfis.add(perfil.asText()));
		perfis.sort(null);
	}
}
