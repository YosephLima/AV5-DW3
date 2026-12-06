package com.autobots.microsservicos.comum.hal;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Leitura das respostas HAL do automanager e dos microsserviços.
 */
public final class Hal {
	private Hal() {
	}

	// Itens de uma coleção: _embedded.<rel>. Coleção vazia não tem _embedded
	public static List<JsonNode> colecao(JsonNode corpo, String rel) {
		List<JsonNode> itens = new ArrayList<>();
		corpo.path("_embedded").path(rel).forEach(itens::add);
		return itens;
	}

	// Id do recurso apontado por um link, o último segmento do href (".../usuarios/3" -> 3).
	// O automanager não repete nos campos os ids de quem participa de uma venda: eles estão nos links
	public static Long idDoLink(JsonNode recurso, String rel) {
		String href = recurso.path("_links").path(rel).path("href").asText(null);
		if (href == null) {
			return null;
		}
		String semParametros = href.replaceAll("[?{].*$", "");
		return Long.valueOf(semParametros.substring(semParametros.lastIndexOf('/') + 1));
	}
}
