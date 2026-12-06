package com.autobots.automanager.entidades;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.OrderBy;

import org.springframework.hateoas.server.core.Relation;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Relation(itemRelation = "venda", collectionRelation = "vendas")
public class Venda extends EntidadeBase<Venda> {
	@Column(nullable = false)
	private Date cadastro;
	@Column(nullable = false, unique = true)
	private String identificacao;
	// Cliente, funcionário e veículo saem como links (rels cliente, funcionario e veiculo)
	@JsonIgnore
	@ManyToOne(optional = false, cascade = { CascadeType.PERSIST, CascadeType.MERGE })
	private Usuario cliente;
	@JsonIgnore
	@ManyToOne(optional = false, cascade = { CascadeType.PERSIST, CascadeType.MERGE })
	private Usuario funcionario;
	// Itens com quantidade e preço congelados na venda (ATVV). Substituem as listas de
	// mercadorias e serviços do diagrama, que só guardavam a referência ao catálogo
	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "venda_id")
	@OrderBy("id")
	private List<ItemVenda> itens = new ArrayList<>();
	// ManyToOne: um veículo tem várias vendas (o OneToOne original contradizia Veiculo.vendas)
	@JsonIgnore
	@ManyToOne(cascade = { CascadeType.PERSIST, CascadeType.MERGE })
	private Veiculo veiculo;

	public double getValorTotal() {
		return itens.stream().mapToDouble(ItemVenda::getValorTotal).sum();
	}
}
