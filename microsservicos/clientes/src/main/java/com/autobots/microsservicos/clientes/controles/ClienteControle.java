package com.autobots.microsservicos.clientes.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autobots.microsservicos.clientes.modelos.Cliente;
import com.autobots.microsservicos.clientes.modelos.Veiculo;
import com.autobots.microsservicos.comum.hal.LinksMicrosservicos;
import com.autobots.microsservicos.comum.http.ConfiguracaoAutomanager;
import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.autobots.microsservicos.comum.modelos.Pessoa;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Clientes de uma empresa: os usuários dela com o perfil CLIENTE, com documentos, telefones,
 * emails, endereço e veículos. Os dados vêm do automanager: uma consulta pelos usuários da
 * empresa e uma pelos veículos de cada cliente.
 */
@RestController
public class ClienteControle {
	private final ServicoRemoto automanager;
	private final LinksMicrosservicos links;
	private final ObjectMapper mapeador;

	public ClienteControle(@Qualifier(ConfiguracaoAutomanager.NOME) ServicoRemoto automanager, LinksMicrosservicos links,
			ObjectMapper mapeador) {
		this.automanager = automanager;
		this.links = links;
		this.mapeador = mapeador;
	}

	@GetMapping("/empresas/{empresaId}/clientes")
	public CollectionModel<Cliente> listar(@PathVariable long empresaId) {
		List<Cliente> clientes = usuariosClientes(empresaId).stream().map(usuario -> cliente(empresaId, usuario))
				.collect(Collectors.toList());
		return CollectionModel.of(clientes, linkTo(methodOn(ClienteControle.class).listar(empresaId)).withSelfRel(),
				links.vendas(empresaId));
	}

	@GetMapping("/empresas/{empresaId}/clientes/{id}")
	public Cliente obter(@PathVariable long empresaId, @PathVariable long id) {
		JsonNode usuario = usuariosClientes(empresaId).stream().filter(u -> u.path("id").asLong() == id).findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"O usuário " + id + " não é cliente da empresa " + empresaId));
		return cliente(empresaId, usuario);
	}

	private List<JsonNode> usuariosClientes(long empresaId) {
		return automanager.colecao("/empresas/{id}/usuarios", "usuarios", empresaId).stream()
				.filter(usuario -> Pessoa.temPerfil(usuario, "CLIENTE"))
				.sorted(Comparator.comparingLong(usuario -> usuario.path("id").asLong()))
				.collect(Collectors.toList());
	}

	private Cliente cliente(long empresaId, JsonNode usuario) {
		long id = usuario.path("id").asLong();
		List<Veiculo> veiculos = automanager.colecao("/usuarios/{id}/veiculos", "veiculos", id).stream()
				.map(veiculo -> mapeador.convertValue(veiculo, Veiculo.class))
				.sorted(Comparator.comparing(Veiculo::id)).collect(Collectors.toList());
		Cliente cliente = new Cliente(usuario, veiculos, mapeador);
		cliente.add(linkTo(methodOn(ClienteControle.class).obter(empresaId, id)).withSelfRel());
		cliente.add(linkTo(methodOn(ClienteControle.class).listar(empresaId)).withRel(IanaLinkRelations.COLLECTION));
		return cliente;
	}
}
