package com.autobots.microsservicos.comum.modelos;

public record Endereco(String estado, String cidade, String bairro, String rua, String numero, String codigoPostal,
		String informacoesAdicionais) {
}
