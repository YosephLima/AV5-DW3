package com.autobots.automanager.entidades;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.ManyToOne;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import lombok.Getter;
import lombok.Setter;

/**
 * Item de uma venda (ATVV): uma mercadoria ou um serviço do catálogo, com a quantidade e o
 * preço do momento da venda. O nome e o valor ficam congelados aqui, então mudar o catálogo
 * depois não altera o histórico. A mercadoria ou o serviço sai como link (rel mercadoria ou
 * servico).
 */
@Getter
@Setter
@Entity
@JsonPropertyOrder({ "id", "tipo", "nome", "quantidade", "valorUnitario", "valorTotal" })
public class ItemVenda extends EntidadeBase<ItemVenda> {
	public static final String MERCADORIA = "MERCADORIA";
	public static final String SERVICO = "SERVICO";

	// Exatamente um dos dois é preenchido
	@JsonIgnore
	@ManyToOne(cascade = { CascadeType.PERSIST, CascadeType.MERGE })
	private Mercadoria mercadoria;
	@JsonIgnore
	@ManyToOne(cascade = { CascadeType.PERSIST, CascadeType.MERGE })
	private Servico servico;
	@Column(nullable = false)
	private String nome;
	@Column(nullable = false)
	private Long quantidade;
	@Column(nullable = false)
	private Double valorUnitario;

	public static ItemVenda de(Mercadoria mercadoria, long quantidade) {
		ItemVenda item = new ItemVenda();
		item.mercadoria = mercadoria;
		item.nome = mercadoria.getNome();
		item.valorUnitario = mercadoria.getValor();
		item.quantidade = quantidade;
		return item;
	}

	public static ItemVenda de(Servico servico, long quantidade) {
		ItemVenda item = new ItemVenda();
		item.servico = servico;
		item.nome = servico.getNome();
		item.valorUnitario = servico.getValor();
		item.quantidade = quantidade;
		return item;
	}

	public String getTipo() {
		return mercadoria != null ? MERCADORIA : SERVICO;
	}

	public double getValorTotal() {
		return quantidade * valorUnitario;
	}
}
