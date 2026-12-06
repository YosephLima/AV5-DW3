package com.autobots.microsservicos.catalogo.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.autobots.microsservicos.catalogo.modelos.Catalogo;
import com.autobots.microsservicos.catalogo.modelos.Mercadoria;
import com.autobots.microsservicos.catalogo.modelos.Servico;
import com.autobots.microsservicos.comum.hal.LinksMicrosservicos;
import com.autobots.microsservicos.comum.http.ConfiguracaoAutomanager;
import com.autobots.microsservicos.comum.http.ServicoRemoto;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Mercadorias e serviços disponíveis para venda em uma empresa, com data de cadastro, nome,
 * descrição e valor. Disponível é a mercadoria com estoque e dentro da validade (pelo dia de
 * hoje em Brasília); serviços estão sempre disponíveis.
 */
@RestController
public class CatalogoControle {
	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final ServicoRemoto automanager;
	private final LinksMicrosservicos links;
	private final ObjectMapper mapeador;

	public CatalogoControle(@Qualifier(ConfiguracaoAutomanager.NOME) ServicoRemoto automanager, LinksMicrosservicos links,
			ObjectMapper mapeador) {
		this.automanager = automanager;
		this.links = links;
		this.mapeador = mapeador;
	}

	@GetMapping("/empresas/{empresaId}/catalogo")
	public Catalogo obter(@PathVariable long empresaId) {
		LocalDate hoje = LocalDate.now(FUSO);
		List<Mercadoria> mercadorias = automanager.colecao("/empresas/{id}/mercadorias", "mercadorias", empresaId)
				.stream().map(mercadoria -> mapeador.convertValue(mercadoria, Mercadoria.class))
				.filter(mercadoria -> disponivel(mercadoria, hoje))
				.sorted(Comparator.comparing(Mercadoria::nome)).collect(Collectors.toList());
		List<Servico> servicos = automanager.colecao("/empresas/{id}/servicos", "servicos", empresaId).stream()
				.map(servico -> mapeador.convertValue(servico, Servico.class))
				.sorted(Comparator.comparing(Servico::nome)).collect(Collectors.toList());
		Catalogo catalogo = new Catalogo(empresaId, mercadorias, servicos);
		catalogo.add(linkTo(methodOn(CatalogoControle.class).obter(empresaId)).withSelfRel());
		catalogo.add(links.vendas(empresaId));
		return catalogo;
	}

	private static boolean disponivel(Mercadoria mercadoria, LocalDate hoje) {
		if (mercadoria.quantidade() == null || mercadoria.quantidade() <= 0) {
			return false;
		}
		// "2029-06-30T03:00:00.000+00:00" é 30/06/2029 em Brasília
		return mercadoria.validade() == null
				|| !OffsetDateTime.parse(mercadoria.validade()).atZoneSameInstant(FUSO).toLocalDate().isBefore(hoje);
	}
}
