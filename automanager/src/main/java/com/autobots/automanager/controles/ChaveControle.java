package com.autobots.automanager.controles;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autobots.automanager.jwt.ProvedorJwt;

/**
 * Chave pública dos tokens no formato JWK Set (RFC 7517), no caminho de costume. É pública por
 * definição: serve para conferir assinaturas, não para criar tokens.
 */
@RestController
public class ChaveControle {
	public static final String CAMINHO = "/.well-known/jwks.json";

	@Autowired
	private ProvedorJwt provedorJwt;

	@GetMapping(CAMINHO)
	public ResponseEntity<Map<String, Object>> obterChaves() {
		return ResponseEntity.ok(provedorJwt.obterChavesPublicas());
	}
}
