package com.autobots.automanager.jwt;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;

import javax.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;

/**
 * Ponto de entrada do JWT, como no modelo do professor: gera o token no login, valida o token
 * de cada requisição e extrai dele o nome de usuário. Na ATVV a assinatura passou de HS512
 * (segredo compartilhado) para RS256: só o automanager tem a chave privada, e os microsserviços
 * conferem os tokens com a chave pública, publicada em GET /.well-known/jwks.json.
 */
@Component
public class ProvedorJwt {
	public static final String CLAIM_PERFIS = "perfis";

	private static final Logger LOG = LoggerFactory.getLogger(ProvedorJwt.class);

	// A chave vem, nesta ordem, de jwt.chave-privada (o PEM), de jwt.arquivo-chave (um arquivo
	// com o PEM, criado na primeira inicialização se não existir) ou de um par novo a cada início
	@Value("${jwt.chave-privada:}")
	private String chavePrivada;
	@Value("${jwt.arquivo-chave:}")
	private String arquivoChave;
	@Value("${jwt.emissor}")
	private String emissor;
	@Value("${jwt.expiration}")
	private Long duracao;

	private ChavesRsa chaves;

	@PostConstruct
	void prepararChaves() {
		if (!chavePrivada.isBlank()) {
			chaves = ChavesRsa.dePem(chavePrivada);
		} else if (!arquivoChave.isBlank()) {
			chaves = chavesDoArquivo(Path.of(arquivoChave));
		} else {
			chaves = ChavesRsa.gerar();
		}
	}

	private static ChavesRsa chavesDoArquivo(Path arquivo) {
		try {
			if (Files.exists(arquivo)) {
				return ChavesRsa.dePem(Files.readString(arquivo, StandardCharsets.US_ASCII));
			}
			ChavesRsa novas = ChavesRsa.gerar();
			if (arquivo.getParent() != null) {
				Files.createDirectories(arquivo.getParent());
			}
			Files.writeString(arquivo, novas.pem(), StandardCharsets.US_ASCII);
			// Só o dono do processo lê a chave privada (onde o sistema de arquivos tem permissões POSIX)
			try {
				Files.setPosixFilePermissions(arquivo, PosixFilePermissions.fromString("rw-------"));
			} catch (UnsupportedOperationException e) {
				LOG.warn("Não foi possível restringir as permissões de {}", arquivo);
			}
			LOG.info("Chave do JWT criada em {}", arquivo);
			return novas;
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler ou gravar a chave do JWT em " + arquivo, e);
		}
	}

	public String proverJwt(String nomeUsuario, Collection<String> perfis) {
		return new GeradorJwt(chaves, emissor, duracao).gerarJwt(nomeUsuario, perfis);
	}

	public boolean validarJwt(String jwt) {
		Claims reivindicacoes = new AnalisadorJwt(chaves.publica(), emissor, jwt).obterReivindicacoes();
		return new ValidadorJwt().validar(reivindicacoes);
	}

	public String obterNomeUsuario(String jwt) {
		AnalisadorJwt analisador = new AnalisadorJwt(chaves.publica(), emissor, jwt);
		return analisador.obterNomeUsuario(analisador.obterReivindicacoes());
	}

	public Date obterExpiracao(String jwt) {
		Claims reivindicacoes = new AnalisadorJwt(chaves.publica(), emissor, jwt).obterReivindicacoes();
		return reivindicacoes == null ? null : reivindicacoes.getExpiration();
	}

	// Conjunto de chaves públicas (JWK Set) que os microsserviços usam para conferir os tokens
	public Map<String, Object> obterChavesPublicas() {
		return Map.of("keys", List.of(chaves.jwk()));
	}
}
