# ════════════════════════════════════════════════════════════════════════════
#  PulsePay API Gateway (Spring Cloud Gateway / WebFlux) — Production Dockerfile
#
#  Role     : Single entry-point for all external traffic.  Handles routing,
#             rate-limiting, CORS, JWT validation, and circuit-breaking.
#             Built on Spring WebFlux (Reactor Netty) — fully non-blocking I/O.
#  Profile  : Highest-throughput service in the platform; every API call passes
#             through here.  Needs the most memory and lowest GC pause times.
#  Port     : 8080
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/api-gateway:latest \
#              -f pulsepay-api-gateway/Dockerfile .
#  Run    : docker run --rm -p 8080:8080 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              pulsepay/api-gateway:latest
#
#  K8s resource hint  — requests: cpu=250m memory=512Mi
#                       limits:   cpu=1000m memory=1Gi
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
      -pl pulsepay-api-gateway -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src  pulsepay-shared-events/src
COPY pulsepay-api-gateway/src    pulsepay-api-gateway/src

RUN mvn package \
      -pl pulsepay-api-gateway -am \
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
     /build/pulsepay-api-gateway/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8080

# CORS — override in K8s with the actual frontend origin.
ENV CORS_ALLOWED_ORIGINS=http://localhost:3000

# Downstream service timeouts propagated to Spring Cloud Gateway route filters.
ENV GATEWAY_CONNECT_TIMEOUT_MS=5000
ENV GATEWAY_RESPONSE_TIMEOUT_MS=10000

# ── JVM tuning — high-throughput, low-latency reactive gateway ────────────────
# ZGC:
#   The gateway is latency-sensitive; ZGC delivers sub-millisecond GC pauses
#   regardless of heap size — critical for P99 response-time SLAs.
#   ZCollectionInterval=10 triggers proactive GC every 10 s to prevent large
#   allocation spikes from blocking request threads.
#
# MaxRAMPercentage=80: gateway keeps route tables and circuit-breaker state
#   in memory; allocate the most headroom of all services.
#
# reactor.netty.http.server.accessLogEnabled: Netty access log feeds into the
#   centralised logging pipeline (stdout → Fluentd → Log Analytics on AKS).
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:+UseZGC \
  -XX:ZCollectionInterval=10 \
  -XX:MaxRAMPercentage=80.0 \
  -XX:InitialRAMPercentage=60.0 \
  -XX:MinRAMPercentage=30.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom \
  -Dreactor.netty.http.server.accessLogEnabled=true"

EXPOSE 8080

# ── Docker HEALTHCHECK ───────────────────────────────────────────────────────
# start-period=75s: the gateway must wait for Eureka to be ready, then fetch
# the service registry and initialise all circuit-breakers before it can
# route traffic.  Give it slightly more time than a standard service.
HEALTHCHECK --interval=30s --timeout=10s --start-period=75s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
