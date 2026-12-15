# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Notification Service — Production Dockerfile
#
#  Role     : Consumes user-registered, password-reset, and transaction events
#             from Kafka and delivers Email / SMS notifications via external
#             SMTP and SMS gateway providers.
#  Profile  : I/O-bound with external SMTP/SMS calls.  DNS TTL tuning is
#             critical because mail-relay IPs rotate frequently.
#             Retry/back-off logic means threads can block longer than average.
#  Port     : 8083
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/notification-service:latest \
#              -f pulsepay-notification-service/Dockerfile .
#  Run    : docker run --rm -p 8083:8083 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              -e SMTP_HOST=smtp.sendgrid.net \
#              -e SMTP_USERNAME=apikey \
#              -e SMTP_PASSWORD=<secret> \
#              pulsepay/notification-service:latest
#
#  K8s resource hint  — requests: cpu=100m memory=256Mi
#                       limits:   cpu=300m memory=512Mi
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
      -pl pulsepay-notification-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src       pulsepay-shared-events/src
COPY pulsepay-notification-service/src pulsepay-notification-service/src

RUN mvn package \
      -pl pulsepay-notification-service -am \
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
     /build/pulsepay-notification-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8083

# SMTP settings — override from K8s Secret.
ENV SMTP_HOST=smtp.sendgrid.net
ENV SMTP_PORT=587
ENV SMTP_USERNAME=apikey
ENV SMTP_PASSWORD=changeme
ENV MAIL_FROM=noreply@pulsepay.com

# Retry configuration for transient delivery failures.
ENV NOTIFICATION_MAX_RETRY_ATTEMPTS=3
ENV NOTIFICATION_RETRY_DELAY_MS=2000

# ── JVM tuning — I/O-bound, blocks on SMTP and SMS delivery ─────────────────
# sun.net.inetaddr.ttl=30:
#   SendGrid, AWS SES, and other mail relays rotate IPs via DNS.  The JVM's
#   default indefinite DNS cache causes delivery failures after IP rotation.
#   30 s matches the typical mail-relay DNS TTL.
#
# sun.net.inetaddr.negative.ttl=10:
#   Negative caching (NXDOMAIN) should also expire quickly so a misconfigured
#   host name is re-tried after a DNS fix without restarting the JVM.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=70.0 \
  -XX:InitialRAMPercentage=40.0 \
  -XX:MinRAMPercentage=20.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom \
  -Dsun.net.inetaddr.ttl=30 \
  -Dsun.net.inetaddr.negative.ttl=10"

EXPOSE 8083

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
