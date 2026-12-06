# syntax=docker/dockerfile:1
# Uma imagem por microsserviço, todas a partir deste Dockerfile. MODULO escolhe qual:
#   docker build --build-arg MODULO=clientes -t clientes microsservicos
# (o docker-compose.yml da raiz já passa o MODULO de cada serviço)

# Estágio 1: compila o módulo e o comum com o Maven Wrapper. O cache em /root/.m2 evita baixar as
# dependências de novo a cada imagem. Com sharing=locked, as imagens compiladas em paralelo pelo compose
# usam o cache uma de cada vez, sem corromper os arquivos umas das outras
FROM eclipse-temurin:17-jdk AS compilacao
ARG MODULO
WORKDIR /compilacao
COPY . .
# Os testes rodam no CI antes do build da imagem, então aqui só empacota
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    test -n "$MODULO" && chmod +x mvnw \
    && ./mvnw -B -ntp -pl "$MODULO" -am package -DskipTests \
    && cp "$MODULO"/target/"$MODULO"-*.jar app.jar

# Estágio 2: imagem final só com o JRE e o .jar, sem código-fonte nem Maven
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S servico && adduser -S servico -G servico
COPY --from=compilacao --chown=servico:servico /compilacao/app.jar app.jar
USER servico
# Configuração por variável de ambiente: AUTOMANAGER_URL (onde estão o banco e a chave pública do JWT),
# VENDAS_URL (só no serviço de veículos) e LINKS_* (endereços públicos usados nos links HAL)
ENTRYPOINT ["java", "-jar", "app.jar"]
