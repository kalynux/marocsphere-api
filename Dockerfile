# syntax=docker/dockerfile:1
#
# marocsphere-api — two stages: builder · runtime.
#
# ═══ WHY THERE IS NO `toolbox` TARGET (unlike jovi-mall) ═════════════════════════
#
# jovi-mall needs a separate toolbox image because its migrations are TypeScript
# scripts that are never compiled into the runtime image. Here the migrations are
# Java classes compiled INTO app.jar, so the runtime image runs them itself:
#
#     docker compose run --rm api migrate status
#     docker compose run --rm api migrate up [--dry-run]
#
# Same image, same code as the running API — nothing extra to build or ship.
#
# ═══ JAVA 21 IS PINNED IN THREE PLACES, AND THEY MUST AGREE ══════════════════════
#
#   1. this file's two `FROM` lines
#   2. pom.xml → <java.version>
#   3. .github/workflows/ci.yml → JAVA_VERSION

# ═════════════════════════════════════════════════════════════════════════════════
#  builder — full JDK + Maven, compiles src/ → target/app.jar
# ═════════════════════════════════════════════════════════════════════════════════
FROM eclipse-temurin:21-jdk AS builder

WORKDIR /src

# Dependencies first, so a source edit does not re-download them.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
# Tests are NOT run here: they need Docker (Testcontainers) and CI runs them on every push.
RUN ./mvnw -B -q package -DskipTests

# ═════════════════════════════════════════════════════════════════════════════════
#  runtime — the deployed service. LAST stage, so it is the default build target.
# ═════════════════════════════════════════════════════════════════════════════════
FROM eclipse-temurin:21-jre AS runtime

# curl is only for the HEALTHCHECK below.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app \
    && useradd --system --gid app --home-dir /app app

WORKDIR /app
COPY --from=builder /src/target/app.jar app.jar
# STORAGE_PROVIDER=local writes here (development only; production uses R2). Owned by `app`,
# so a Docker volume mounted on it starts writable.
RUN mkdir -p /app/storage && chown app:app /app/storage

# Never run the API as root.
USER app

EXPOSE 8080

# LIVENESS, not readiness: "is the process alive?". A failure here makes Docker restart the
# container, so it must not depend on MongoDB — restarting the API does not fix a database
# outage. /api/health/ready (which pings Mongo) is for deploy checks and monitoring.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fsS "http://127.0.0.1:${PORT:-8080}/api/health/live" > /dev/null || exit 1

# EXEC form, so java is PID 1 and receives SIGTERM: Spring then finishes in-flight requests
# (server.shutdown=graceful) instead of being killed mid-request.
# MaxRAMPercentage: the JVM sizes its heap from the container's memory limit.
# Arguments given to `docker run` / `compose run` are appended: `... app.jar migrate up`.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
