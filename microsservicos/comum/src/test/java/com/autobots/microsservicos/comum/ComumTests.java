package com.autobots.microsservicos.comum;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestTemplate;

import com.autobots.microsservicos.comum.http.ConfiguracaoHttp;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Segurança e chamadas HTTP do módulo comum, com tokens RS256 de verdade: o teste faz o papel
 * do automanager, assinando os tokens e servindo a chave pública em /.well-known/jwks.json.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ComumTests {
	private static final String AUTOMANAGER = "http://localhost:8080";
	private static final RSAKey CHAVE = novaChave("chave-do-automanager");

	@Autowired
	private MockMvc mvc;
	@Autowired
	private RestTemplate restTemplate;
	@Autowired
	@Qualifier(ConfiguracaoHttp.CHAVES)
	private RestTemplate restTemplateChaves;

	private MockRestServiceServer automanager;
	private MockRestServiceServer chaves;

	@BeforeEach
	void servidores() {
		automanager = MockRestServiceServer.bindTo(restTemplate).build();
		chaves = MockRestServiceServer.bindTo(restTemplateChaves).build();
	}

	private void publicarChave() {
		chaves.expect(manyTimes(), requestTo(AUTOMANAGER + "/.well-known/jwks.json"))
				.andRespond(withSuccess(new JWKSet(CHAVE.toPublicJWK()).toString(), MediaType.APPLICATION_JSON));
	}

	private static RSAKey novaChave(String kid) {
		try {
			return new RSAKeyGenerator(2048).keyID(kid).generate();
		} catch (JOSEException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String token(RSAKey chave, String emissor, Instant expiracao, String... perfis) throws JOSEException {
		JWTClaimsSet reivindicacoes = new JWTClaimsSet.Builder().issuer(emissor).subject("diretor")
				.claim("perfis", List.of(perfis)).expirationTime(Date.from(expiracao)).build();
		SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(chave.getKeyID()).build(),
				reivindicacoes);
		jwt.sign(new RSASSASigner(chave));
		return jwt.serialize();
	}

	private static String tokenDiretor() throws JOSEException {
		return token(CHAVE, "automanager", Instant.now().plusSeconds(60), "DIRETOR");
	}

	private ResultActions chamar(String token) throws Exception {
		return mvc.perform(get("/usuarios/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	// ------------------------------------------------------------ token

	@Test
	void tokenDoDiretorPassaERepassaOMesmoTokenAoAutomanager() throws Exception {
		publicarChave();
		String token = tokenDiretor();
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/1"))
				.andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andRespond(withSuccess("{\"id\":1,\"nome\":\"Ana\"}", MediaType.APPLICATION_JSON));

		chamar(token).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Ana"));
		automanager.verify();
	}

	@Test
	void administradorTambemPassa() throws Exception {
		publicarChave();
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/1"))
				.andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
		chamar(token(CHAVE, "automanager", Instant.now().plusSeconds(60), "ADMINISTRADOR")).andExpect(status().isOk());
	}

	@Test
	void outrosPerfisRecebem403() throws Exception {
		publicarChave();
		for (String perfil : List.of("GERENTE", "VENDEDOR", "CLIENTE")) {
			chamar(token(CHAVE, "automanager", Instant.now().plusSeconds(60), perfil)).andExpect(status().isForbidden());
		}
	}

	@Test
	void semTokenRecebe401() throws Exception {
		mvc.perform(get("/usuarios/1")).andExpect(status().isUnauthorized());
	}

	@Test
	void tokenExpiradoRecebe401() throws Exception {
		publicarChave();
		chamar(token(CHAVE, "automanager", Instant.now().minusSeconds(120), "DIRETOR")).andExpect(status().isUnauthorized());
	}

	@Test
	void tokenDeOutroEmissorRecebe401() throws Exception {
		publicarChave();
		chamar(token(CHAVE, "outro-sistema", Instant.now().plusSeconds(60), "DIRETOR")).andExpect(status().isUnauthorized());
	}

	@Test
	void tokenAssinadoComOutraChaveRecebe401() throws Exception {
		publicarChave();
		// Mesmo kid, chave diferente: a assinatura não confere
		RSAKey falsa = novaChave("chave-do-automanager");
		chamar(token(falsa, "automanager", Instant.now().plusSeconds(60), "DIRETOR")).andExpect(status().isUnauthorized());
	}

	// Um kid que o serviço não conhece (o automanager reiniciou com outra chave) obriga a buscar
	// a chave pública de novo; se o automanager não responde, não há como conferir o token
	@Test
	void chavePublicaIndisponivelRecebe503() throws Exception {
		chaves.expect(manyTimes(), requestTo(AUTOMANAGER + "/.well-known/jwks.json")).andRespond(request -> {
			throw new IOException("conexão recusada");
		});
		RSAKey chaveNova = novaChave("chave-nova");
		chamar(token(chaveNova, "automanager", Instant.now().plusSeconds(60), "DIRETOR"))
				.andExpect(status().isServiceUnavailable());
	}

	// ------------------------------------------------------------ erros do serviço remoto

	@Test
	void erro404DoAutomanagerVoltaComAMensagemDele() throws Exception {
		publicarChave();
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/1")).andRespond(withStatus(HttpStatus.NOT_FOUND)
				.contentType(MediaType.APPLICATION_JSON).body("{\"status\":404,\"message\":\"Usuário 1 não encontrado\"}"));
		chamar(tokenDiretor()).andExpect(status().isNotFound())
				.andExpect(status().reason("automanager: Usuário 1 não encontrado"));
	}

	@Test
	void erro500DoAutomanagerVira502() throws Exception {
		publicarChave();
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/1")).andRespond(withServerError());
		chamar(tokenDiretor()).andExpect(status().isBadGateway());
	}

	@Test
	void automanagerForaDoArVira503() throws Exception {
		publicarChave();
		automanager.expect(requestTo(AUTOMANAGER + "/usuarios/1")).andRespond(request -> {
			throw new IOException("conexão recusada");
		});
		chamar(tokenDiretor()).andExpect(status().isServiceUnavailable())
				.andExpect(status().reason(containsString("automanager indisponível")));
	}
}
