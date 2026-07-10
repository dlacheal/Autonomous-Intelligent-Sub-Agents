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
COPY --from=build /app/target/orchestrator-0.0.1-SNAPSHOT.jar app.jar

# Expose the port configured in application.yaml (8082)
EXPOSE 8082

# Define environment variables with sensible defaults
ENV SPRING_KAFKA_BOOTSTRAP_SERVERS=127.0.0.1:9092
ENV SPRING_AI_OLLAMA_BASE_URL=http://127.0.0.1:11434

# Run the Spring Boot application
ENTRYPOINT ["java", "-jar", "app.jar"]


# Construir la imagen con usuario root:
# podman build -t aisa-orchestrator .

# Ejecutar el contenedor con --network host y usuario root
# podman run -d --name aisa-orchestrator --network host aisa-orchestrator

