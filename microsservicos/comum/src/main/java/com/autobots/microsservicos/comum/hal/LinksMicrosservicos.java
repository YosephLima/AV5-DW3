package com.autobots.microsservicos.comum.hal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

/**
 * Links HATEOAS de um microsserviço para outro, montados com os endereços públicos (links.*).
 * Os links para as rotas do próprio serviço usam o endereço da requisição (linkTo/methodOn).
 * Nenhum link aponta para o automanager: quem consome as APIs não precisa conhecê-lo.
 */
@Component
public class LinksMicrosservicos {
	@Value("${links.clientes}")
	private String clientes;
	@Value("${links.funcionarios}")
	private String funcionarios;
	@Value("${links.vendas}")
	private String vendas;
	@Value("${links.veiculos}")
	private String veiculos;

	public Link cliente(long empresaId, long id) {
		return Link.of(clientes + "/empresas/" + empresaId + "/clientes/" + id, "cliente");
	}

	public Link funcionario(long empresaId, long id) {
		return Link.of(funcionarios + "/empresas/" + empresaId + "/funcionarios/" + id, "funcionario");
	}

	public Link veiculo(long empresaId, long id) {
		return Link.of(veiculos + "/empresas/" + empresaId + "/veiculos/" + id, "veiculo");
	}

	public Link vendas(long empresaId) {
		return Link.of(vendas + "/empresas/" + empresaId + "/vendas{?inicio,fim}", "vendas");
	}
}
