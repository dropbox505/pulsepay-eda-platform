# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Account Service — Production Dockerfile
#
#  Role     : Core banking domain — account lifecycle, saga orchestration,
#             hexagonal architecture (ports & adapters), Redis cache, Kafka
#             producer/consumer, PostgreSQL persistence.
#  Profile  : Most complex service on the platform.  Runs long-lived saga
#             state machines that coordinate KYC, fraud, and account creation.
#             Heap dumps are valuable for debugging saga failures.
#  Port     : 8081
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/account-service:latest \
#              -f pulsepay-account-service/Dockerfile .
#  Run    : docker run --rm -p 8081:8081 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              pulsepay/account-service:latest
#
#  K8s resource hint  — requests: cpu=200m memory=512Mi
#                       limits:   cpu=800m memory=1Gi
# ════════════════════════════════════════════════════════════════════════════

# ─── Stage 1 : Build ────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# ── Dependency-cache layer ───────────────────────────────────────────────────
COPY pom.xml ./
COPY pulsepay-shared-events/pom.xml          pulsepay-shared-events/
COPY pulsepay-service-discovery/pom.xml      pulsepay-service-discovery/
COPY pulsepay-api-gateway/pom.xml            pulsepay-api-gateway/
COPY pulsepay-account-service/pom.xml        pulsepay-account-service/
COPY pulsepay-kyc-service/pom.xml            pulsepay-kyc-service/
COPY pulsepay-notification-service/pom.xml   pulsepay-notification-service/
COPY pulsepay-fraud-service/pom.xml          pulsepay-fraud-service/
COPY pulsepay-audit-service/pom.xml          pulsepay-audit-service/
COPY pulsepay-analytics-service/pom.xml      pulsepay-analytics-service/
COPY pulsepay-transaction-service/pom.xml    pulsepay-transaction-service/
COPY pulsepay-user-service/pom.xml           pulsepay-user-service/

RUN mvn dependency:go-offline \
      -pl pulsepay-account-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src    pulsepay-shared-events/src
COPY pulsepay-account-service/src  pulsepay-account-service/src

RUN mvn package \
      -pl pulsepay-account-service -am \
      -DskipTests \
      -B --no-transfer-progress

# ─── Stage 2 : Runtime ──────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN apk add --no-cache wget \
 && rm -rf /var/cache/apk/*

RUN addgroup -S appgroup \
 && adduser  -S appuser -G appgroup -u 1001

WORKDIR /app

# /tmp is used by the JVM heap-dump flag below; declare it as a volume so K8s
# can mount an emptyDir there, keeping heap dumps out of the container layer.
VOLUME ["/tmp"]

COPY --from=builder \
     /build/pulsepay-account-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8081

# Saga timeout — how long the orchestrator waits for each step before
# triggering compensating transactions.  Inject from K8s ConfigMap.
ENV SAGA_TIMEOUT_SECONDS=120

# DB connection pool size — tune per replica count in K8s HPA.
ENV DB_POOL_MAX_SIZE=10

# ── JVM tuning — saga orchestration, complex object graphs ───────────────────
# HeapDumpOnOutOfMemoryError + HeapDumpPath=/tmp:
#   Saga failures often manifest as OOM (large compensation-data payloads in
#   memory).  The heap dump is essential for post-mortem analysis.
#   Mount /tmp as an emptyDir in the K8s manifest to persist the dump.
#
# G1GC (default) is appropriate here — sagas create mixed short-lived and
# long-lived objects, and G1's region-based collection handles that well.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:MinRAMPercentage=25.0 \
  -XX:+ExitOnOutOfMemoryError \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=/tmp/heapdump.hprof \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8081

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
