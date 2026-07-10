# ==========================================
# Phase 1: Build the Application
# ==========================================
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Copy maven files
COPY mvnw .
COPY .mvn ./.mvn
COPY pom.xml .

# Grant execute permission for mvnw
RUN chmod +x mvnw

# Build dependencies first to leverage caching
RUN ./mvnw dependency:go-offline

# Copy source code and build application
COPY src ./src
RUN ./mvnw package -DskipTests

# ==========================================
# Phase 2: Run the Application
# ==========================================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Create a non-privileged system user/group 'aisa'
RUN addgroup -g 1000 aisa && adduser -u 1000 -G aisa -S -D aisa

# Copy the built Quarkus runner and dependencies directory structure
COPY --chown=aisa:aisa --from=build /app/target/quarkus-app/ /app/

# Expose port configured in application.properties
EXPOSE 8084

# Define environment variables with sensible defaults
ENV SPRING_KAFKA_BOOTSTRAP_SERVERS=127.0.0.1:9092
ENV SPRING_AI_OLLAMA_BASE_URL=http://127.0.0.1:11434
ENV SPRING_DATA_REDIS_HOST=127.0.0.1
ENV SPRING_DATA_REDIS_PORT=6379

# Switch to the non-root user
USER aisa

# Run the Quarkus application
ENTRYPOINT ["java", "-jar", "quarkus-run.jar"]

# Build image:
# podman build -t aisa-agent-translation .
#
# Run container:
# podman run -d --name aisa-agent-translation --network host aisa-agent-translation
