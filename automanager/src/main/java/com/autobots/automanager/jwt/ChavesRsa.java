package com.autobots.automanager.jwt;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Par de chaves RSA que assina (privada) e confere (pública) os tokens com RS256. A chave
 * pública vai para os microsserviços no formato JWK (RFC 7517), e o "kid" é o thumbprint da
 * chave (RFC 7638), que muda sempre que a chave muda.
 */
final class ChavesRsa {
	private static final int TAMANHO_MINIMO = 2048;

	private final RSAPrivateCrtKey privada;
	private final RSAPublicKey publica;
	private final String kid;

	private ChavesRsa(RSAPrivateCrtKey privada, RSAPublicKey publica) {
		if (publica.getModulus().bitLength() < TAMANHO_MINIMO) {
			throw new IllegalStateException("A chave RSA do JWT precisa de ao menos " + TAMANHO_MINIMO + " bits");
		}
		this.privada = privada;
		this.publica = publica;
		this.kid = thumbprint();
	}

	// Par novo, gerado na hora
	static ChavesRsa gerar() {
		try {
			KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
			gerador.initialize(TAMANHO_MINIMO);
			var par = gerador.generateKeyPair();
			return new ChavesRsa((RSAPrivateCrtKey) par.getPrivate(), (RSAPublicKey) par.getPublic());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Não foi possível gerar as chaves RSA do JWT", e);
		}
	}

	// Chave privada PKCS#8 em PEM ("-----BEGIN PRIVATE KEY-----"), a saída de
	// "openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048". A pública sai dela.
	static ChavesRsa dePem(String pem) {
		String base64 = pem.replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
		try {
			KeyFactory fabrica = KeyFactory.getInstance("RSA");
			RSAPrivateCrtKey privada = (RSAPrivateCrtKey) fabrica
					.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
			RSAPublicKey publica = (RSAPublicKey) fabrica
					.generatePublic(new RSAPublicKeySpec(privada.getModulus(), privada.getPublicExponent()));
			return new ChavesRsa(privada, publica);
		} catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
			throw new IllegalStateException("jwt.chave-privada (JWT_CHAVE_PRIVADA) deve ser uma chave RSA "
					+ "PKCS#8 em PEM, como a gerada por: openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048", e);
		}
	}

	// A chave privada no mesmo formato que dePem lê, para gravar em arquivo
	String pem() {
		String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
				.encodeToString(privada.getEncoded());
		return "-----BEGIN PRIVATE KEY-----\n" + base64 + "\n-----END PRIVATE KEY-----\n";
	}

	RSAPrivateCrtKey privada() {
		return privada;
	}

	RSAPublicKey publica() {
		return publica;
	}

	String kid() {
		return kid;
	}

	// Só a parte pública: é o que pode ser publicado
	Map<String, Object> jwk() {
		Map<String, Object> jwk = new LinkedHashMap<>();
		jwk.put("kty", "RSA");
		jwk.put("use", "sig");
		jwk.put("alg", "RS256");
		jwk.put("kid", kid);
		jwk.put("n", base64Url(publica.getModulus()));
		jwk.put("e", base64Url(publica.getPublicExponent()));
		return jwk;
	}

	private String thumbprint() {
		String canonico = "{\"e\":\"" + base64Url(publica.getPublicExponent()) + "\",\"kty\":\"RSA\",\"n\":\""
				+ base64Url(publica.getModulus()) + "\"}";
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonico.getBytes(StandardCharsets.UTF_8));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	// Inteiro sem sinal, big-endian, sem o byte zero que o BigInteger põe à frente
	private static String base64Url(BigInteger valor) {
		byte[] bytes = valor.toByteArray();
		if (bytes.length > 1 && bytes[0] == 0) {
			bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
		}
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}
}
