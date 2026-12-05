# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
# Las pruebas (con Kafka embebido, ~2 min) corren en el CI (backend-build.yml).
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN apk add --no-cache curl
# El binario se compila en linux/amd64 desde publicar-ecs.sh (docker build
# --platform linux/amd64): Fargate no acepta imágenes arm64 sin decirlo.
COPY --from=build /app/target/kafka-admin-ms.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
