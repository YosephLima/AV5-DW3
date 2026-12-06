# Funções usadas pelos roteiros (roteiro.sh e microsservicos.sh). Não roda sozinho: é carregado com source.
#
# B é o endereço do automanager. Rotas que começam com http vão direto para aquele endereço (é assim que
# os roteiros chamam os microsserviços); as demais são relativas a B.

B=${B:-http://localhost:8080}
falhas=0
total=0

url() {
	case $1 in
	http*) echo "$1" ;;
	*) echo "$B$1" ;;
	esac
}

# Faz login no automanager e devolve só o token
login() {
	curl -s -X POST "$B/login" -H 'Content-Type: application/json' \
		-d "{\"nomeUsuario\":\"$1\",\"senha\":\"$2\"}" | grep -o '"token":"[^"]*"' | cut -d'"' -f4
}

ok() {
	total=$((total + 1))
	echo "ok     $*"
}

falhou() {
	total=$((total + 1))
	falhas=$((falhas + 1))
	echo "FALHOU $*"
}

# r MÉTODO ROTA CORPO STATUS_ESPERADO [TOKEN]
# Sem TOKEN usa o do administrador; com "-" envia a requisição sem o cabeçalho Authorization
r() {
	local metodo=$1 rota=$2 corpo=$3 esperado=$4 token=${5:-$ADMIN} saida status mensagem
	local args=(-s -i -X "$metodo")
	[ "$token" != "-" ] && args+=(-H "Authorization: Bearer $token")
	[ -n "$corpo" ] && args+=(-H 'Content-Type: application/json' -d "$corpo")
	saida=$(curl "${args[@]}" "$(url "$rota")")
	status=$(echo "$saida" | grep -m1 '^HTTP' | tr -d '\r' | cut -d' ' -f2)
	mensagem=$(echo "$saida" | tail -1 | grep -o '"message":"[^"]*"')
	if [ "$status" = "$esperado" ]; then
		ok "$metodo $rota -> $status $mensagem"
	else
		falhou "$metodo $rota -> ${status:-sem resposta} (esperado $esperado) $mensagem"
	fi
}

# Corpo da resposta de um GET, com o token dado ("-" para não enviar nenhum)
corpo() {
	local rota=$1 token=$2
	if [ "$token" = "-" ]; then
		curl -s "$(url "$rota")"
	else
		curl -s -H "Authorization: Bearer $token" "$(url "$rota")"
	fi
}

# tem ROTA TEXTO [TOKEN]: confere que a resposta do GET traz o texto (expressão do grep -E)
tem() {
	local rota=$1 texto=$2 token=${3:-$ADMIN}
	if corpo "$rota" "$token" | grep -qE "$texto"; then
		ok "GET $rota traz \"$texto\""
	else
		falhou "GET $rota não trouxe \"$texto\""
	fi
}

# sem ROTA TEXTO [TOKEN]: confere que a resposta do GET não traz o texto
sem() {
	local rota=$1 texto=$2 token=${3:-$ADMIN}
	if corpo "$rota" "$token" | grep -qE "$texto"; then
		falhou "GET $rota trouxe \"$texto\", que não deveria aparecer"
	else
		ok "GET $rota não traz \"$texto\""
	fi
}

entrar_como_admin() {
	ADMIN=$(login admin 123456)
	if [ -z "$ADMIN" ]; then
		echo "Não foi possível fazer login como admin em $B. O automanager está no ar, recém-iniciado?"
		exit 1
	fi
}

resultado() {
	echo
	echo "$((total - falhas)) de $total verificações passaram"
	[ "$falhas" -eq 0 ]
}
