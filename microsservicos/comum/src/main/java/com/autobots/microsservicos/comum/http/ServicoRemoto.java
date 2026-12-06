package com.autobots.microsservicos.comum.http;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import com.autobots.microsservicos.comum.hal.Hal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Outro serviço consultado por HTTP: o automanager ou outro microsserviço. Usa o RestTemplate
 * que repassa o token de quem chamou e traduz as falhas para quem chamou este serviço:
 *
 * <ul>
 * <li>400, 401, 403 e 404 do serviço remoto voltam com o mesmo status e a mensagem dele;</li>
 * <li>outro erro do serviço remoto vira 502 (Bad Gateway);</li>
 * <li>serviço fora do ar ou que não respondeu no prazo vira 503 (Service Unavailable).</li>
 * </ul>
 */
public class ServicoRemoto {
	private static final Set<HttpStatus> REPASSADOS = Set.of(HttpStatus.BAD_REQUEST, HttpStatus.UNAUTHORIZED,
			HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND);

	private final String nome;
	private final String url;
	private final RestTemplate restTemplate;
	private final ObjectMapper mapeador;

	public ServicoRemoto(String nome, String url, RestTemplate restTemplate, ObjectMapper mapeador) {
		this.nome = nome;
		this.url = url;
		this.restTemplate = restTemplate;
		this.mapeador = mapeador;
	}

	public JsonNode obter(String caminho, Object... variaveis) {
		return obter(caminho, Map.of(), variaveis);
	}

	// Parâmetros de consulta com valor null ficam de fora da URL
	public JsonNode obter(String caminho, Map<String, ?> parametros, Object... variaveis) {
		UriComponentsBuilder construtor = UriComponentsBuilder.fromHttpUrl(url).path(caminho);
		parametros.forEach((parametro, valor) -> {
			if (valor != null) {
				construtor.queryParam(parametro, valor);
			}
		});
		URI uri = construtor.buildAndExpand(variaveis).encode().toUri();
		HttpHeaders cabecalhos = new HttpHeaders();
		cabecalhos.setAccept(List.of(MediaTypes.HAL_JSON, MediaType.APPLICATION_JSON));
		try {
			JsonNode corpo = restTemplate.exchange(uri, HttpMethod.GET, new HttpEntity<>(cabecalhos), JsonNode.class)
					.getBody();
			if (corpo == null) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, nome + " respondeu sem corpo");
			}
			return corpo;
		} catch (HttpStatusCodeException excecao) {
			HttpStatus status = HttpStatus.resolve(excecao.getRawStatusCode());
			if (status != null && REPASSADOS.contains(status)) {
				throw new ResponseStatusException(status, nome + ": " + mensagem(excecao));
			}
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					nome + " respondeu com erro " + excecao.getRawStatusCode());
		} catch (ResourceAccessException excecao) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, nome + " indisponível: " + url);
		}
	}

	// Itens de uma coleção HAL: _embedded.<rel>
	public List<JsonNode> colecao(String caminho, String rel, Object... variaveis) {
		return Hal.colecao(obter(caminho, variaveis), rel);
	}

	private String mensagem(HttpStatusCodeException excecao) {
		try {
			String mensagem = mapeador.readTree(excecao.getResponseBodyAsByteArray()).path("message").asText("");
			if (!mensagem.isBlank()) {
				return mensagem;
			}
		} catch (IOException corpoQueNaoEJson) {
			// Sem corpo JSON: fica a descrição do status
		}
		return excecao.getStatusText();
	}
}
