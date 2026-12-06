
# Stage 1: Build Spring Boot application
FROM maven:3.9.12-eclipse-temurin-17 AS build

WORKDIR /workspace

# Copy Maven configuration
COPY pom.xml .

# Download dependencies
RUN mvn -B -ntp dependency:go-offline

# Copy source code
COPY src ./src

# Build application
RUN mvn -B -ntp clean package -DskipTests


# Stage 2: Run application
FROM eclipse-temurin:17-jre

WORKDIR /app

# Copy generated JAR
COPY --from=build /workspace/target/todo-backend-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
