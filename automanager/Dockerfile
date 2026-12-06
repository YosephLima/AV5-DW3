# Estágio 1: compila o .jar com o Maven Wrapper do projeto (mesma versão do Maven usada localmente)
FROM eclipse-temurin:17-jdk AS compilacao
WORKDIR /compilacao
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline
COPY src/ src/
# Os testes rodam no CI antes do build da imagem, então aqui só empacota
RUN ./mvnw -B -ntp package -DskipTests

# Estágio 2: imagem final só com o JRE e o .jar, sem código-fonte nem Maven
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S automanager && adduser -S automanager -G automanager \
    && mkdir /app/chaves && chown automanager:automanager /app/chaves
COPY --from=compilacao --chown=automanager:automanager /compilacao/target/automanager-*.jar app.jar
USER automanager
EXPOSE 8080
# O JWT é assinado com RS256 e a chave pública fica em /.well-known/jwks.json para os microsserviços.
# Para a chave sobreviver a reinícios, use JWT_ARQUIVO_CHAVE=/app/chaves/jwt.pem com um volume em
# /app/chaves (criada na primeira inicialização) ou passe o PEM em JWT_CHAVE_PRIVADA. Sem nenhuma das
# duas, cada início gera um par de chaves novo. Banco: H2 em memória, ou PostgreSQL com
# SPRING_PROFILES_ACTIVE=postgres e as variáveis DB_HOST, DB_PORT, DB_NAME, DB_USER e DB_PASSWORD
ENTRYPOINT ["java", "-jar", "app.jar"]
