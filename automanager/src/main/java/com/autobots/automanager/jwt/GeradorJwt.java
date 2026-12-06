package com.autobots.automanager.jwt;

import java.util.Collection;
import java.util.Date;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

class GeradorJwt {
	private ChavesRsa chaves;
	private String emissor;
	private long duracao;

	public GeradorJwt(ChavesRsa chaves, String emissor, long duracao) {
		this.chaves = chaves;
		this.emissor = emissor;
		this.duracao = duracao;
	}

	// Os perfis vão no token para os microsserviços autorizarem sem consultar o banco. O próprio
	// automanager não confia neles: recarrega o usuário a cada requisição
	public String gerarJwt(String nomeUsuario, Collection<String> perfis) {
		Date agora = new Date();
		return Jwts.builder()
				.setHeaderParam("kid", chaves.kid())
				.setIssuer(emissor)
				.setSubject(nomeUsuario)
				.claim(ProvedorJwt.CLAIM_PERFIS, perfis)
				.setIssuedAt(agora)
				.setExpiration(new Date(agora.getTime() + duracao))
				.signWith(chaves.privada(), SignatureAlgorithm.RS256)
				.compact();
	}
}
