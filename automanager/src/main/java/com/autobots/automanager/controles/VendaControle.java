package com.autobots.automanager.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.autobots.automanager.autorizacao.Perfis;
import com.autobots.automanager.autorizacao.PoliticaAcesso;
import com.autobots.automanager.entidades.Empresa;
import com.autobots.automanager.entidades.ItemVenda;
import com.autobots.automanager.entidades.Mercadoria;
import com.autobots.automanager.entidades.Servico;
import com.autobots.automanager.entidades.Usuario;
import com.autobots.automanager.entidades.Veiculo;
import com.autobots.automanager.entidades.Venda;
import com.autobots.automanager.enumeracoes.PerfilUsuario;
import com.autobots.automanager.modelos.AdicionadorLinkVenda;
import com.autobots.automanager.modelos.CadastroItemVenda;
import com.autobots.automanager.modelos.CadastroVenda;
import com.autobots.automanager.modelos.StringVerificadorNulo;
import com.autobots.automanager.repositorios.RepositorioEmpresa;
import com.autobots.automanager.repositorios.RepositorioUsuario;
import com.autobots.automanager.repositorios.RepositorioVeiculo;
import com.autobots.automanager.repositorios.RepositorioVenda;

@RestController
public class VendaControle {
	// As datas do filtro de período são dias no horário de Brasília
	public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	@Autowired
	private RepositorioVenda repositorio;
	@Autowired
	private RepositorioEmpresa repositorioEmpresa;
	@Autowired
	private RepositorioUsuario repositorioUsuario;
	@Autowired
	private RepositorioVeiculo repositorioVeiculo;
	@Autowired
	private AdicionadorLinkVenda adicionadorLink;
	@Autowired
	private PoliticaAcesso acesso;

	private Venda buscar(long id) {
		return repositorio.findById(id).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venda " + id + " não encontrada"));
	}

	private Empresa buscarEmpresa(long id) {
		return repositorioEmpresa.findById(id).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa " + id + " não encontrada"));
	}

	private ResponseStatusException invalida(String mensagem) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
	}

	// Usuário da própria empresa e com um perfil que permite o papel na venda
	private Usuario participante(Empresa empresa, Long id, Predicate<PerfilUsuario> perfilAceito, String perfis,
			String papel) {
		Usuario usuario = empresa.getUsuarios().stream().filter(u -> u.getId().equals(id)).findFirst()
				.orElseThrow(() -> invalida("O " + papel + " " + id + " não é um usuário da empresa " + empresa.getId()));
		if (usuario.getPerfis().stream().noneMatch(perfilAceito)) {
			throw invalida("O usuário " + id + " precisa do perfil " + perfis + " para ser o " + papel + " da venda");
		}
		return usuario;
	}

	private List<Venda> legiveis(Collection<Venda> vendas) {
		return vendas.stream().filter(acesso::podeLer).collect(Collectors.toList());
	}

	/**
	 * Aplica os dados recebidos sobre a venda e valida o resultado inteiro. No PUT, o que
	 * não vier no corpo mantém o valor atual, mas a validação vale para a venda final.
	 */
	private void aplicar(Venda venda, CadastroVenda dados, Empresa empresa) {
		if (!new StringVerificadorNulo().verificar(dados.getIdentificacao())) {
			venda.setIdentificacao(dados.getIdentificacao());
		}
		if (dados.getClienteId() != null) {
			venda.setCliente(participante(empresa, dados.getClienteId(), perfil -> perfil == PerfilUsuario.CLIENTE,
					"CLIENTE", "cliente"));
		}
		if (dados.getFuncionarioId() != null) {
			venda.setFuncionario(participante(empresa, dados.getFuncionarioId(), PerfilUsuario::ehFuncionario,
					"VENDEDOR, GERENTE ou ADMINISTRADOR", "funcionário"));
		}
		if (dados.getVeiculoId() != null) {
			Veiculo veiculo = repositorioVeiculo.findById(dados.getVeiculoId())
					.orElseThrow(() -> invalida("Veículo " + dados.getVeiculoId() + " não encontrado"));
			venda.setVeiculo(veiculo);
		}
		if (dados.getItens() != null) {
			substituirItens(venda, itens(dados.getItens(), empresa));
		}

		if (venda.getIdentificacao() == null || venda.getCliente() == null || venda.getFuncionario() == null) {
			throw invalida("identificacao, clienteId e funcionarioId são obrigatórios");
		}
		if (venda.getItens().isEmpty()) {
			throw invalida("A venda precisa de ao menos uma mercadoria ou serviço");
		}
		if (venda.getVeiculo() != null && !venda.getVeiculo().getProprietario().equals(venda.getCliente())) {
			throw invalida("O veículo " + venda.getVeiculo().getId() + " não pertence ao cliente da venda");
		}
	}

	// Monta os itens a partir do catálogo da empresa, com o preço atual, que fica congelado no item
	private List<ItemVenda> itens(List<CadastroItemVenda> dados, Empresa empresa) {
		List<ItemVenda> itens = new ArrayList<>();
		Set<Long> mercadorias = new HashSet<>();
		Set<Long> servicos = new HashSet<>();
		for (CadastroItemVenda dado : dados) {
			if (dado == null || (dado.getMercadoriaId() == null) == (dado.getServicoId() == null)) {
				throw invalida("Cada item precisa de mercadoriaId ou de servicoId, e só de um deles");
			}
			long quantidade = dado.getQuantidade() == null ? 1 : dado.getQuantidade();
			if (quantidade < 1) {
				throw invalida("A quantidade de cada item deve ser ao menos 1");
			}
			if (dado.getMercadoriaId() != null) {
				Long id = dado.getMercadoriaId();
				if (!mercadorias.add(id)) {
					throw invalida("A mercadoria " + id + " aparece em mais de um item: use a quantidade");
				}
				Mercadoria mercadoria = empresa.getMercadorias().stream().filter(m -> m.getId().equals(id)).findFirst()
						.orElseThrow(() -> invalida("A mercadoria " + id + " não está no catálogo da empresa " + empresa.getId()));
				itens.add(ItemVenda.de(mercadoria, quantidade));
			} else {
				Long id = dado.getServicoId();
				if (!servicos.add(id)) {
					throw invalida("O serviço " + id + " aparece em mais de um item: use a quantidade");
				}
				Servico servico = empresa.getServicos().stream().filter(s -> s.getId().equals(id)).findFirst()
						.orElseThrow(() -> invalida("O serviço " + id + " não está no catálogo da empresa " + empresa.getId()));
				itens.add(ItemVenda.de(servico, quantidade));
			}
		}
		return itens;
	}

	// Troca os itens da venda acertando o estoque: devolve o que ela tinha e retira o que passa
	// a ter. Confere tudo antes de alterar, para uma falta de estoque não deixar nada pela metade
	private void substituirItens(Venda venda, List<ItemVenda> novos) {
		Map<Mercadoria, Long> devolvido = new HashMap<>();
		for (ItemVenda item : venda.getItens()) {
			if (item.getMercadoria() != null) {
				devolvido.merge(item.getMercadoria(), item.getQuantidade(), Long::sum);
			}
		}
		for (ItemVenda item : novos) {
			Mercadoria mercadoria = item.getMercadoria();
			if (mercadoria != null) {
				long disponivel = mercadoria.getQuantidade() + devolvido.getOrDefault(mercadoria, 0L);
				if (item.getQuantidade() > disponivel) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "Estoque insuficiente da mercadoria "
							+ mercadoria.getId() + ": " + disponivel + " disponíveis, " + item.getQuantidade() + " pedidas");
				}
			}
		}
		devolverEstoque(venda);
		for (ItemVenda item : novos) {
			if (item.getMercadoria() != null) {
				Mercadoria mercadoria = item.getMercadoria();
				mercadoria.setQuantidade(mercadoria.getQuantidade() - item.getQuantidade());
			}
		}
		venda.getItens().clear();
		venda.getItens().addAll(novos);
	}

	private void devolverEstoque(Venda venda) {
		for (ItemVenda item : venda.getItens()) {
			if (item.getMercadoria() != null) {
				Mercadoria mercadoria = item.getMercadoria();
				mercadoria.setQuantidade(mercadoria.getQuantidade() + item.getQuantidade());
			}
		}
	}

	// Vendas cadastradas entre o início do dia "inicio" e o fim do dia "fim" (os dois opcionais)
	private static List<Venda> noPeriodo(Collection<Venda> vendas, LocalDate inicio, LocalDate fim) {
		if (inicio != null && fim != null && inicio.isAfter(fim)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Período inválido: inicio é depois de fim");
		}
		Date de = inicio == null ? null : Date.from(inicio.atStartOfDay(FUSO).toInstant());
		Date ate = fim == null ? null : Date.from(fim.plusDays(1).atStartOfDay(FUSO).toInstant());
		return vendas.stream()
				.filter(venda -> de == null || !venda.getCadastro().before(de))
				.filter(venda -> ate == null || venda.getCadastro().before(ate))
				.sorted(Comparator.comparing(Venda::getCadastro).thenComparing(Venda::getId))
				.collect(Collectors.toList());
	}

	@PreAuthorize("@acesso.podeLerVenda(#id)")
	@GetMapping("/vendas/{id}")
	public ResponseEntity<Venda> obterVenda(@PathVariable long id) {
		Venda venda = buscar(id);
		adicionadorLink.adicionarLink(venda);
		return new ResponseEntity<>(venda, HttpStatus.OK);
	}

	@PreAuthorize(Perfis.AUTENTICADO)
	@GetMapping("/vendas")
	public ResponseEntity<CollectionModel<Venda>> obterVendas() {
		// Administrador e gerente veem todas; vendedor, as que fez; cliente, as que comprou
		List<Venda> vendas = legiveis(repositorio.findAll());
		adicionadorLink.adicionarLink(vendas);
		CollectionModel<Venda> colecao = CollectionModel.of(vendas,
				linkTo(methodOn(VendaControle.class).obterVendas()).withSelfRel());
		return new ResponseEntity<>(colecao, HttpStatus.OK);
	}

	// Filtro opcional de período: ?inicio=2026-11-01&fim=2026-11-30 (dias inclusivos)
	@PreAuthorize(Perfis.FUNCIONARIOS_DIRETOR)
	@GetMapping("/empresas/{empresaId}/vendas")
	public ResponseEntity<CollectionModel<Venda>> obterVendasDaEmpresa(@PathVariable long empresaId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
		Empresa empresa = buscarEmpresa(empresaId);
		List<Venda> vendas = legiveis(noPeriodo(empresa.getVendas(), inicio, fim));
		adicionadorLink.adicionarLink(vendas);
		CollectionModel<Venda> colecao = CollectionModel.of(vendas,
				linkTo(methodOn(VendaControle.class).obterVendasDaEmpresa(empresaId, inicio, fim)).withSelfRel(),
				linkTo(methodOn(EmpresaControle.class).obterEmpresa(empresaId)).withRel(IanaLinkRelations.UP));
		return new ResponseEntity<>(colecao, HttpStatus.OK);
	}

	// Vendas em que o usuário é cliente ou funcionário
	@PreAuthorize("@acesso.podeLerUsuario(#usuarioId)")
	@GetMapping("/usuarios/{usuarioId}/vendas")
	public ResponseEntity<CollectionModel<Venda>> obterVendasDoUsuario(@PathVariable long usuarioId) {
		if (!repositorioUsuario.existsById(usuarioId)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário " + usuarioId + " não encontrado");
		}
		List<Venda> vendas = legiveis(repositorio.findByClienteIdOrFuncionarioId(usuarioId, usuarioId));
		adicionadorLink.adicionarLink(vendas);
		CollectionModel<Venda> colecao = CollectionModel.of(vendas,
				linkTo(methodOn(VendaControle.class).obterVendasDoUsuario(usuarioId)).withSelfRel(),
				linkTo(methodOn(UsuarioControle.class).obterUsuario(usuarioId)).withRel(IanaLinkRelations.UP));
		return new ResponseEntity<>(colecao, HttpStatus.OK);
	}

	@PreAuthorize("@acesso.podeLerVeiculo(#veiculoId)")
	@GetMapping("/veiculos/{veiculoId}/vendas")
	public ResponseEntity<CollectionModel<Venda>> obterVendasDoVeiculo(@PathVariable long veiculoId) {
		Veiculo veiculo = repositorioVeiculo.findById(veiculoId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Veículo " + veiculoId + " não encontrado"));
		List<Venda> vendas = legiveis(veiculo.getVendas());
		adicionadorLink.adicionarLink(vendas);
		CollectionModel<Venda> colecao = CollectionModel.of(vendas,
				linkTo(methodOn(VendaControle.class).obterVendasDoVeiculo(veiculoId)).withSelfRel(),
				linkTo(methodOn(VeiculoControle.class).obterVeiculo(veiculoId)).withRel(IanaLinkRelations.UP));
		return new ResponseEntity<>(colecao, HttpStatus.OK);
	}

	@PreAuthorize(Perfis.FUNCIONARIOS + " and @acesso.podeCadastrarVenda(#dados)")
	@Transactional
	@PostMapping("/empresas/{empresaId}/vendas")
	public ResponseEntity<Venda> cadastrarVenda(@PathVariable long empresaId, @RequestBody CadastroVenda dados) {
		Empresa empresa = buscarEmpresa(empresaId);
		Venda venda = new Venda();
		aplicar(venda, dados, empresa);
		venda.setCadastro(new Date());
		Venda salva = repositorio.save(venda);
		empresa.getVendas().add(salva);
		repositorioEmpresa.save(empresa);
		if (salva.getVeiculo() != null) {
			salva.getVeiculo().getVendas().add(salva);
		}
		adicionadorLink.adicionarLink(salva);
		return ResponseEntity.created(salva.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(salva);
	}

	@PreAuthorize(Perfis.ADMINISTRADOR_GERENTE)
	@Transactional
	@PutMapping("/vendas/{id}")
	public ResponseEntity<Venda> atualizarVenda(@PathVariable long id, @RequestBody CadastroVenda dados) {
		Venda venda = buscar(id);
		Empresa empresa = repositorioEmpresa.findByVendasId(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "A venda " + id + " não pertence a nenhuma empresa"));
		aplicar(venda, dados, empresa);
		Venda salva = repositorio.save(venda);
		adicionadorLink.adicionarLink(salva);
		return new ResponseEntity<>(salva, HttpStatus.OK);
	}

	@PreAuthorize(Perfis.ADMINISTRADOR_GERENTE)
	@Transactional
	@DeleteMapping("/vendas/{id}")
	public ResponseEntity<Void> excluirVenda(@PathVariable long id) {
		Venda venda = buscar(id);
		// Excluir a venda a desfaz: as mercadorias voltam para o estoque
		devolverEstoque(venda);
		if (venda.getVeiculo() != null) {
			venda.getVeiculo().getVendas().remove(venda);
		}
		Optional<Empresa> empresa = repositorioEmpresa.findByVendasId(id);
		if (empresa.isPresent()) {
			// Remove pela lista da empresa para o orphanRemoval apagar o registro
			empresa.get().getVendas().remove(venda);
			repositorioEmpresa.save(empresa.get());
		} else {
			repositorio.delete(venda);
		}
		return new ResponseEntity<>(HttpStatus.NO_CONTENT);
	}
}
