# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Service Discovery (Eureka) — Production Dockerfile
#
#  Role     : Netflix Eureka registry — every microservice registers here and
#             uses it for client-side load balancing.  Low CPU, low memory.
#  Profile  : Registry-only, no Kafka/DB/event processing.
#  Port     : 8761
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/service-discovery:latest \
#              -f pulsepay-service-discovery/Dockerfile .
#  Run    : docker run --rm -p 8761:8761 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              pulsepay/service-discovery:latest
#
#  K8s resource hint  — requests: cpu=100m memory=256Mi
#                       limits:   cpu=250m memory=512Mi
# ════════════════════════════════════════════════════════════════════════════

# ─── Stage 1 : Build ────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# ── Dependency-cache layer ───────────────────────────────────────────────────
# All module POMs copied before source so the dependency download step is
# cached independently of source changes.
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
      -pl pulsepay-service-discovery -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
# Service-discovery is pure Eureka — it does NOT process domain events, so
# pulsepay-shared-events SOURCE is not needed (the POM is still required above
# for the Maven reactor, but no Java classes are compiled from it here).
COPY pulsepay-service-discovery/src pulsepay-service-discovery/src

RUN mvn package \
      -pl pulsepay-service-discovery -am \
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
     /build/pulsepay-service-discovery/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8761

# Eureka self-registration and peer-awareness settings.
# In K8s, EUREKA_INSTANCE_HOSTNAME should be set to the pod's DNS name or
# the headless-service hostname so peers can reach each other.
ENV EUREKA_INSTANCE_HOSTNAME=localhost
ENV EUREKA_CLIENT_REGISTER_WITH_EUREKA=false
ENV EUREKA_CLIENT_FETCH_REGISTRY=false

# ── JVM tuning — registry-only service (low load) ────────────────────────────
# MaxRAMPercentage=60: Eureka holds a small in-memory registry; 60 % of a
# 512 Mi container is plenty.  No ZGC needed — G1GC (default) is fine here.
# No heap dump needed: registry state is rebuilt on restart from service re-registrations.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=60.0 \
  -XX:InitialRAMPercentage=40.0 \
  -XX:MinRAMPercentage=20.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8761

# ── Docker HEALTHCHECK ───────────────────────────────────────────────────────
# start-period=90s: Eureka's self-preservation checks and peer-sync routines
# take longer than a standard microservice.  Other services should not start
# before this check passes.
HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
