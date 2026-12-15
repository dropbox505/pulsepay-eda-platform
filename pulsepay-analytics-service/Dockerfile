# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Analytics Service — Production Dockerfile
#
#  Role     : Real-time analytics — consumes all domain events from Kafka and
#             builds in-memory aggregations (daily/monthly transaction volumes,
#             fraud rates, KYC pass rates) exposed via REST APIs.
#  Profile  : Read-heavy once aggregations are built.  In-memory aggregation
#             maps are large and long-lived, living in the old generation.
#             Higher heap allocation and a relaxed GC pause target suits this.
#  Port     : 8086
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/analytics-service:latest \
#              -f pulsepay-analytics-service/Dockerfile .
#  Run    : docker run --rm -p 8086:8086 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              pulsepay/analytics-service:latest
#
#  K8s resource hint  — requests: cpu=150m memory=512Mi
#                       limits:   cpu=500m memory=1Gi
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
      -pl pulsepay-analytics-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src      pulsepay-shared-events/src
COPY pulsepay-analytics-service/src  pulsepay-analytics-service/src

RUN mvn package \
      -pl pulsepay-analytics-service -am \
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
     /build/pulsepay-analytics-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8086

# Window size for sliding-window aggregations (e.g. "last 30 days").
ENV ANALYTICS_AGGREGATION_WINDOW_DAYS=30

# How long computed aggregations are cached before re-computation.
ENV ANALYTICS_CACHE_TTL_SECONDS=300

# ── JVM tuning — large long-lived in-memory aggregation structures ────────────
# MaxRAMPercentage=80:
#   Analytics holds large ConcurrentHashMap aggregations in memory.
#   Of all services, this one benefits most from a larger heap to avoid
#   premature old-generation GC that would stall aggregation queries.
#
# MaxGCPauseMillis=200:
#   G1GC's default pause target keeps API response times predictable even
#   as the aggregation maps grow.  ZGC would also work but adds memory overhead.
#
# UseStringDeduplication:
#   Aggregation keys (account IDs, event types, date strings) are repeated
#   across millions of events — deduplication reduces heap pressure.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=80.0 \
  -XX:InitialRAMPercentage=55.0 \
  -XX:MinRAMPercentage=30.0 \
  -XX:+ExitOnOutOfMemoryError \
  -XX:MaxGCPauseMillis=200 \
  -XX:+UseStringDeduplication \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8086

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
