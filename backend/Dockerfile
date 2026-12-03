# Imagen de la API para desplegarla (Render, Railway, Fly.io, etc.).
# Construir:  docker build -t safeops-api .
# Ejecutar:   docker run -p 8080:8080 --env-file .env safeops-api

# ---- Etapa 1: compilar ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
# El wrapper puede venir con saltos de línea de Windows: se corrigen.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package

# ---- Etapa 2: ejecutar ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Imágenes de ejemplo de la demo (se cargan al primer arranque)
COPY demo demo
ENV SPRING_PROFILES_ACTIVE=mysql \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
