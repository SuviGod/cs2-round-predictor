# ── Build stage ───────────────────────────────────────────────────────────────
FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build

# Resolve dependencies before copying source for better layer caching
COPY pom.xml .
RUN mvn -B dependency:go-offline -q

COPY src/ src/
RUN mvn -B package -DskipTests -q

# ── Runtime stage ─────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

COPY --from=build /build/target/cs2-predictor-inference.jar app.jar
COPY config/ config/
COPY model/ model/
COPY entrypoint.sh .
RUN chmod +x entrypoint.sh

ENTRYPOINT ["./entrypoint.sh"]
CMD ["config/inference-config-docker.yaml"]