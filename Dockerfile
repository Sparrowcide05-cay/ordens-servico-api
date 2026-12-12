FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn --batch-mode -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/ordens-servico-api.jar app.jar
ENV PORTA=8080 ARQUIVO_DADOS=/dados/ordens.json
VOLUME /dados
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
