# ════════════════════════════════════════════════════════════════════════════
#  PulsePay KYC Service — Production Dockerfile
#
#  Role     : Know-Your-Customer document verification.  Consumes account-
#             opened events from Kafka, calls a third-party KYC provider
#             (HTTP), publishes kyc-completed events back to Kafka.
#  Profile  : I/O-bound — most time is spent waiting on the external KYC API.
#             DNS TTL tuning prevents stale IP caching for SaaS provider endpoints.
#  Port     : 8082
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/kyc-service:latest \
#              -f pulsepay-kyc-service/Dockerfile .
#  Run    : docker run --rm -p 8082:8082 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              -e KYC_PROVIDER_URL=https://kyc-provider.example.com \
#              -e KYC_API_KEY=<secret> \
#              pulsepay/kyc-service:latest
#
#  K8s resource hint  — requests: cpu=100m memory=256Mi
#                       limits:   cpu=400m memory=512Mi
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
      -pl pulsepay-kyc-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src  pulsepay-shared-events/src
COPY pulsepay-kyc-service/src    pulsepay-kyc-service/src

RUN mvn package \
      -pl pulsepay-kyc-service -am \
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
     /build/pulsepay-kyc-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8082

# KYC provider credentials — inject from K8s Secret at deploy time.
# Never hard-code secrets in the image.
ENV KYC_PROVIDER_URL=https://kyc-provider.example.com
ENV KYC_API_KEY=changeme
ENV KYC_VERIFICATION_TIMEOUT_MS=30000

# ── JVM tuning — I/O-bound, calls external KYC SaaS API ─────────────────────
# sun.net.inetaddr.ttl=30:
#   SaaS KYC providers (Onfido, Jumio, etc.) use CDNs and change IP addresses.
#   Java's default DNS cache TTL is JVM-lifetime, which causes stale-IP failures
#   after a provider DNS update.  30 s matches a typical CDN TTL.
#
# G1GC default is appropriate — no special allocation pattern here.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=70.0 \
  -XX:InitialRAMPercentage=40.0 \
  -XX:MinRAMPercentage=20.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom \
  -Dsun.net.inetaddr.ttl=30"

EXPOSE 8082

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
