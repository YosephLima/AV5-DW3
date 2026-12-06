package com.autobots.microsservicos.vendas.modelos;

// Soma de um mesmo item em todas as vendas do período, pelos preços de cada venda
public record ItemVendido(String tipo, Long id, String nome, long quantidade, double valorTotal) {
}
