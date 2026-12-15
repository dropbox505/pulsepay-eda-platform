# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Transaction Service — Production Dockerfile
#
#  Role     : Core money-movement — initiates transfers, enforces idempotency
#             via Redis (prevents duplicate transactions on retries), triggers
#             fraud checks via Kafka, persists to PostgreSQL.
#  Profile  : Latency-sensitive — a slow transaction service directly impacts
#             user experience.  Uses ZGC to eliminate GC pause spikes under
#             concurrent transaction bursts.  Also the most security-critical
#             data path (financial amounts).
#  Port     : 8087
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/transaction-service:latest \
#              -f pulsepay-transaction-service/Dockerfile .
#  Run    : docker run --rm -p 8087:8087 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              pulsepay/transaction-service:latest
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
      -pl pulsepay-transaction-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src       pulsepay-shared-events/src
COPY pulsepay-transaction-service/src pulsepay-transaction-service/src

RUN mvn package \
      -pl pulsepay-transaction-service -am \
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
     /build/pulsepay-transaction-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8087

# Redis idempotency TTL — must exceed the Kafka consumer retry window.
ENV IDEMPOTENCY_TTL_HOURS=24

# Hard ceiling on a single transaction amount (regulatory compliance).
# Override from K8s ConfigMap; never hard-code financial limits in source.
ENV MAX_TRANSACTION_AMOUNT=1000000

# How long the service waits for a fraud check result before timing out.
ENV FRAUD_CHECK_TIMEOUT_MS=5000

# ── JVM tuning — latency-sensitive financial data path ───────────────────────
# UseZGC:
#   ZGC is a concurrent, pauseless garbage collector — pause times stay
#   under 1 ms regardless of heap size.  For a transaction service where
#   P99 latency SLAs matter (banking regulations), eliminating stop-the-world
#   pauses is worth the slightly higher memory overhead vs G1GC.
#
# ZCollectionInterval=5:
#   Trigger a proactive ZGC cycle every 5 s to prevent heap fragmentation
#   from accumulating between transaction bursts, keeping allocation paths hot.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:+UseZGC \
  -XX:ZCollectionInterval=5 \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:MinRAMPercentage=25.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8087

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
