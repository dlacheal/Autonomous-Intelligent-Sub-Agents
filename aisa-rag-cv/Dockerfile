# ==========================================
# Phase 1: Build the Application
# ==========================================
FROM maven:3.9.6-eclipse-temurin-21 AS build
WORKDIR /app

# Copy the pom.xml and download dependencies to leverage Docker layer caching
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy the source code and build the application package
COPY src ./src
RUN mvn clean package -DskipTests

# ==========================================
# Phase 2: Run the Application
# ==========================================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Copy the built jar file from the build stage
COPY --from=build /app/target/aisa-rag-cv-0.0.1-SNAPSHOT.jar app.jar

# Expose the port configured in application.yaml (8083)
EXPOSE 8083

# Define environment variables with sensible defaults
ENV SPRING_KAFKA_BOOTSTRAP_SERVERS=127.0.0.1:9092
ENV SPRING_AI_OLLAMA_BASE_URL=http://127.0.0.1:11434
ENV SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:25432/postgres
ENV SPRING_DATASOURCE_USERNAME=postgres
ENV SPRING_DATASOURCE_PASSWORD=1234

# Run the Spring Boot application
ENTRYPOINT ["java", "-jar", "app.jar"]


#mvn clean install -DskipTests
# mvn spring-boot:run
# Construir la imagen:
# podman build -t aisa-rag-cv .
#
# Ejecutar el contenedor:
# podman run -d --name aisa-rag-cv --network host aisa-rag-cv
