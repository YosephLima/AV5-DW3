package com.autobots.automanager.modelos;

import lombok.Getter;
import lombok.Setter;

/**
 * Um item no corpo da venda: o id de uma mercadoria ou de um serviço do catálogo da empresa e
 * a quantidade (1 quando ausente). O nome e o preço vêm do catálogo no momento da venda.
 */
@Getter
@Setter
public class CadastroItemVenda {
	private Long mercadoriaId;
	private Long servicoId;
	private Long quantidade;
}
