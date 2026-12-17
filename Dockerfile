# ---------------------------------------------------------------------------
# Build stage — dependencies are resolved in their own layer so that source
# changes do not invalidate the dependency cache.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline

COPY src ./src
RUN ./mvnw -B -q -DskipTests package

# ---------------------------------------------------------------------------
# Runtime stage — JRE only, non-root, no build tools, read-only friendly.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre

RUN groupadd --system --gid 1001 app \
 && useradd --system --uid 1001 --gid app --create-home app

WORKDIR /app
COPY --from=build --chown=1001:1001 /workspace/target/ledger-service-*.jar app.jar

USER 1001
EXPOSE 8080

# Fail fast and predictably: honour the container's memory limit, use the
# container-aware GC, and do not swallow OOM errors.
ENTRYPOINT ["java", \
  "-XX:MaxRAMPercentage=75", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Djava.security.egd=file:/dev/urandom", \
  "-jar", "/app/app.jar"]
