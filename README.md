# AutoBots Automanager: microsserviços

[![CI](https://github.com/YosephLima/AV5-DW3/actions/workflows/ci.yml/badge.svg)](https://github.com/YosephLima/AV5-DW3/actions/workflows/ci.yml)

Os diretores dos grupos Toyota e Volkswagen querem acompanhar as lojas em tempo real. Para isso, o automanager ganhou **cinco APIs RESTful, cada uma um microsserviço próprio**, protegidas por **JWT**: clientes, funcionários, catálogo, vendas por período e veículos atendidos, sempre por empresa (loja). Os microsserviços conversam entre si quando precisam: o de veículos monta a resposta a partir do de vendas.

Java 17, Spring Boot 2.6 (Web, HATEOAS, Security e OAuth2 Resource Server nos microsserviços; Data JPA, Validation, PostgreSQL e H2 no automanager), JJWT 0.11.5 e Docker Compose.

## O que o projeto entrega

Todas as rotas são `GET`, exigem o token de um `ADMINISTRADOR` ou `DIRETOR` e respondem em HAL (`application/hal+json`).

| Microsserviço | Rotas e parâmetros | O que entrega | Consulta no automanager |
| ------------- | ------------------ | ------------- | ----------------------- |
| clientes (8081) | `/empresas/{id}/clientes` e `/{clienteId}` | clientes da loja com documentos, telefones, emails, endereço e veículos | `/empresas/{id}/usuarios` e `/usuarios/{id}/veiculos` |
| funcionarios (8082) | `/empresas/{id}/funcionarios` e `/{funcionarioId}`, com `?perfil=` opcional (`ADMINISTRADOR`, `GERENTE` ou `VENDEDOR`) | funcionários com os mesmos dados e os perfis | `/empresas/{id}/usuarios` |
| catalogo (8083) | `/empresas/{id}/catalogo` | o que pode ser vendido hoje: mercadorias com estoque e dentro da validade, e os serviços, com data de cadastro, descrição e valor | `/empresas/{id}/mercadorias` e `/servicos` |
| vendas (8084) | `/empresas/{id}/vendas`, com `?inicio=&fim=` opcionais | relatório do período: quantidade e valor somados por mercadoria e serviço, e as vendas com seus itens | `/empresas/{id}/vendas?inicio=&fim=` |
| veiculos (8085) | `/empresas/{id}/veiculos` e `/{veiculoId}`, com `?inicio=&fim=` | veículos que passaram pela loja, com número de atendimentos, último atendimento e valor gasto | microsserviço **vendas** e `/veiculos/{id}` |

As datas usam o formato `aaaa-mm-dd`. O período é inclusivo nas duas pontas e usa a data da venda no fuso de Brasília: `?inicio=2026-11-01&fim=2026-11-30` vai de 1º de novembro, 00h00, a 30 de novembro, 23h59. Data inválida, início depois do fim ou perfil fora da lista respondem `400`. Loja inexistente, registro de outra loja ou veículo nunca atendido respondem `404`.

## Arquitetura

```mermaid
flowchart LR
    consumidor["Sistemas dos grupos<br/>(perfil DIRETOR)"]
    subgraph microsservicos["Microsserviços (sem banco)"]
        clientes["clientes :8081"]
        funcionarios["funcionarios :8082"]
        catalogo["catalogo :8083"]
        vendas["vendas :8084"]
        veiculos["veiculos :8085"]
    end
    automanager["automanager :8080<br/>login, dados e chave pública"]
    banco[("PostgreSQL")]

    consumidor -- "POST /login" --> automanager
    consumidor -- "Bearer token" --> microsservicos
    veiculos -- "GET /empresas/{id}/vendas" --> vendas
    clientes & funcionarios & catalogo & vendas & veiculos -- "REST + token" --> automanager
    automanager --> banco
```

O automanager é o único dono dos dados, num PostgreSQL (ou no H2 em memória, ao rodar com Java). Os microsserviços não têm banco: consultam o automanager por HTTP com `RestTemplate` e montam respostas próprias para os diretores. O código comum aos cinco (segurança, cliente HTTP, tradução de erros, leitura de HAL e modelos de pessoa) fica no módulo `comum` do projeto Maven multi-módulo `microsservicos/`.

Não há API Gateway nem service discovery (Eureka): com cinco serviços em portas fixas, os endereços vêm da configuração. Isso fica como evolução natural se o número de serviços crescer.

## Executando

Com o Docker Compose, os dados ficam num PostgreSQL e sobrevivem aos reinícios. Com Java, o automanager usa o H2 em memória e os dados somem ao encerrar. Nos dois casos, o banco vazio recebe o [seed](#dados-do-seed).

### Com Docker Compose

Só o Docker é necessário. Na raiz do repositório:

```bash
docker compose up --build    # sobe tudo
docker compose down          # para tudo e mantém os dados
docker compose down -v       # para tudo e apaga os dados: a próxima subida começa do seed
```

Sobem o PostgreSQL, o automanager em `http://localhost:8080` e os microsserviços de `8081` a `8085`. As imagens compilam o projeto num estágio e rodam só com o JRE no outro; os microsserviços usam um único `microsservicos/Dockerfile`, com o módulo em `--build-arg MODULO=...`. O volume `dados` guarda o banco, e o `chaves`, a chave privada que assina os tokens, criada na primeira subida: os tokens continuam valendo depois de reiniciar.

### Com Java

Requer o JDK 17 ou superior; cada projeto traz o wrapper `mvnw` (no Windows, `mvnw.cmd`). Em terminais separados:

```bash
cd automanager && ./mvnw spring-boot:run          # porta 8080
cd microsservicos && ./mvnw install -DskipTests   # uma vez, para compilar o módulo comum
cd microsservicos && ./mvnw -pl clientes spring-boot:run   # e da mesma forma funcionarios,
                                                           # catalogo, vendas e veiculos
```

### Configuração

Tudo tem um valor padrão para rodar localmente. As variáveis de ambiente abaixo trocam esses valores:

| Variável | Onde | Para quê | Padrão |
| -------- | ---- | -------- | ------ |
| `SPRING_PROFILES_ACTIVE` | automanager | `postgres` troca o H2 pelo PostgreSQL | vazio: H2 em memória |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | automanager, com o perfil `postgres` | conexão com o PostgreSQL | `localhost`, `5432` e `automanager` nos três últimos |
| `JWT_CHAVE_PRIVADA` | automanager | chave privada RSA em PEM (PKCS#8) que assina os tokens | vazia |
| `JWT_ARQUIVO_CHAVE` | automanager | arquivo com a chave privada; se não existir, é criado com uma chave nova | vazio |
| `JWT_EXPIRATION` | automanager | validade do token, em milissegundos | `3600000` (1 hora) |
| `JWT_EMISSOR` | todos | emissor (`iss`) gravado no token e exigido pelos microsserviços | `automanager` |
| `AUTOMANAGER_URL` | microsserviços | endereço do automanager | `http://localhost:8080` |
| `VENDAS_URL` | veiculos | endereço do microsserviço de vendas | `http://localhost:8084` |
| `LINKS_CLIENTES`, `LINKS_FUNCIONARIOS`, `LINKS_CATALOGO`, `LINKS_VENDAS`, `LINKS_VEICULOS` | microsserviços | endereço público de cada microsserviço, usado nos links HAL | `http://localhost:8081` a `8085` |

Sem `JWT_CHAVE_PRIVADA` nem `JWT_ARQUIVO_CHAVE`, cada início gera um par de chaves novo e invalida os tokens anteriores, o que basta em desenvolvimento. O compose usa `JWT_ARQUIVO_CHAVE`. Uma chave para `JWT_CHAVE_PRIVADA` sai de `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048`. A senha do PostgreSQL no compose vem de `DB_PASSWORD` (padrão `automanager`), que pode ir num `.env` na raiz antes da primeira subida.

No compose, os serviços se encontram pelos nomes da rede (`http://automanager:8080`, `http://vendas:8084`), e os links das respostas continuam em `localhost`, por onde quem está fora do Docker acessa as APIs.

## Dados do seed

O seed roda quando o banco está vazio: a cada início com o H2 e só na primeira subida com o PostgreSQL. Todos os usuários com login usam a senha `123456`.

| Id | Usuário | Perfil | Nome de usuário | Empresa |
| -- | ------- | ------ | --------------- | ------- |
| 1 | Dom Pedro | `VENDEDOR` | `dompedrovendedor` | 1 (Toyota) |
| 2 | Componentes varejo de partes automotivas | `FORNECEDOR` | `dompedrofornecedor` (não faz login) | 1 |
| 3 | Dom pedro cliente | `CLIENTE` | `dompedrocliente` | 1 |
| 4 | Administrador do sistema | `ADMINISTRADOR` | `admin` | 1 |
| 5 | Gerente da loja | `GERENTE` | `gerente` | 1 |
| 6 | Diretoria do grupo | `DIRETOR` | `diretor` | nenhuma |
| 7 | Lucas Andrade | `VENDEDOR` | `vwvendedor` | 2 (Volkswagen) |
| 8 | Mariana Costa | `CLIENTE` | sem login | 2 |
| 9 | Rafael Souza | `CLIENTE` | sem login | 2 |

A empresa 2, "Auto Center Volkswagen ltda", foi pensada para exercitar as APIs. A empresa 1 tem um usuário de cada perfil, o veículo 1, a mercadoria 1, os serviços 1 a 3 e as vendas 1 e 2.

| Dado | Conteúdo |
| ---- | -------- |
| Veículos | 2 polo (Mariana), 3 t-cross (Rafael) e 4 amarok (Rafael, que nunca passou pela loja) |
| Mercadorias | 2 pastilha de freio (39 em estoque), 3 óleo 5W30 (88 em estoque) e 4 filtro de óleo (sem estoque, fica fora do catálogo) |
| Serviços | 4 revisão de 10.000 km e 5 troca de óleo |
| Vendas | 3 `VW-2026-0001` em 15/10/2026 (R$ 518, com o óleo a R$ 42, preço da época), 4 `VW-2026-0002` em 10/11/2026 (R$ 420) e 5 `VW-2026-0003` em 28/11/2026 (R$ 240) |

## Usando as APIs

A pasta `exemplos/` traz os corpos das requisições em JSON e uma coleção com todas as requisições para o Postman, o Insomnia ou o Thunder Client.

### Com curl

```bash
TOKEN=$(curl -s -X POST localhost:8080/login -H 'Content-Type: application/json' \
  -d @exemplos/login-diretor.json | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
AUTH="Authorization: Bearer $TOKEN"

curl -H "$AUTH" localhost:8081/empresas/2/clientes
curl -H "$AUTH" localhost:8082/empresas/2/funcionarios
curl -H "$AUTH" localhost:8083/empresas/2/catalogo
curl -H "$AUTH" "localhost:8084/empresas/2/vendas?inicio=2026-11-01&fim=2026-11-30"
curl -H "$AUTH" localhost:8085/empresas/2/veiculos
```

Os cadastros vão no automanager com o token do administrador (`login-admin.json`), por exemplo `curl -X POST localhost:8080/empresas/2/vendas -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' -d @exemplos/venda.json`. Os arquivos:

- `cliente.json` e `mercadoria.json`, para `POST /empresas/2/usuarios` e `/mercadorias`;
- `venda.json`, a primeira passagem da amarok, que então aparece entre os veículos atendidos;
- `venda-sem-estoque.json`, que responde `409` porque o filtro de óleo está sem estoque.

Os comandos usam a sintaxe do bash. No Windows, use o Git Bash ou o WSL, ou uma das ferramentas abaixo.

### Com Postman, Insomnia ou Thunder Client

O arquivo `exemplos/automanager.postman_collection.json` traz 30 requisições em cinco pastas, para rodar em ordem: login (que guarda os tokens do diretor, do administrador e do gerente em variáveis da coleção), as cinco APIs, cadastros no automanager, os cadastros aparecendo nas APIs e respostas de erro. Cada requisição confere o status esperado, e o **Run collection** do Postman executa todas em sequência. Numa segunda execução os cadastros respondem `409` (documento e identificação da venda repetidos); para recomeçar do seed, `docker compose down -v`.

| Ferramenta | Como importar |
| ---------- | ------------- |
| Postman | botão **Import** e escolher o arquivo |
| Insomnia | **Import** na tela do projeto, opção de arquivo, e escolher o arquivo |
| Thunder Client (VS Code) | aba **Collections**, menu da aba, **Import** e escolher o arquivo |

Fora do Postman, os scripts que guardam os tokens podem não rodar. Nesse caso, copie o `token` da resposta do login para as variáveis `tokenDiretor`, `tokenAdmin` e `tokenGerente`.

### Respostas e links

`GET localhost:8085/empresas/2/veiculos/2`:

```json
{
  "id": 2, "tipo": "HATCH", "modelo": "polo", "placa": "VWB-2024", "proprietarioId": 8,
  "atendimentos": 2, "ultimoAtendimento": "2026-11-28T19:45:00.000+00:00", "valorTotal": 758.0,
  "_links": {
    "self": { "href": "http://localhost:8085/empresas/2/veiculos/2" },
    "collection": { "href": "http://localhost:8085/empresas/2/veiculos{?inicio,fim}", "templated": true },
    "proprietario": { "href": "http://localhost:8081/empresas/2/clientes/8" },
    "vendas": { "href": "http://localhost:8084/empresas/2/vendas{?inicio,fim}", "templated": true }
  }
}
```

Os links apontam só para os microsserviços, nunca para o automanager: quem consome as APIs navega entre elas sem conhecer o endereço interno dos dados. Nas listas, os itens vêm em `_embedded`, e links com parâmetros opcionais são templates RFC 6570, como `{?inicio,fim}`. No relatório de vendas, cada venda traz links para o cliente, o funcionário e o veículo nos outros microsserviços.

## Segurança entre os serviços

### RS256 com chave pública publicada

Com um segredo compartilhado (HS512, usado até a ATVIV), todo serviço que confere o token precisaria do segredo, e qualquer um deles poderia emitir tokens válidos. Por isso a assinatura passou para **RS256**:

1. o automanager assina o token com a chave **privada**, que só ele tem;
2. a chave **pública** fica em `GET /.well-known/jwks.json` (formato JWKS, aberto, sem token), identificada por um `kid`;
3. cada microsserviço baixa a chave pública, guarda em cache e confere localmente a assinatura, a validade e o emissor (`iss`) de cada token.

Um microsserviço comprometido consegue ler tokens, mas não forjar um. O token carrega o nome de usuário (`sub`), o emissor e os perfis de acesso (claim `perfis`), com os quais os microsserviços decidem o acesso sem consultar ninguém. Depois, repassam o mesmo token ao automanager, que confere de novo pelo banco: quem perdeu o perfil ou teve a credencial inativada é barrado na hora, mesmo com um token ainda válido.

### O perfil DIRETOR

Quem consome as APIs são os diretores dos grupos (CIOs e CEOs) e os sistemas das empresas parceiras, um público que os perfis das lojas não cobrem. Para eles foi criado o perfil `DIRETOR`:

- nos microsserviços, só `ADMINISTRADOR` e `DIRETOR` têm acesso; gerente, vendedor e cliente recebem `403`;
- no automanager, o diretor **lê** empresas, usuários, veículos, catálogo e vendas de todas as lojas, e não altera nada;
- só o administrador cadastra ou altera um diretor, e os outros perfis não leem o cadastro dele;
- o diretor não pertence a nenhuma loja, já que acompanha o grupo todo.

### Erros dos microsserviços

| Situação | Status |
| -------- | ------ |
| Sem token, token inválido, expirado, de outro emissor ou assinado com outra chave | `401`, com `WWW-Authenticate: Bearer` |
| Perfil sem acesso às APIs (gerente, vendedor, cliente) | `403` |
| Empresa ou registro inexistente, parâmetro inválido | `404` ou `400`, com a mensagem do automanager |
| O automanager (ou o microsserviço de vendas) respondeu com erro inesperado | `502` |
| O automanager (ou o microsserviço de vendas) está fora do ar, ou não foi possível obter a chave pública | `503` |

O corpo segue o padrão do Spring Boot, com uma mensagem que diz de onde veio o erro, como `microsserviço de vendas indisponível: http://localhost:8084`.

Se a chave do automanager muda (reinício sem chave fixa), um microsserviço com a chave antiga em cache ainda pode aceitar um token antigo, mas o automanager o recusa e a resposta final é `401`. Um token novo tem outro `kid`, o que faz o microsserviço buscar a chave nova.

## Mudanças no automanager

O automanager é a fonte de dados das APIs, e algumas delas precisavam de informações que ele ainda não tinha:

| Mudança | Por quê |
| ------- | ------- |
| JWT com RS256, chave pública em `/.well-known/jwks.json`, perfis no token | [Segurança entre os serviços](#segurança-entre-os-serviços) |
| Perfil `DIRETOR` | [O perfil DIRETOR](#o-perfil-diretor) |
| Entidade `ItemVenda`, com quantidade e preço congelados | o relatório de peças e serviços vendidos precisa de quantidades e dos valores de quando a venda aconteceu |
| Baixa e devolução de estoque nas vendas | o catálogo disponível para venda depende de um estoque que reflita as vendas |
| Campo `cadastro` no serviço | o catálogo mostra a data de cadastro de cada item, e só a mercadoria tinha esse campo |
| Filtro `?inicio=&fim=` em `GET /empresas/{id}/vendas` | o período é aplicado na origem, em vez de trazer todas as vendas para filtrar no microsserviço |
| PostgreSQL no compose, seed só com o banco vazio e chave do JWT em arquivo | dados e tokens sobrevivem aos reinícios, o que o H2 em memória não permitia |
| Seed da Volkswagen | a rede atende lojas Toyota e Volkswagen, e as APIs precisam de dados variados para mostrar filtros e agregações |

### Itens de venda e estoque

Até a ATVIV, a venda tinha listas de mercadorias e serviços, sem quantidade nem preço próprios. Agora tem `itens`, e cada item aponta uma mercadoria **ou** um serviço do catálogo da empresa, com quantidade (1 se omitida):

```json
{ "identificacao": "VW-001", "clienteId": 8, "funcionarioId": 7, "veiculoId": 2,
  "itens": [ { "servicoId": 5 }, { "mercadoriaId": 3, "quantidade": 4 } ] }
```

O item copia o **nome e o preço atuais** do catálogo, e mudar o preço depois não altera vendas passadas: na venda 3 do seed o óleo saiu a R$ 42, embora hoje custe R$ 45. O `valorTotal` da venda soma os itens.

O estoque acompanha as vendas. Criar a venda retira as mercadorias; alterar os itens devolve os antigos e retira os novos (a venda pode reaproveitar as unidades que já tinha); excluir devolve tudo. Pedir mais do que existe responde `409`, como `Estoque insuficiente da mercadoria 5: 9 disponíveis, 10 pedidas`. Cada operação roda numa transação, então uma falha no meio não muda nem a venda nem o estoque. Item repetido, item com mercadoria e serviço ao mesmo tempo, quantidade menor que 1 e venda sem itens respondem `400`.

## Testes e integração contínua

```bash
cd automanager && ./mvnw verify       # 155 testes, com o H2
cd microsservicos && ./mvnw verify    # 28 testes, com o automanager simulado por MockRestServiceServer
```

- **automanager:** casos de perfil × rota, incluindo o diretor; tokens inválidos, expirados, de outro emissor, de outra chave e a troca de RS256 por HS256 assinando com a chave pública; JWKS sem a parte privada; preço congelado, estoque e filtro de período; chave em arquivo criada na primeira vez, só com permissão para o dono, e reaproveitada depois.
- **microsserviços:** tokens RS256 reais conferidos contra um JWKS simulado, perfis sem acesso, chave pública indisponível (`503`), repasse do token, tradução dos erros do automanager (`404`, `502`, `503`) e, em cada serviço, filtros, agregações, links e erros.

### Roteiros de verificação

Dois scripts em bash percorrem os serviços no ar com `curl` e conferem status e conteúdo. Os ids partem do seed, então rode com o banco recém-criado:

```bash
docker compose down -v && docker compose up -d --build --wait
./testes/roteiro.sh           # automanager: 187 verificações (CRUD, perfis, diretor, período)
./testes/microsservicos.sh    # os 5 microsserviços: 83 verificações (segurança, conteúdo, links)
```

A última linha resume, por exemplo `83 de 83 verificações passaram`, e o script termina com erro se alguma falhar. Para o automanager em outra porta: `B=http://localhost:18080 ./testes/roteiro.sh`.

### CI no GitHub Actions

O workflow `.github/workflows/ci.yml` roda a cada push na `main`, a cada pull request e sob demanda:

1. **Build e testes**, em paralelo para `automanager` e `microsservicos`, com `./mvnw verify` e os relatórios guardados por 7 dias;
2. **Imagens Docker e roteiros** (se o primeiro passar): `docker compose up --build`, com o PostgreSQL, e os dois roteiros contra os containers. Isso confere de ponta a ponta as imagens, o banco, a rede do compose e a chamada de veículos para vendas. As imagens não são publicadas.

## Base das atividades anteriores

O automanager mantém o CRUD com HATEOAS da ATVIII e a segurança com JWT da ATVIV. O resumo abaixo já inclui o diretor e os itens de venda.

### Perfis e autorizações no automanager

| Recurso | Administrador | Gerente | Vendedor | Cliente | Diretor |
| ------- | ------------- | ------- | -------- | ------- | ------- |
| Usuários administradores, fornecedores e diretores | CRUD | não | não | não | lê |
| Usuários gerentes e vendedores | CRUD | CRUD | lê só o próprio cadastro | não | lê |
| Usuários clientes | CRUD | CRUD | CRUD | lê só o próprio cadastro | lê |
| Dados do usuário: telefones, documentos, emails, endereço, credenciais e veículos | CRUD | seguem a regra do usuário dono | seguem a regra do usuário dono | lê os próprios | lê |
| Empresa, com seus telefones e endereço | CRUD | lê | lê | não | lê |
| Mercadorias e serviços (e o vínculo de fornecedor) | CRUD | CRUD | lê | não | lê |
| Vendas | CRUD | CRUD | cria as que ele faz e lê essas | lê as que comprou | lê |
| Listas gerais de telefones, documentos, emails, endereços e credenciais | lê | não | não | não | não |

- **Ninguém promove além do que gerencia:** o gerente não cria um administrador nem um diretor, e o vendedor não transforma um cliente em vendedor. Um usuário com vários perfis é protegido pelo mais alto, e quem tem vários perfis soma as permissões.
- **Na venda**, o vendedor só registra vendas em que ele é o funcionário. O funcionário precisa ser `VENDEDOR`, `GERENTE` ou `ADMINISTRADOR`, e o cliente, `CLIENTE`.
- **Listagens** trazem só o que o perfil pode ler. O **fornecedor** é um papel de negócio: não faz login e só o administrador o gerencia.

O login (`POST /login` com `nomeUsuario` e `senha`) devolve o token no cabeçalho `Authorization` e no corpo, com a expiração, os perfis e o link do usuário. Respondem `401` o token ausente, inválido ou expirado, o login recusado e o token de quem foi inativado ou perdeu os perfis depois do login. Respondem `403` o perfil sem permissão e o id inexistente consultado por quem não enxergaria o registro (assim não se descobre se o id existe).

### Como os recursos se relacionam

**Criar** é uma ação sobre o dono do recurso, então a rota fica aninhada nele; **consultar, alterar e excluir** usam a URI do próprio recurso.

| Recurso | Dono (onde é criado) | URI própria |
| ------- | -------------------- | ----------- |
| Usuário, mercadoria, serviço, venda | empresa: `POST /empresas/{id}/usuarios`, `/mercadorias`, `/servicos`, `/vendas` | `/usuarios/{id}`, `/mercadorias/{id}`... |
| Veículo, documento, email, credencial | usuário: `POST /usuarios/{id}/veiculos`, `/documentos`, `/emails`, `/credenciais` | `/veiculos/{id}`, `/documentos/{id}`... |
| Telefone | usuário ou empresa: `POST /usuarios/{id}/telefones` ou `/empresas/{id}/telefones` | `/telefones/{id}` |
| Endereço | usuário ou empresa: `POST /usuarios/{id}/endereco` ou `/empresas/{id}/endereco` (no máximo um) | `/enderecos/{id}` |

Telefones, documentos, emails, credenciais e endereço vêm embutidos no usuário ou na empresa; as coleções maiores têm URI própria. Na venda, cliente, funcionário e veículo precisam ser da empresa (o veículo, do cliente), e os itens, do catálogo dela. Excluir o que aparece em vendas (participante, veículo, mercadoria, serviço ou empresa) responde `409`, para preservar o histórico; as demais exclusões limpam os vínculos antes de apagar.

Os links usam as relações da IANA (`self`, `collection`, `edit`, `up`) e nomes próprios para o resto (`usuarios`, `vendas`, `cliente`, `mercadoria`, `cadastrar-telefone`...). Os erros usam o corpo padrão do Spring Boot com a mensagem preenchida, como `O veículo 1 não pertence ao cliente da venda`.

### Valores aceitos e formatos

| Campo | Valores |
| ----- | ------- |
| `perfis` (usuário) | `ADMINISTRADOR`, `GERENTE`, `VENDEDOR`, `CLIENTE`, `FORNECEDOR`, `DIRETOR` (um ou mais) |
| `tipo` (documento) | `CPF`, `CNPJ`, `RG`, `CNH`, `PASSAPORTE` |
| `tipo` (veículo) | `HATCH`, `SEDA`, `SUV`, `PICKUP`, `SW` |
| `tipo` (credencial) | `usuario-senha` (com `nomeUsuario` e `senha`) ou `codigo-barra` (com `codigo`, numérico) |

Um valor fora da lista responde `400`. As datas enviadas usam `aaaa-mm-dd` (ou ISO com hora) e voltam em ISO com fuso UTC. As datas de registro (`cadastro` e `criacao`) são preenchidas pelo sistema.

### Referência das rotas do automanager

O `PUT` é parcial: campos ausentes mantêm o valor atual, e na venda enviar `itens` substitui a lista inteira. Todas as rotas exigem o token, exceto `POST /login` e `GET /.well-known/jwks.json`.

| Método | Rota | Sucesso | Erros de negócio |
| ------ | ---- | ------- | ---------------- |
| `POST` | `/login` | 200 | 401 |
| `GET` | `/.well-known/jwks.json` | 200 | |
| `GET` | `/empresas`, `/usuarios`, `/veiculos`, `/mercadorias`, `/servicos`, `/vendas`, `/telefones`, `/enderecos`, `/documentos`, `/emails`, `/credenciais` | 200 | |
| `GET` | `/{recurso}/{id}` | 200 | 404 |
| `PUT` | `/{recurso}/{id}` | 200 | 400, 404, 409 (na venda: sem estoque) |
| `DELETE` | `/{recurso}/{id}` | 204 | 404, 409 (consta em vendas) |
| `POST` | `/empresas` | 201 | 400 |
| `POST` | `/empresas/{id}/usuarios`, `/mercadorias`, `/servicos`, `/telefones` | 201 | 400, 404 |
| `POST` | `/empresas/{id}/vendas` | 201 | 400 (regras da venda), 404, 409 (identificação repetida ou sem estoque) |
| `POST` | `/usuarios/{id}/veiculos`, `/documentos`, `/emails`, `/credenciais`, `/telefones` | 201 | 400, 404, 409 (documento ou nome de usuário repetido) |
| `POST` | `/usuarios/{id}/endereco`, `/empresas/{id}/endereco` | 201 | 400, 404, 409 (já tem endereço) |
| `PUT`, `DELETE` | `/empresas/{id}/usuarios/{usuarioId}` | 204 | 404, 409 no `PUT` (usuário de outra empresa) |
| `PUT`, `DELETE` | `/usuarios/{id}/mercadorias/{mercadoriaId}` | 204 | 404; no `PUT`, 400 (não é fornecedor) e 409 (outro fornecedor) |
| `GET` | `/empresas/{id}/vendas?inicio=&fim=` | 200 | 400 (período inválido), 404 |
| `GET` | `/empresas/{id}/usuarios`, `/mercadorias`, `/servicos`; `/usuarios/{id}/veiculos`, `/vendas`, `/mercadorias`; `/veiculos/{id}/vendas` | 200 | 404 |

## Contexto acadêmico

Projeto desenvolvido na disciplina Desenvolvimento Web III do curso de Desenvolvimento de Software Multiplataforma (DSM) da Fatec, com o prof. Gerson Penha. As siglas ATVIII, ATVIV e ATVV indicam as etapas da disciplina em que cada parte foi construída: o CRUD com HATEOAS, a segurança com JWT e os microsserviços.
