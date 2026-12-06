package com.autobots.automanager.jwt;

import java.security.PublicKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

class AnalisadorJwt {
	private PublicKey chave;
	private String emissor;
	private String jwt;

	public AnalisadorJwt(PublicKey chave, String emissor, String jwt) {
		this.chave = chave;
		this.emissor = emissor;
		this.jwt = jwt;
	}

	// Devolve null se o token for malformado, não for RS256 com a nossa chave, vier de outro
	// emissor ou estiver expirado. Um token HS256 (ou sem assinatura) é recusado pelo JJWT, que
	// não aceita conferir HMAC com uma chave pública RSA
	public Claims obterReivindicacoes() {
		try {
			return Jwts.parserBuilder().setSigningKey(chave).requireIssuer(emissor).build().parseClaimsJws(jwt)
					.getBody();
		} catch (JwtException | IllegalArgumentException e) {
			return null;
		}
	}

	public String obterNomeUsuario(Claims reivindicacoes) {
		return reivindicacoes == null ? null : reivindicacoes.getSubject();
	}
}
