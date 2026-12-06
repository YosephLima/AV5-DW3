package com.autobots.microsservicos.vendas.modelos;

// Item de uma venda; id é o da mercadoria ou do serviço no catálogo
public record Item(String tipo, Long id, String nome, long quantidade, double valorUnitario, double valorTotal) {
}
