# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Audit Service — Production Dockerfile
#
#  Role     : Immutable audit log — consumes every domain event from Kafka,
#             computes SHA-256 checksums for tamper detection, and writes
#             structured audit records to PostgreSQL.  Uses Redis for
#             idempotency (deduplication of replayed Kafka messages).
#  Profile  : Write-heavy with large string payloads (JSON event bodies
#             serialised to audit fields).  String deduplication reduces
#             memory pressure from repeated audit template strings.
#             Higher initial heap avoids early GC overhead under write burst.
#  Port     : 8085
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/audit-service:latest \
#              -f pulsepay-audit-service/Dockerfile .
#  Run    : docker run --rm -p 8085:8085 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              pulsepay/audit-service:latest
#
#  K8s resource hint  — requests: cpu=150m memory=384Mi
#                       limits:   cpu=500m memory=768Mi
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
      -pl pulsepay-audit-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src   pulsepay-shared-events/src
COPY pulsepay-audit-service/src   pulsepay-audit-service/src

RUN mvn package \
      -pl pulsepay-audit-service -am \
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
     /build/pulsepay-audit-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8085

# Audit log retention — used by scheduled cleanup jobs.
ENV AUDIT_RETENTION_DAYS=2555

# Redis idempotency key expiry (must be > Kafka consumer retention window).
ENV AUDIT_IDEMPOTENCY_TTL_HOURS=48

# ── JVM tuning — write-heavy, large repeated string payloads ─────────────────
# UseStringDeduplication:
#   Audit records share many repeated strings — event-type names, aggregate
#   types, service names, status values.  G1's string deduplication pass
#   identifies identical String contents in the heap and collapses them to a
#   single backing char array, cutting memory usage under sustained write load.
#
# InitialRAMPercentage=60:
#   Write bursts at startup (Kafka partition rebalance replay) cause rapid
#   allocation pressure.  Starting the heap at 60 % avoids early GC cycles
#   that would delay event processing during the initialisation window.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=60.0 \
  -XX:MinRAMPercentage=30.0 \
  -XX:+ExitOnOutOfMemoryError \
  -XX:+UseStringDeduplication \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8085

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
