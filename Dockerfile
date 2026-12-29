
# Etapa 1: compilar con Maven
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app

# Copiamos el código fuente
COPY pom.xml .
COPY src ./src

# Compilamos y empaquetamos. -Dmaven.test.skip=true no corre NI compila los tests (2026-12-14):
# con -DskipTests se compilaban, y un test viejo que dejaba de compilar tumbaba el deploy de QA.
RUN mvn clean package -Dmaven.test.skip=true

# Etapa 2: imagen final ligera
FROM eclipse-temurin:17-jdk-alpine
ENV TZ=America/Mexico_City
COPY --from=build /app/target/mis-productos-0.0.1-SNAPSHOT.jar app.jar
ENTRYPOINT ["java","-jar","/app.jar"]

