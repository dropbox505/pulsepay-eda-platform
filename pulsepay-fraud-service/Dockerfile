# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Fraud Service — Production Dockerfile
#
#  Role     : Evaluates fraud risk for every account-opening and transaction.
#             Consumes events from Kafka, runs rule-based scoring, publishes
#             fraud-checked results.  Rules are evaluated in-memory against a
#             cached risk-rule set loaded at startup.
#  Profile  : CPU-bound during rule evaluation.  Rule cache is long-lived in
#             the old generation — G1GC with a relaxed pause target suits this.
#  Port     : 8084
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/fraud-service:latest \
#              -f pulsepay-fraud-service/Dockerfile .
#  Run    : docker run --rm -p 8084:8084 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              -e FRAUD_SCORE_THRESHOLD=70 \
#              pulsepay/fraud-service:latest
#
#  K8s resource hint  — requests: cpu=200m memory=384Mi
#                       limits:   cpu=600m memory=768Mi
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
      -pl pulsepay-fraud-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src  pulsepay-shared-events/src
COPY pulsepay-fraud-service/src  pulsepay-fraud-service/src

RUN mvn package \
      -pl pulsepay-fraud-service -am \
      -DskipTests \
      -B --no-transfer-progress

# ─── Stage 2 : Runtime ──────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN apk add --no-cache wget \
 && rm -rf /var/cache/apk/*

RUN addgroup -S appgroup \
 && adduser  -S appuser -G appgroup -u 1001

WORKDIR /app

COPY --from=builder \
     /build/pulsepay-fraud-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8084

# Score at which an account/transaction is flagged as fraudulent (0–100).
ENV FRAUD_SCORE_THRESHOLD=70

# How long fraud-check results are cached in Redis to avoid re-scoring
# the same entity on duplicate Kafka messages.
ENV FRAUD_RESULT_CACHE_TTL_SECONDS=300

# ── JVM tuning — CPU-bound rule evaluation, long-lived rule cache ─────────────
# MaxGCPauseMillis=200:
#   The fraud rule set (loaded at startup) is long-lived and lives in the old
#   generation.  G1GC's default 200 ms pause target keeps scoring latency
#   predictable without the overhead of ZGC's larger footprint.
#
# GCTimeRatio=4:
#   Instructs G1 to spend at most 1/(1+4) = 20 % of time in GC, leaving
#   80 % for rule evaluation.  Appropriate for a CPU-bound scoring service.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=72.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:MinRAMPercentage=25.0 \
  -XX:+ExitOnOutOfMemoryError \
  -XX:MaxGCPauseMillis=200 \
  -XX:GCTimeRatio=4 \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8084

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
