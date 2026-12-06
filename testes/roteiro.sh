#!/usr/bin/env bash
# Roteiro de verificação do automanager: cada linha faz uma requisição e confere o status HTTP esperado.
# Os ids partem do seed, então rode com o banco recém-criado (no compose, depois de docker compose down -v):
#   ./testes/roteiro.sh                          (automanager em http://localhost:8080)
#   B=http://localhost:18080 ./testes/roteiro.sh (outra porta)
#
# A parte 1 repete o CRUD da ATVIII com o token do administrador, já com os itens de venda da ATVV.
# A parte 2 percorre a Tabela 1 da ATVIV com o token de cada perfil. A parte 3 confere o perfil
# DIRETOR e o filtro de período, que entraram na ATVV.
#
# O seed tem as empresas 1 (Toyota) e 2 (Volkswagen), os usuários 1 a 9, os veículos 1 a 4, as
# mercadorias 1 a 4, os serviços 1 a 5 e as vendas 1 a 5. Tudo que este roteiro cria vem depois disso.

cd "$(dirname "$0")" || exit 1
source ./comum.sh

entrar_como_admin

echo "=== Parte 1: CRUD da ATVIII, como administrador"

# Consultas sobre o seed
for rota in /empresas /usuarios /veiculos /mercadorias /servicos /vendas /telefones /enderecos /documentos /emails /credenciais \
	/empresas/1/usuarios /empresas/1/mercadorias /empresas/1/servicos /empresas/1/vendas /empresas/2/vendas \
	/usuarios/3/vendas /usuarios/3/veiculos /usuarios/2/mercadorias /veiculos/1/vendas /vendas/1 /usuarios/1 /usuarios/4 /empresas/1; do
	r GET $rota "" 200
done
r GET /vendas/99 "" 404

# Empresa: é a 3
r POST /empresas '{"razaoSocial":"Fiat Serviços Ltda","nomeFantasia":"Fiat Car Care"}' 201
r POST /empresas '{"nomeFantasia":"sem razao"}' 400
r POST /empresas '{"id":1,"razaoSocial":"x"}' 409
r PUT /empresas/3 '{"nomeFantasia":"Fiat Car Care Betim"}' 200
r POST /empresas/3/telefones '{"ddd":"31","numero":"40028922"}' 201
r POST /empresas/3/endereco '{"estado":"MG","cidade":"Betim","bairro":"Centro","rua":"Rodovia Fernão Dias","numero":"1","codigoPostal":"32530-000"}' 201
r POST /empresas/3/endereco '{"estado":"SP","cidade":"x","bairro":"x","rua":"x","numero":"1","codigoPostal":"1"}' 409

# Usuários, itens embutidos e credenciais: Ana é a 10 e Beto o 11
r POST /empresas/3/usuarios '{"nome":"Ana Cliente","perfis":["CLIENTE"],"emails":[{"endereco":"ana@fiat.com"}],"documentos":[{"tipo":"CPF","numero":"99988877766","dataEmissao":"2020-01-01"}],"credenciais":[{"tipo":"usuario-senha","nomeUsuario":"ana","senha":"segredo"}]}' 201
r POST /empresas/3/usuarios '{"nome":"Beto Vendedor","perfis":["VENDEDOR"]}' 201
r POST /empresas/3/usuarios '{"nome":"Sem perfil"}' 400
r POST /empresas/3/usuarios '{"nome":"Perfil da ATVIII","perfis":["FUNCIONARIO"]}' 400
r POST /empresas/3/usuarios '{"nome":"Cred sem tipo","perfis":["CLIENTE"],"credenciais":[{"nomeUsuario":"x","senha":"y"}]}' 400
r POST /usuarios/10/telefones '{"ddd":"31","numero":"99999"}' 201
r POST /usuarios/10/emails '{"endereco":"ana2@fiat.com"}' 201
r POST /usuarios/10/documentos '{"tipo":"RG","numero":"1234","dataEmissao":"2010-05-05"}' 201
r POST /usuarios/10/documentos '{"tipo":"RG","numero":"1234","dataEmissao":"2010-05-05"}' 409
r POST /usuarios/10/endereco '{"estado":"MG","cidade":"Contagem","bairro":"Centro","rua":"Rua A","numero":"10","codigoPostal":"32000-000"}' 201
r POST /usuarios/10/credenciais '{"tipo":"codigo-barra","codigo":123456789}' 201
r POST /usuarios/10/credenciais '{"tipo":"usuario-senha","nomeUsuario":"ana","senha":"outra"}' 409
r PUT /usuarios/10 '{"nomeSocial":"Aninha","perfis":["CLIENTE","FORNECEDOR"]}' 200
r PUT /emails/7 '{"endereco":"invalido"}' 400

# Vínculo de usuário com empresa
r PUT /empresas/3/usuarios/10 "" 204
r PUT /empresas/3/usuarios/1 "" 409
r DELETE /empresas/3/usuarios/3 "" 404

# Veículo 5, mercadoria 5 (10 unidades), serviço 6 e fornecedor
r POST /usuarios/10/veiculos '{"tipo":"HATCH","modelo":"argo","placa":"FIA-1234"}' 201
r POST /usuarios/10/veiculos '{"tipo":"CARRO","modelo":"x","placa":"y"}' 400
r PUT /veiculos/5 '{"modelo":"argo trekking"}' 200
r POST /empresas/3/mercadorias '{"nome":"Pastilha de freio","quantidade":10,"valor":120.5,"validade":"2030-01-01","fabricacao":"2025-01-01"}' 201
r POST /empresas/3/servicos '{"nome":"Troca de pastilha","valor":80}' 201
r PUT /servicos/6 '{"valor":90}' 200
r PUT /usuarios/2/mercadorias/5 "" 204
r PUT /usuarios/3/mercadorias/5 "" 400
r PUT /mercadorias/5 '{"valor":130.0}' 200

# Regras da venda. Cada item aponta uma mercadoria ou um serviço do catálogo da empresa; sem
# quantidade, vale 1. A venda 6 tira 1 pastilha do estoque, que fica com 9
r POST /empresas/3/vendas '{"identificacao":"F-001","clienteId":10,"funcionarioId":11,"veiculoId":5,"itens":[{"mercadoriaId":5},{"servicoId":6}]}' 201
tem /mercadorias/5 '"quantidade":9'
tem /vendas/6 '"valorTotal":220.0'
r POST /empresas/3/vendas '{"identificacao":"F-001","clienteId":10,"funcionarioId":11,"itens":[{"servicoId":6}]}' 409
r POST /empresas/3/vendas '{"identificacao":"F-002","clienteId":11,"funcionarioId":11,"itens":[{"servicoId":6}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-003","clienteId":3,"funcionarioId":11,"itens":[{"servicoId":6}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-004","clienteId":10,"funcionarioId":11,"veiculoId":1,"itens":[{"servicoId":6}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-005","clienteId":10,"funcionarioId":11,"itens":[{"servicoId":1}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-006","clienteId":10,"funcionarioId":11}' 400
r POST /empresas/3/vendas '{"identificacao":"F-007","clienteId":10,"funcionarioId":11,"itens":[{"servicoId":6,"mercadoriaId":5}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-008","clienteId":10,"funcionarioId":11,"itens":[{"servicoId":6,"quantidade":0}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-009","clienteId":10,"funcionarioId":11,"itens":[{"servicoId":6},{"servicoId":6}]}' 400
r POST /empresas/3/vendas '{"identificacao":"F-010","clienteId":10,"funcionarioId":11,"itens":[{"mercadoriaId":5,"quantidade":50}]}' 409
# O 409 da identificação repetida consumiu um id, por isso esta venda é a 8
r POST /empresas/3/vendas '{"identificacao":"F-011","clienteId":10,"funcionarioId":11,"itens":[{"servicoId":6}]}' 201
r PUT /vendas/8 '{"itens":[{"mercadoriaId":5,"quantidade":2}]}' 200
tem /mercadorias/5 '"quantidade":7'
# A venda pode reaproveitar as 2 unidades que ela mesma já tem: 7 em estoque + 2 = 9, então 10 é demais
r PUT /vendas/8 '{"itens":[{"mercadoriaId":5,"quantidade":9}]}' 200
r PUT /vendas/8 '{"itens":[{"mercadoriaId":5,"quantidade":10}]}' 409
r PUT /vendas/8 '{"itens":[]}' 400
# O preço fica congelado no item: mudar o catálogo não muda a venda
r PUT /servicos/6 '{"valor":500}' 200
tem /vendas/6 '"valorTotal":220.0'

# Exclusões bloqueadas pelo histórico de vendas
r DELETE /usuarios/10 "" 409
r DELETE /veiculos/5 "" 409
r DELETE /servicos/6 "" 409
r DELETE /mercadorias/5 "" 409
r DELETE /empresas/3 "" 409

# Excluir as vendas devolve as mercadorias ao estoque, e aí tudo pode ser excluído
r DELETE /vendas/6 "" 204
r DELETE /vendas/8 "" 204
tem /mercadorias/5 '"quantidade":10'
r DELETE /veiculos/5 "" 204
r DELETE /mercadorias/5 "" 204
r DELETE /servicos/6 "" 204
r DELETE /credenciais/9 "" 204
r DELETE /emails/7 "" 204
r DELETE /documentos/8 "" 204
r DELETE /telefones/7 "" 204
r DELETE /enderecos/10 "" 204
r DELETE /usuarios/10 "" 204
r DELETE /empresas/3 "" 204
r GET /empresas/3 "" 404
# Excluir a empresa só desvincula o usuário, sem apagá-lo
r GET /usuarios/11 "" 200

echo
echo "=== Parte 2: autenticação e Tabela 1 da ATVIV"

# Autenticação
r POST /login '{"nomeUsuario":"admin","senha":"123456"}' 200 -
r POST /login '{"nomeUsuario":"admin","senha":"errada"}' 401 -
r POST /login '{"nomeUsuario":"ninguem","senha":"123456"}' 401 -
r POST /login '{"nomeUsuario":"dompedrofornecedor","senha":"123456"}' 401 -
r GET /usuarios "" 401 -
r GET /usuarios "" 401 token-invalido
# A chave pública que confere os tokens é aberta: é dela que os microsserviços precisam
r GET /.well-known/jwks.json "" 200 -
tem /.well-known/jwks.json '"alg":"RS256"' -
sem /.well-known/jwks.json '"d":' -

GERENTE=$(login gerente 123456)
VENDEDOR=$(login dompedrovendedor 123456)
CLIENTE=$(login dompedrocliente 123456)

# Gerente: usuários gerente, vendedor e cliente; serviços, mercadorias e vendas
r GET /usuarios/5 "" 200 "$GERENTE"
r GET /usuarios/1 "" 200 "$GERENTE"
r GET /usuarios/4 "" 403 "$GERENTE"
r GET /usuarios/2 "" 403 "$GERENTE"
r GET /usuarios/6 "" 403 "$GERENTE"
# Gil é o usuário 12
r POST /empresas/1/usuarios '{"nome":"Gil Gerente","perfis":["GERENTE"],"credenciais":[{"tipo":"usuario-senha","nomeUsuario":"gil","senha":"123456"}]}' 201 "$GERENTE"
r POST /empresas/1/usuarios '{"nome":"Promovido","perfis":["ADMINISTRADOR"]}' 403 "$GERENTE"
r POST /empresas/1/usuarios '{"nome":"Promovido","perfis":["DIRETOR"]}' 403 "$GERENTE"
r PUT /usuarios/1 '{"nomeSocial":"Dom Pedro"}' 200 "$GERENTE"
r PUT /usuarios/1 '{"perfis":["ADMINISTRADOR"]}' 403 "$GERENTE"
r DELETE /usuarios/4 "" 403 "$GERENTE"
r POST /empresas/1/servicos '{"nome":"Lavagem","valor":40}' 201 "$GERENTE"
r PUT /mercadorias/1 '{"valor":310}' 200 "$GERENTE"
# Venda feita pelo gerente (5) para o cliente 3: é a venda 9
r POST /empresas/1/vendas '{"identificacao":"G-001","clienteId":3,"funcionarioId":5,"itens":[{"servicoId":1}]}' 201 "$GERENTE"
r GET /empresas/1 "" 200 "$GERENTE"
r PUT /empresas/1 '{"nomeFantasia":"Outra"}' 403 "$GERENTE"
r GET /credenciais "" 403 "$GERENTE"
GIL=$(login gil 123456)
r GET /usuarios/1 "" 200 "$GIL"

# Vendedor: usuários cliente; lê serviços e mercadorias; cria e lê as próprias vendas
r GET /usuarios/1 "" 200 "$VENDEDOR"
r GET /usuarios/3 "" 200 "$VENDEDOR"
r GET /usuarios/5 "" 403 "$VENDEDOR"
# Carla, cadastrada pelo vendedor, é a usuária 13
r POST /empresas/1/usuarios '{"nome":"Carla Cliente","perfis":["CLIENTE"],"credenciais":[{"tipo":"usuario-senha","nomeUsuario":"carla","senha":"123456"}]}' 201 "$VENDEDOR"
r POST /empresas/1/usuarios '{"nome":"Outro Vendedor","perfis":["VENDEDOR"]}' 403 "$VENDEDOR"
r PUT /usuarios/3 '{"perfis":["VENDEDOR"]}' 403 "$VENDEDOR"
r GET /servicos "" 200 "$VENDEDOR"
r POST /empresas/1/servicos '{"nome":"Polimento","valor":1}' 403 "$VENDEDOR"
# Venda feita pelo vendedor (1) para a Carla: é a venda 10
r POST /empresas/1/vendas '{"identificacao":"V-001","clienteId":13,"funcionarioId":1,"itens":[{"servicoId":1}]}' 201 "$VENDEDOR"
r POST /empresas/1/vendas '{"identificacao":"V-002","clienteId":13,"funcionarioId":5,"itens":[{"servicoId":1}]}' 403 "$VENDEDOR"
r GET /vendas/1 "" 200 "$VENDEDOR"
r GET /vendas/9 "" 403 "$VENDEDOR"
sem /vendas G-001 "$VENDEDOR"
r PUT /vendas/1 '{"itens":[{"servicoId":1}]}' 403 "$VENDEDOR"
r DELETE /vendas/10 "" 403 "$VENDEDOR"

# Cliente: lê o próprio cadastro e as vendas em que foi o cliente
r GET /usuarios/3 "" 200 "$CLIENTE"
r GET /usuarios/1 "" 403 "$CLIENTE"
r GET /vendas/9 "" 200 "$CLIENTE"
r GET /vendas/10 "" 403 "$CLIENTE"
sem /vendas V-001 "$CLIENTE"
r GET /servicos "" 403 "$CLIENTE"
r PUT /usuarios/3 '{"nomeSocial":"Outro"}' 403 "$CLIENTE"
# Id inexistente: o cliente recebe 403, sem descobrir se a venda existe; o administrador recebe 404
r GET /vendas/99 "" 403 "$CLIENTE"
r GET /vendas/99 "" 404

# Perfis alterados valem na hora, mesmo para um token já emitido
CARLA=$(login carla 123456)
r GET /vendas/10 "" 200 "$CARLA"
r PUT /usuarios/13 '{"perfis":["FORNECEDOR"]}' 200
r GET /vendas/10 "" 401 "$CARLA"

echo
echo "=== Parte 3: perfil DIRETOR e filtro de período (ATVV)"

DIRETOR=$(login diretor 123456)

# Lê tudo, de todas as empresas, mas não altera nada
for rota in /empresas /empresas/1 /empresas/2 /usuarios /usuarios/4 /usuarios/7 /veiculos /veiculos/2 /mercadorias /servicos \
	/vendas /vendas/3 /empresas/2/usuarios /empresas/2/mercadorias /empresas/2/servicos /empresas/2/vendas /usuarios/8/veiculos; do
	r GET $rota "" 200 "$DIRETOR"
done
r GET /vendas/99 "" 404 "$DIRETOR"
r GET /credenciais "" 403 "$DIRETOR"
r POST /empresas '{"razaoSocial":"Nova"}' 403 "$DIRETOR"
r PUT /empresas/2 '{"nomeFantasia":"Outra"}' 403 "$DIRETOR"
r POST /empresas/2/usuarios '{"nome":"Novo","perfis":["CLIENTE"]}' 403 "$DIRETOR"
r PUT /mercadorias/2 '{"valor":1}' 403 "$DIRETOR"
r POST /empresas/2/vendas '{"identificacao":"D-001","clienteId":8,"funcionarioId":7,"itens":[{"servicoId":4}]}' 403 "$DIRETOR"
r DELETE /vendas/3 "" 403 "$DIRETOR"
# Os outros perfis não leem o cadastro do diretor
r GET /usuarios/6 "" 403 "$VENDEDOR"

# Vendas da Volkswagen por período: inicio e fim são inclusivos
r GET "/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" "" 200 "$DIRETOR"
tem "/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" VW-2026-0002 "$DIRETOR"
tem "/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" VW-2026-0003 "$DIRETOR"
sem "/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" VW-2026-0001 "$DIRETOR"
tem "/empresas/2/vendas?inicio=2026-10-15&fim=2026-10-15" VW-2026-0001 "$DIRETOR"
sem "/empresas/2/vendas?inicio=2026-11-29" VW-2026-0003 "$DIRETOR"
r GET "/empresas/2/vendas?inicio=2026-12-01&fim=2026-11-01" "" 400 "$DIRETOR"
r GET "/empresas/2/vendas?inicio=01/11/2026" "" 400 "$DIRETOR"

resultado
