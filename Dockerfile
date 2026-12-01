# ---------- Etapa 1: compilar ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Baixa as dependências primeiro (camada reaproveitada enquanto o pom.xml não muda).
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

COPY src src
RUN ./mvnw -q -DskipTests package

# ---------- Etapa 2: rodar ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Não roda como root.
RUN useradd --system --uid 1001 caderninho
COPY --from=build /app/target/caderninho-*.jar app.jar
USER caderninho

EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-Dspring.profiles.active=prod", "-jar", "/app/app.jar"]
