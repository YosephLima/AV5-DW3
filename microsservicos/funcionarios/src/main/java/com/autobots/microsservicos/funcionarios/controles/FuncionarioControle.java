package com.autobots.microsservicos.funcionarios.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autobots.microsservicos.comum.hal.LinksMicrosservicos;
import com.autobots.microsservicos.comum.http.ConfiguracaoAutomanager;
import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.autobots.microsservicos.comum.modelos.Pessoa;
import com.autobots.microsservicos.funcionarios.modelos.Funcionario;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Funcionários de uma empresa: os usuários dela com perfil ADMINISTRADOR, GERENTE ou VENDEDOR
 * (quem pode registrar uma venda no automanager), com documentos, telefones, emails, endereço e
 * perfis. O parâmetro opcional "perfil" restringe a um deles.
 */
@RestController
public class FuncionarioControle {
	private static final Set<String> PERFIS_FUNCIONARIO = Set.of("ADMINISTRADOR", "GERENTE", "VENDEDOR");

	private final ServicoRemoto automanager;
	private final LinksMicrosservicos links;
	private final ObjectMapper mapeador;

	public FuncionarioControle(@Qualifier(ConfiguracaoAutomanager.NOME) ServicoRemoto automanager, LinksMicrosservicos links,
			ObjectMapper mapeador) {
		this.automanager = automanager;
		this.links = links;
		this.mapeador = mapeador;
	}

	@GetMapping("/empresas/{empresaId}/funcionarios")
	public CollectionModel<Funcionario> listar(@PathVariable long empresaId,
			@RequestParam(required = false) String perfil) {
		if (perfil != null && !PERFIS_FUNCIONARIO.contains(perfil)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"perfil deve ser ADMINISTRADOR, GERENTE ou VENDEDOR");
		}
		Set<String> perfis = perfil == null ? PERFIS_FUNCIONARIO : Set.of(perfil);
		List<Funcionario> funcionarios = usuarios(empresaId, perfis).stream()
				.map(usuario -> funcionario(empresaId, usuario)).collect(Collectors.toList());
		return CollectionModel.of(funcionarios,
				linkTo(methodOn(FuncionarioControle.class).listar(empresaId, perfil)).withSelfRel(),
				links.vendas(empresaId));
	}

	@GetMapping("/empresas/{empresaId}/funcionarios/{id}")
	public Funcionario obter(@PathVariable long empresaId, @PathVariable long id) {
		JsonNode usuario = usuarios(empresaId, PERFIS_FUNCIONARIO).stream().filter(u -> u.path("id").asLong() == id)
				.findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"O usuário " + id + " não é funcionário da empresa " + empresaId));
		return funcionario(empresaId, usuario);
	}

	private List<JsonNode> usuarios(long empresaId, Set<String> perfis) {
		return automanager.colecao("/empresas/{id}/usuarios", "usuarios", empresaId).stream()
				.filter(usuario -> perfis.stream().anyMatch(perfil -> Pessoa.temPerfil(usuario, perfil)))
				.sorted(Comparator.comparingLong(usuario -> usuario.path("id").asLong()))
				.collect(Collectors.toList());
	}

	private Funcionario funcionario(long empresaId, JsonNode usuario) {
		Funcionario funcionario = new Funcionario(usuario, mapeador);
		funcionario.add(linkTo(methodOn(FuncionarioControle.class).obter(empresaId, funcionario.getId())).withSelfRel());
		funcionario.add(linkTo(methodOn(FuncionarioControle.class).listar(empresaId, null))
				.withRel(IanaLinkRelations.COLLECTION));
		return funcionario;
	}
}
