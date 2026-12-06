package com.autobots.microsservicos.comum.seguranca;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.security.config.annotation.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationFilter;
import org.springframework.web.client.RestTemplate;

import com.autobots.microsservicos.comum.http.ConfiguracaoHttp;

/**
 * Segurança comum a todos os microsserviços. Eles não emitem tokens: conferem o JWT que o
 * automanager emitiu no login. A assinatura (RS256) é conferida com a chave pública que o
 * automanager publica em /.well-known/jwks.json, buscada na primeira requisição e guardada em
 * cache; um "kid" desconhecido (o automanager reiniciou com outra chave) faz a busca de novo.
 *
 * Além da assinatura e da validade, o token precisa vir do emissor certo e trazer, no claim
 * "perfis", ADMINISTRADOR ou DIRETOR, os perfis de quem consulta as APIs. Os demais recebem 403.
 */
@Configuration
@EnableWebSecurity
@PropertySource("classpath:comum.properties")
public class ConfiguracaoSeguranca extends WebSecurityConfigurerAdapter {
	public static final String CLAIM_PERFIS = "perfis";
	public static final String[] PERFIS_COM_ACESSO = { "ADMINISTRADOR", "DIRETOR" };
	public static final String CAMINHO_CHAVES = "/.well-known/jwks.json";

	@Value("${automanager.url}")
	private String automanager;
	@Value("${jwt.emissor}")
	private String emissor;

	@Override
	protected void configure(HttpSecurity http) throws Exception {
		RespostasSeguranca respostas = new RespostasSeguranca();
		http.csrf().disable().httpBasic().disable().formLogin().disable().logout().disable();
		http.sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS);
		// As mensagens de erro (sendError) são montadas na rota /error
		http.authorizeRequests().antMatchers("/error").permitAll().anyRequest().hasAnyRole(PERFIS_COM_ACESSO);
		http.exceptionHandling().authenticationEntryPoint(respostas).accessDeniedHandler(respostas);
		http.oauth2ResourceServer(servidor -> servidor
				.authenticationEntryPoint(respostas)
				.accessDeniedHandler(respostas)
				.jwt(jwt -> jwt.jwtAuthenticationConverter(conversorPerfis()))
				// Falha ao buscar a chave pública responde 503, e não 500
				.withObjectPostProcessor(new ObjectPostProcessor<BearerTokenAuthenticationFilter>() {
					@Override
					public <O extends BearerTokenAuthenticationFilter> O postProcess(O filtro) {
						filtro.setAuthenticationFailureHandler(respostas);
						return filtro;
					}
				}));
	}

	@Bean
	JwtDecoder decodificadorJwt(@Qualifier(ConfiguracaoHttp.CHAVES) RestTemplate restTemplate) {
		NimbusJwtDecoder decodificador = NimbusJwtDecoder.withJwkSetUri(automanager + CAMINHO_CHAVES)
				.restOperations(restTemplate).build();
		decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(emissor));
		return decodificador;
	}

	// Claim "perfis": ["DIRETOR"] vira a autoridade ROLE_DIRETOR, como no automanager
	static JwtAuthenticationConverter conversorPerfis() {
		JwtGrantedAuthoritiesConverter perfis = new JwtGrantedAuthoritiesConverter();
		perfis.setAuthoritiesClaimName(CLAIM_PERFIS);
		perfis.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
		conversor.setJwtGrantedAuthoritiesConverter(perfis);
		return conversor;
	}
}
