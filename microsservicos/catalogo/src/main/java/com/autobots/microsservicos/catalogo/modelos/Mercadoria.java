package com.autobots.microsservicos.catalogo.modelos;

// quantidade é o estoque; as datas vêm do automanager no formato ISO, em UTC
public record Mercadoria(Long id, String nome, String descricao, Double valor, Long quantidade, String cadastro,
		String fabricacao, String validade) {
}
