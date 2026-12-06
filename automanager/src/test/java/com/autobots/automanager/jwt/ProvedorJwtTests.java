package com.autobots.automanager.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Origem da chave que assina os tokens: arquivo criado na primeira inicialização e reaproveitado
 * nas seguintes (é o que mantém os tokens válidos quando o container reinicia), ou par novo a cada início.
 */
class ProvedorJwtTests {

	@TempDir
	Path pasta;

	private static ProvedorJwt provedor(String arquivo) {
		ProvedorJwt provedor = new ProvedorJwt();
		ReflectionTestUtils.setField(provedor, "chavePrivada", "");
		ReflectionTestUtils.setField(provedor, "arquivoChave", arquivo);
		ReflectionTestUtils.setField(provedor, "emissor", "automanager");
		ReflectionTestUtils.setField(provedor, "duracao", 60000L);
		provedor.prepararChaves();
		return provedor;
	}

	@SuppressWarnings("unchecked")
	private static String kid(ProvedorJwt provedor) {
		List<Map<String, Object>> chaves = (List<Map<String, Object>>) provedor.obterChavesPublicas().get("keys");
		return (String) chaves.get(0).get("kid");
	}

	@Test
	void arquivoECriadoNaPrimeiraVezEReaproveitadoDepois() throws Exception {
		Path arquivo = pasta.resolve("chaves/jwt.pem");

		ProvedorJwt primeiro = provedor(arquivo.toString());
		assertTrue(Files.readString(arquivo).startsWith("-----BEGIN PRIVATE KEY-----"));
		assertEquals(PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(arquivo));
		String token = primeiro.proverJwt("admin", List.of("ADMINISTRADOR"));

		// Outra inicialização com o mesmo arquivo: mesma chave, e o token emitido antes continua valendo
		ProvedorJwt depoisDoReinicio = provedor(arquivo.toString());
		assertEquals(kid(primeiro), kid(depoisDoReinicio));
		assertTrue(depoisDoReinicio.validarJwt(token));
		assertEquals("admin", depoisDoReinicio.obterNomeUsuario(token));
	}

	@Test
	void semArquivoCadaInicializacaoTemUmaChaveNova() {
		assertNotEquals(kid(provedor("")), kid(provedor("")));
	}
}
