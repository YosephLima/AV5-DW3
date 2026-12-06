package com.autobots.microsservicos.comum.modelos;

import java.util.Arrays;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.Getter;

/**
 * Dados cadastrais de um usuário do automanager, comuns a clientes e funcionários: documentos,
 * telefones, emails e endereço. As credenciais ficam de fora, e os links do automanager também:
 * cada API põe os seus.
 */
@Getter
public abstract class Pessoa<T extends Pessoa<T>> extends RepresentationModel<T> {
	private Long id;
	private String nome;
	private String nomeSocial;
	private List<Documento> documentos;
	private List<Telefone> telefones;
	private List<Email> emails;
	private Endereco endereco;

	protected Pessoa(JsonNode usuario, ObjectMapper mapeador) {
		this.id = usuario.path("id").asLong();
		this.nome = usuario.path("nome").asText(null);
		this.nomeSocial = usuario.path("nomeSocial").asText(null);
		this.documentos = lista(usuario.path("documentos"), Documento[].class, mapeador);
		this.telefones = lista(usuario.path("telefones"), Telefone[].class, mapeador);
		this.emails = lista(usuario.path("emails"), Email[].class, mapeador);
		this.endereco = usuario.path("endereco").isObject() ? mapeador.convertValue(usuario.path("endereco"), Endereco.class)
				: null;
	}

	private static <R> List<R> lista(JsonNode itens, Class<R[]> tipo, ObjectMapper mapeador) {
		return itens.isArray() ? Arrays.asList(mapeador.convertValue(itens, tipo)) : List.of();
	}

	public static boolean temPerfil(JsonNode usuario, String perfil) {
		for (JsonNode valor : usuario.path("perfis")) {
			if (perfil.equals(valor.asText())) {
				return true;
			}
		}
		return false;
	}
}
