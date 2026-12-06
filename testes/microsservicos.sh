#!/usr/bin/env bash
# Roteiro de verificação dos 5 microsserviços da ATVV. Confere a segurança (token e perfis), o conteúdo
# de cada API sobre os dados da Volkswagen (empresa 2 do seed) e os links HAL.
#
# Precisa do automanager e dos 5 serviços no ar. As verificações usam só a empresa 2, que o roteiro.sh
# não altera, então tanto faz rodar antes ou depois dele:
#   ./testes/microsservicos.sh
#   B=http://localhost:18080 ./testes/microsservicos.sh   (automanager em outra porta)
#
# Os endereços dos serviços podem ser trocados com CLIENTES, FUNCIONARIOS, CATALOGO, VENDAS e VEICULOS.

cd "$(dirname "$0")" || exit 1
source ./comum.sh

CLIENTES=${CLIENTES:-http://localhost:8081}
FUNCIONARIOS=${FUNCIONARIOS:-http://localhost:8082}
CATALOGO=${CATALOGO:-http://localhost:8083}
VENDAS=${VENDAS:-http://localhost:8084}
VEICULOS=${VEICULOS:-http://localhost:8085}

APIS=("$CLIENTES/empresas/2/clientes" "$FUNCIONARIOS/empresas/2/funcionarios" "$CATALOGO/empresas/2/catalogo"
	"$VENDAS/empresas/2/vendas" "$VEICULOS/empresas/2/veiculos")

entrar_como_admin
DIRETOR=$(login diretor 123456)
GERENTE=$(login gerente 123456)
VENDEDOR=$(login vwvendedor 123456)
CLIENTE=$(login dompedrocliente 123456)

echo "=== Segurança: só ADMINISTRADOR e DIRETOR, com token emitido pelo automanager"
for api in "${APIS[@]}"; do
	r GET "$api" "" 401 -
	r GET "$api" "" 401 token-invalido
	r GET "$api" "" 403 "$CLIENTE"
	r GET "$api" "" 403 "$VENDEDOR"
	r GET "$api" "" 403 "$GERENTE"
	r GET "$api" "" 200
	r GET "$api" "" 200 "$DIRETOR"
	# HAL, com links só para os microsserviços: o endereço do automanager nunca aparece
	tem "$api" '"_links"' "$DIRETOR"
	sem "$api" "$B|automanager:8080|localhost:8080/" "$DIRETOR"
done
# As APIs são só de leitura
r POST "$CLIENTES/empresas/2/clientes" '{"nome":"x"}' 405

echo
echo "=== Clientes"
tem "$CLIENTES/empresas/2/clientes" "Mariana Costa" "$DIRETOR"
tem "$CLIENTES/empresas/2/clientes" "Rafael Souza" "$DIRETOR"
sem "$CLIENTES/empresas/2/clientes" "Lucas Andrade" "$DIRETOR"
# Os veículos vêm junto do cliente: o Rafael tem a t-cross e a amarok
tem "$CLIENTES/empresas/2/clientes/9" '"modelo":"amarok"' "$DIRETOR"
r GET "$CLIENTES/empresas/2/clientes/8" "" 200 "$DIRETOR"
r GET "$CLIENTES/empresas/2/clientes/7" "" 404 "$DIRETOR"
r GET "$CLIENTES/empresas/2/clientes/3" "" 404 "$DIRETOR"
r GET "$CLIENTES/empresas/99/clientes" "" 404 "$DIRETOR"

echo
echo "=== Funcionários"
tem "$FUNCIONARIOS/empresas/2/funcionarios" "Lucas Andrade" "$DIRETOR"
sem "$FUNCIONARIOS/empresas/2/funcionarios" "Mariana Costa" "$DIRETOR"
tem "$FUNCIONARIOS/empresas/1/funcionarios?perfil=GERENTE" '"perfis":\["GERENTE"\]' "$DIRETOR"
sem "$FUNCIONARIOS/empresas/1/funcionarios?perfil=GERENTE" '"VENDEDOR"' "$DIRETOR"
r GET "$FUNCIONARIOS/empresas/2/funcionarios?perfil=CLIENTE" "" 400 "$DIRETOR"
r GET "$FUNCIONARIOS/empresas/2/funcionarios/7" "" 200 "$DIRETOR"
r GET "$FUNCIONARIOS/empresas/2/funcionarios/8" "" 404 "$DIRETOR"

echo
echo "=== Catálogo: só o que pode ser vendido hoje"
tem "$CATALOGO/empresas/2/catalogo" "Pastilha de freio dianteira" "$DIRETOR"
tem "$CATALOGO/empresas/2/catalogo" "Troca de óleo" "$DIRETOR"
# O filtro de óleo está sem estoque
sem "$CATALOGO/empresas/2/catalogo" "Filtro de óleo" "$DIRETOR"
r GET "$CATALOGO/empresas/99/catalogo" "" 404 "$DIRETOR"

echo
echo "=== Vendas por período"
tem "$VENDAS/empresas/2/vendas" '"quantidadeVendas":3' "$DIRETOR"
tem "$VENDAS/empresas/2/vendas" '"valorTotal":1178.0' "$DIRETOR"
tem "$VENDAS/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" '"quantidadeVendas":2' "$DIRETOR"
tem "$VENDAS/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" '"valorTotal":660.0' "$DIRETOR"
sem "$VENDAS/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30" VW-2026-0001 "$DIRETOR"
# O óleo da primeira venda saiu com o preço da época (42), não com o atual (45)
tem "$VENDAS/empresas/2/vendas?inicio=2026-10-01&fim=2026-10-31" '"valorUnitario":42.0' "$DIRETOR"
r GET "$VENDAS/empresas/2/vendas?inicio=2026-12-01&fim=2026-11-01" "" 400 "$DIRETOR"
r GET "$VENDAS/empresas/2/vendas?inicio=ontem" "" 400 "$DIRETOR"
r GET "$VENDAS/empresas/99/vendas" "" 404 "$DIRETOR"

echo
echo "=== Veículos atendidos (consome o microsserviço de vendas)"
tem "$VEICULOS/empresas/2/veiculos" '"modelo":"polo"' "$DIRETOR"
tem "$VEICULOS/empresas/2/veiculos" '"modelo":"t-cross"' "$DIRETOR"
# A amarok é do Rafael, mas nunca passou pela loja
sem "$VEICULOS/empresas/2/veiculos" '"modelo":"amarok"' "$DIRETOR"
tem "$VEICULOS/empresas/2/veiculos/2" '"atendimentos":2' "$DIRETOR"
tem "$VEICULOS/empresas/2/veiculos/2" "$CLIENTES/empresas/2/clientes/8" "$DIRETOR"
sem "$VEICULOS/empresas/2/veiculos?inicio=2026-10-01&fim=2026-10-31" '"modelo":"t-cross"' "$DIRETOR"
r GET "$VEICULOS/empresas/2/veiculos/4" "" 404 "$DIRETOR"
r GET "$VEICULOS/empresas/2/veiculos?inicio=2026-12-01&fim=2026-11-01" "" 400 "$DIRETOR"
r GET "$VEICULOS/empresas/99/veiculos" "" 404 "$DIRETOR"

resultado
