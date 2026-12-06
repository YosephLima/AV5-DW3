package com.autobots.automanager;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.autobots.automanager.controles.VendaControle;
import com.autobots.automanager.entidades.CredencialUsuarioSenha;
import com.autobots.automanager.entidades.Documento;
import com.autobots.automanager.entidades.Email;
import com.autobots.automanager.entidades.Empresa;
import com.autobots.automanager.entidades.Endereco;
import com.autobots.automanager.entidades.ItemVenda;
import com.autobots.automanager.entidades.Mercadoria;
import com.autobots.automanager.entidades.Servico;
import com.autobots.automanager.entidades.Telefone;
import com.autobots.automanager.entidades.Usuario;
import com.autobots.automanager.entidades.Veiculo;
import com.autobots.automanager.entidades.Venda;
import com.autobots.automanager.enumeracoes.PerfilUsuario;
import com.autobots.automanager.enumeracoes.TipoDocumento;
import com.autobots.automanager.enumeracoes.TipoVeiculo;
import com.autobots.automanager.repositorios.RepositorioEmpresa;
import com.autobots.automanager.repositorios.RepositorioUsuario;

@SpringBootApplication
public class AutomanagerApplication implements CommandLineRunner {

	@Autowired
	private RepositorioEmpresa repositorioEmpresa;
	@Autowired
	private RepositorioUsuario repositorioUsuario;
	@Autowired
	private PasswordEncoder codificador;

	public static void main(String[] args) {
		// Mensagens de validação em português (o validador usa o idioma padrão da JVM)
		Locale.setDefault(new Locale("pt", "BR"));
		SpringApplication.run(AutomanagerApplication.class, args);
	}

	@Override
	public void run(String... args) throws Exception {
		// Num banco persistente (perfil postgres) o seed roda só na primeira inicialização
		if (repositorioEmpresa.count() > 0) {
			return;
		}

		Empresa empresa = new Empresa();
		empresa.setRazaoSocial("Car service toyota ltda");
		empresa.setNomeFantasia("Car service manutenção veicular");
		empresa.setCadastro(new Date());

		Endereco enderecoEmpresa = new Endereco();
		enderecoEmpresa.setEstado("São Paulo");
		enderecoEmpresa.setCidade("São Paulo");
		enderecoEmpresa.setBairro("Centro");
		enderecoEmpresa.setRua("Av. São João");
		enderecoEmpresa.setNumero("00");
		enderecoEmpresa.setCodigoPostal("01035-000");

		empresa.setEndereco(enderecoEmpresa);

		Telefone telefoneEmpresa = new Telefone();
		telefoneEmpresa.setDdd("011");
		telefoneEmpresa.setNumero("986454527");

		empresa.getTelefones().add(telefoneEmpresa);

		Usuario vendedor = new Usuario();
		vendedor.setNome("Pedro Alcântara de Bragança e Bourbon");
		vendedor.setNomeSocial("Dom Pedro");
		vendedor.getPerfis().add(PerfilUsuario.VENDEDOR);

		Email emailVendedor = new Email();
		emailVendedor.setEndereco("a@a.com");

		vendedor.getEmails().add(emailVendedor);

		Endereco enderecoVendedor = new Endereco();
		enderecoVendedor.setEstado("São Paulo");
		enderecoVendedor.setCidade("São Paulo");
		enderecoVendedor.setBairro("Jardins");
		enderecoVendedor.setRua("Av. São Gabriel");
		enderecoVendedor.setNumero("00");
		enderecoVendedor.setCodigoPostal("01435-001");

		vendedor.setEndereco(enderecoVendedor);

		empresa.getUsuarios().add(vendedor);

		Telefone telefoneVendedor = new Telefone();
		telefoneVendedor.setDdd("011");
		telefoneVendedor.setNumero("9854633728");

		vendedor.getTelefones().add(telefoneVendedor);

		Documento cpf = new Documento();
		cpf.setDataEmissao(new Date());
		cpf.setNumero("856473819229");
		cpf.setTipo(TipoDocumento.CPF);

		vendedor.getDocumentos().add(cpf);

		CredencialUsuarioSenha credencialVendedor = new CredencialUsuarioSenha();
		credencialVendedor.setInativo(false);
		credencialVendedor.setNomeUsuario("dompedrovendedor");
		credencialVendedor.setSenha(codificador.encode("123456"));
		credencialVendedor.setCriacao(new Date());
		credencialVendedor.setUltimoAcesso(new Date());

		vendedor.getCredenciais().add(credencialVendedor);

		Usuario fornecedor = new Usuario();
		fornecedor.setNome("Componentes varejo de partes automotivas ltda");
		fornecedor.setNomeSocial("Loja do carro, vendas de componentes automotivos");
		fornecedor.getPerfis().add(PerfilUsuario.FORNECEDOR);

		Email emailFornecedor = new Email();
		emailFornecedor.setEndereco("f@f.com");

		fornecedor.getEmails().add(emailFornecedor);

		CredencialUsuarioSenha credencialFornecedor = new CredencialUsuarioSenha();
		credencialFornecedor.setInativo(false);
		credencialFornecedor.setNomeUsuario("dompedrofornecedor");
		credencialFornecedor.setSenha(codificador.encode("123456"));
		credencialFornecedor.setCriacao(new Date());
		credencialFornecedor.setUltimoAcesso(new Date());

		fornecedor.getCredenciais().add(credencialFornecedor);

		Documento cnpj = new Documento();
		cnpj.setDataEmissao(new Date());
		cnpj.setNumero("00014556000100");
		cnpj.setTipo(TipoDocumento.CNPJ);

		fornecedor.getDocumentos().add(cnpj);

		Endereco enderecoFornecedor = new Endereco();
		enderecoFornecedor.setEstado("Rio de Janeiro");
		enderecoFornecedor.setCidade("Rio de Janeiro");
		enderecoFornecedor.setBairro("Centro");
		enderecoFornecedor.setRua("Av. República do chile");
		enderecoFornecedor.setNumero("00");
		enderecoFornecedor.setCodigoPostal("20031-170");

		fornecedor.setEndereco(enderecoFornecedor);

		empresa.getUsuarios().add(fornecedor);
		
		Mercadoria rodaLigaLeve = new Mercadoria();
		rodaLigaLeve.setCadastro(new Date());
		rodaLigaLeve.setFabricacao(new Date());
		rodaLigaLeve.setNome("Roda de liga leve modelo toyota etios");
		rodaLigaLeve.setValidade(dia("2030-12-31", 0, 0));
		// 30 no estoque, menos uma roda em cada venda abaixo
		rodaLigaLeve.setQuantidade(28L);
		rodaLigaLeve.setValor(300.0);
		rodaLigaLeve.setDescricao("Roda de liga leve original de fábrica da toyta para modelos do tipo hatch");

		empresa.getMercadorias().add(rodaLigaLeve);

		fornecedor.getMercadorias().add(rodaLigaLeve);

		Usuario cliente = new Usuario();
		cliente.setNome("Pedro Alcântara de Bragança e Bourbon");
		cliente.setNomeSocial("Dom pedro cliente");
		cliente.getPerfis().add(PerfilUsuario.CLIENTE);

		Email emailCliente = new Email();
		emailCliente.setEndereco("c@c.com");

		cliente.getEmails().add(emailCliente);

		Documento cpfCliente = new Documento();
		cpfCliente.setDataEmissao(new Date());
		cpfCliente.setNumero("12584698533");
		cpfCliente.setTipo(TipoDocumento.CPF);

		cliente.getDocumentos().add(cpfCliente);

		CredencialUsuarioSenha credencialCliente = new CredencialUsuarioSenha();
		credencialCliente.setInativo(false);
		credencialCliente.setNomeUsuario("dompedrocliente");
		credencialCliente.setSenha(codificador.encode("123456"));
		credencialCliente.setCriacao(new Date());
		credencialCliente.setUltimoAcesso(new Date());

		cliente.getCredenciais().add(credencialCliente);

		Endereco enderecoCliente = new Endereco();
		enderecoCliente.setEstado("São Paulo");
		enderecoCliente.setCidade("São José dos Campos");
		enderecoCliente.setBairro("Centro");
		enderecoCliente.setRua("Av. Dr. Nelson D'Ávila");
		enderecoCliente.setNumero("00");
		enderecoCliente.setCodigoPostal("12245-070");

		cliente.setEndereco(enderecoCliente);
		
		Veiculo veiculo = new Veiculo();
		veiculo.setPlaca("ABC-0000");
		veiculo.setModelo("corolla-cross");
		veiculo.setTipo(TipoVeiculo.SUV);
		veiculo.setProprietario(cliente);
		
		cliente.getVeiculos().add(veiculo);
		
		empresa.getUsuarios().add(cliente);

		// Um usuário por perfil da Tabela 1 (ATVIV). Entram depois dos demais para os ids do
		// vendedor (1), do fornecedor (2) e do cliente (3) continuarem os da ATVIII
		empresa.getUsuarios().add(usuarioComLogin("Administrador do sistema", PerfilUsuario.ADMINISTRADOR, "admin"));
		empresa.getUsuarios().add(usuarioComLogin("Gerente da loja", PerfilUsuario.GERENTE, "gerente"));

		Servico trocaRodas = new Servico();
		trocaRodas.setDescricao("Troca das rodas do carro por novas");
		trocaRodas.setNome("Troca de rodas");
		trocaRodas.setValor(50.0);
		trocaRodas.setCadastro(new Date());

		Servico alinhamento = new Servico();
		alinhamento.setDescricao("Alinhamento das rodas do carro");
		alinhamento.setNome("Alinhamento de rodas");
		alinhamento.setValor(50.0);
		alinhamento.setCadastro(new Date());

		empresa.getServicos().add(trocaRodas);
		empresa.getServicos().add(alinhamento);

		Venda venda = new Venda();
		venda.setCadastro(new Date());
		venda.setCliente(cliente);
		venda.getItens().add(ItemVenda.de(rodaLigaLeve, 1));
		venda.setIdentificacao("1234698745");
		venda.setFuncionario(vendedor);
		venda.getItens().add(ItemVenda.de(trocaRodas, 1));
		venda.getItens().add(ItemVenda.de(alinhamento, 1));
		venda.setVeiculo(veiculo);
		veiculo.getVendas().add(venda);

		empresa.getVendas().add(venda);

		Servico balanceamento = new Servico();
		balanceamento.setDescricao("Balanceamento das rodas do carro");
		balanceamento.setNome("Balanceamento de rodas");
		balanceamento.setValor(30.0);
		balanceamento.setCadastro(new Date());

		empresa.getServicos().add(balanceamento);

		// A segunda venda reaproveita a roda e o alinhamento do catálogo
		Venda venda2 = new Venda();
		venda2.setCadastro(new Date());
		venda2.setCliente(cliente);
		venda2.getItens().add(ItemVenda.de(rodaLigaLeve, 1));
		venda2.setIdentificacao("1234698749");
		venda2.setFuncionario(vendedor);
		venda2.getItens().add(ItemVenda.de(balanceamento, 1));
		venda2.getItens().add(ItemVenda.de(alinhamento, 1));
		venda2.setVeiculo(veiculo);
		veiculo.getVendas().add(venda2);

		empresa.getVendas().add(venda2);

		repositorioEmpresa.save(empresa);

		// ATVV: o diretor (usuário 6) não pertence a uma loja, ele consulta todas
		Usuario diretor = usuarioComLogin("Diretoria do grupo", PerfilUsuario.DIRETOR, "diretor");
		diretor.getEmails().add(email("diretoria@autobots.com"));
		repositorioUsuario.save(diretor);

		semearVolkswagen();
	}

	/**
	 * Segunda loja (ATVV), para as APIs terem mais de uma empresa e vendas em datas diferentes:
	 *
	 * <pre>
	 * usuários 7 vendedor (vwvendedor), 8 cliente Mariana, 9 cliente Rafael
	 * veículos 2 (Polo, da Mariana), 3 (T-Cross, do Rafael) e 4 (Amarok, do Rafael, nunca atendido)
	 * mercadorias 2 pastilha, 3 óleo, 4 filtro (esgotado); serviços 4 revisão, 5 troca de óleo
	 * vendas 3 (15/10/2026), 4 (10/11/2026) e 5 (28/11/2026)
	 * </pre>
	 */
	private void semearVolkswagen() {
		Empresa empresa = new Empresa();
		empresa.setRazaoSocial("Auto Center Volkswagen ltda");
		empresa.setNomeFantasia("VW Auto Center");
		empresa.setCadastro(dia("2026-09-01", 9, 0));
		empresa.setEndereco(endereco("São Paulo", "São Bernardo do Campo", "Centro", "Via Anchieta", "1500", "09823-000"));
		empresa.getTelefones().add(telefone("011", "43215678"));

		Usuario vendedor = usuarioComLogin("Lucas Andrade", PerfilUsuario.VENDEDOR, "vwvendedor");
		vendedor.getEmails().add(email("lucas@vwautocenter.com"));
		vendedor.getTelefones().add(telefone("011", "912345678"));
		vendedor.getDocumentos().add(documento(TipoDocumento.CPF, "32165498700"));
		vendedor.setEndereco(endereco("São Paulo", "São Bernardo do Campo", "Rudge Ramos", "Rua Tasman", "45", "09640-000"));

		Usuario mariana = new Usuario();
		mariana.setNome("Mariana Costa");
		mariana.getPerfis().add(PerfilUsuario.CLIENTE);
		mariana.getEmails().add(email("mariana@email.com"));
		mariana.getTelefones().add(telefone("011", "988776655"));
		mariana.getDocumentos().add(documento(TipoDocumento.CPF, "11122233344"));
		mariana.getDocumentos().add(documento(TipoDocumento.CNH, "04567891234"));
		mariana.setEndereco(endereco("São Paulo", "Santo André", "Jardim", "Rua das Figueiras", "300", "09080-300"));
		Veiculo polo = veiculo(mariana, TipoVeiculo.HATCH, "polo", "VWB-2024");

		Usuario rafael = new Usuario();
		rafael.setNome("Rafael Souza");
		rafael.setNomeSocial("Rafa");
		rafael.getPerfis().add(PerfilUsuario.CLIENTE);
		rafael.getTelefones().add(telefone("011", "977665544"));
		rafael.getDocumentos().add(documento(TipoDocumento.CPF, "55566677788"));
		rafael.setEndereco(endereco("São Paulo", "São Caetano do Sul", "Centro", "Rua Manoel Coelho", "600", "09510-101"));
		Veiculo tCross = veiculo(rafael, TipoVeiculo.SUV, "t-cross", "VWC-3030");
		veiculo(rafael, TipoVeiculo.PICKUP, "amarok", "VWD-4040");

		empresa.getUsuarios().add(vendedor);
		empresa.getUsuarios().add(mariana);
		empresa.getUsuarios().add(rafael);

		// Estoque já descontado das vendas abaixo: 40 - 1 pastilhas, 100 - 12 litros de óleo
		Mercadoria pastilha = mercadoria("Pastilha de freio dianteira", "Jogo de pastilhas para Polo, Virtus e T-Cross",
				180.0, 39L);
		Mercadoria oleo = mercadoria("Óleo de motor 5W30 sintético 1 L", "Óleo sintético aprovado pela Volkswagen",
				45.0, 88L);
		Mercadoria filtro = mercadoria("Filtro de óleo", "Filtro de óleo para motores 1.0 TSI", 35.0, 0L);
		empresa.getMercadorias().add(pastilha);
		empresa.getMercadorias().add(oleo);
		empresa.getMercadorias().add(filtro);

		Servico revisao = servico("Revisão de 10.000 km", "Revisão do plano de manutenção da montadora", 350.0);
		Servico trocaOleo = servico("Troca de óleo", "Troca do óleo e do filtro, com descarte correto", 60.0);
		empresa.getServicos().add(revisao);
		empresa.getServicos().add(trocaOleo);

		// Na primeira venda o óleo custava 42: o item guarda o preço daquele dia
		ItemVenda oleoMaisBarato = ItemVenda.de(oleo, 4);
		oleoMaisBarato.setValorUnitario(42.0);
		empresa.getVendas().add(venda("VW-2026-0001", dia("2026-10-15", 10, 30), mariana, vendedor, polo,
				ItemVenda.de(revisao, 1), oleoMaisBarato));
		empresa.getVendas().add(venda("VW-2026-0002", dia("2026-11-10", 14, 0), rafael, vendedor, tCross,
				ItemVenda.de(pastilha, 1), ItemVenda.de(trocaOleo, 1), ItemVenda.de(oleo, 4)));
		empresa.getVendas().add(venda("VW-2026-0003", dia("2026-11-28", 16, 45), mariana, vendedor, polo,
				ItemVenda.de(trocaOleo, 1), ItemVenda.de(oleo, 4)));

		repositorioEmpresa.save(empresa);
	}

	private static Date dia(String data, int hora, int minuto) {
		return Date.from(LocalDate.parse(data).atTime(hora, minuto).atZone(VendaControle.FUSO).toInstant());
	}

	private static Endereco endereco(String estado, String cidade, String bairro, String rua, String numero,
			String codigoPostal) {
		Endereco endereco = new Endereco();
		endereco.setEstado(estado);
		endereco.setCidade(cidade);
		endereco.setBairro(bairro);
		endereco.setRua(rua);
		endereco.setNumero(numero);
		endereco.setCodigoPostal(codigoPostal);
		return endereco;
	}

	private static Telefone telefone(String ddd, String numero) {
		Telefone telefone = new Telefone();
		telefone.setDdd(ddd);
		telefone.setNumero(numero);
		return telefone;
	}

	private static Email email(String endereco) {
		Email email = new Email();
		email.setEndereco(endereco);
		return email;
	}

	private static Documento documento(TipoDocumento tipo, String numero) {
		Documento documento = new Documento();
		documento.setTipo(tipo);
		documento.setNumero(numero);
		documento.setDataEmissao(dia("2015-03-10", 0, 0));
		return documento;
	}

	private static Veiculo veiculo(Usuario proprietario, TipoVeiculo tipo, String modelo, String placa) {
		Veiculo veiculo = new Veiculo();
		veiculo.setTipo(tipo);
		veiculo.setModelo(modelo);
		veiculo.setPlaca(placa);
		veiculo.setProprietario(proprietario);
		proprietario.getVeiculos().add(veiculo);
		return veiculo;
	}

	private static Mercadoria mercadoria(String nome, String descricao, double valor, long quantidade) {
		Mercadoria mercadoria = new Mercadoria();
		mercadoria.setNome(nome);
		mercadoria.setDescricao(descricao);
		mercadoria.setValor(valor);
		mercadoria.setQuantidade(quantidade);
		mercadoria.setCadastro(dia("2026-09-01", 9, 0));
		mercadoria.setFabricacao(dia("2026-03-01", 0, 0));
		mercadoria.setValidade(dia("2029-06-30", 0, 0));
		return mercadoria;
	}

	private static Servico servico(String nome, String descricao, double valor) {
		Servico servico = new Servico();
		servico.setNome(nome);
		servico.setDescricao(descricao);
		servico.setValor(valor);
		servico.setCadastro(dia("2026-09-01", 9, 0));
		return servico;
	}

	private static Venda venda(String identificacao, Date cadastro, Usuario cliente, Usuario funcionario,
			Veiculo veiculo, ItemVenda... itens) {
		Venda venda = new Venda();
		venda.setIdentificacao(identificacao);
		venda.setCadastro(cadastro);
		venda.setCliente(cliente);
		venda.setFuncionario(funcionario);
		venda.setVeiculo(veiculo);
		veiculo.getVendas().add(venda);
		venda.getItens().addAll(List.of(itens));
		return venda;
	}

	private Usuario usuarioComLogin(String nome, PerfilUsuario perfil, String nomeUsuario) {
		Usuario usuario = new Usuario();
		usuario.setNome(nome);
		usuario.getPerfis().add(perfil);
		CredencialUsuarioSenha credencial = new CredencialUsuarioSenha();
		credencial.setInativo(false);
		credencial.setNomeUsuario(nomeUsuario);
		credencial.setSenha(codificador.encode("123456"));
		credencial.setCriacao(new Date());
		usuario.getCredenciais().add(credencial);
		return usuario;
	}
}