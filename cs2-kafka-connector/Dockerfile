# --- Build stage ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -Dmaven.test.skip=true -q

# --- Runtime stage ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /build/target/cs2-gsi-bridge-0.0.1-SNAPSHOT.jar app.jar
COPY config ./config
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
