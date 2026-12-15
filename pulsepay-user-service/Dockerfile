# ════════════════════════════════════════════════════════════════════════════
#  PulsePay User Service — Production Dockerfile
#
#  Role     : Authentication & user management — registration, JWT issuance,
#             OTP, password reset, session management via Redis, bcrypt
#             password hashing, Kafka events for downstream services.
#  Profile  : Security-critical — handles credentials and tokens.  TLS
#             settings and SecureRandom are hardened beyond the defaults.
#             bcrypt hashing is CPU-intensive; GC should not interfere during
#             login bursts.
#  Port     : 8088
#
#  Build context : EDA project root
#  Build  : docker build -t pulsepay/user-service:latest \
#              -f pulsepay-user-service/Dockerfile .
#  Run    : docker run --rm -p 8088:8088 \
#              -e SPRING_PROFILES_ACTIVE=prod \
#              -e JWT_SECRET=<inject-from-k8s-secret> \
#              pulsepay/user-service:latest
#
#  K8s resource hint  — requests: cpu=150m memory=384Mi
#                       limits:   cpu=500m memory=768Mi
# ════════════════════════════════════════════════════════════════════════════

# ─── Stage 1 : Build ────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# ── Dependency-cache layer ───────────────────────────────────────────────────
# The user-service is listed as a module in the root POM even though it carries
# its own spring-boot-starter-parent — all module POMs are still required for
# the Maven reactor to resolve upstream dependencies (-am flag).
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
      -pl pulsepay-user-service -am \
      -B --no-transfer-progress

# ── Source layer ─────────────────────────────────────────────────────────────
COPY pulsepay-shared-events/src   pulsepay-shared-events/src
COPY pulsepay-user-service/src    pulsepay-user-service/src

RUN mvn package \
      -pl pulsepay-user-service -am \
      -DskipTests \
      -B --no-transfer-progress

# ─── Stage 2 : Runtime ──────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN apk add --no-cache wget \
 && rm -rf /var/cache/apk/*

# Non-root system user — especially important for the auth service which should
# never have elevated OS privileges even if the JVM is compromised.
RUN addgroup -S appgroup \
 && adduser  -S appuser -G appgroup -u 1001

WORKDIR /app

COPY --from=builder \
     /build/pulsepay-user-service/target/*.jar \
     app.jar

RUN chown appuser:appgroup app.jar

USER appuser

# ── Runtime environment variables ────────────────────────────────────────────
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8088

# JWT secret — MUST be injected from a K8s Secret at deploy time.
# This placeholder prevents the service from starting with an empty secret.
ENV JWT_SECRET=changeme-inject-from-k8s-secret
ENV JWT_EXPIRY_MINUTES=15
ENV REFRESH_TOKEN_EXPIRY_DAYS=7

# bcrypt strength — higher = slower login (security vs UX trade-off).
# 12 is a reasonable production value; above 14 may exceed HTTP timeouts.
ENV BCRYPT_STRENGTH=12

# Redis session TTL.
ENV SESSION_TTL_MINUTES=60

# ── JVM tuning — security-critical auth service ──────────────────────────────
# java.security.egd=file:/dev/./urandom:
#   SecureRandom is used for JWT signing and OTP generation on every request.
#   The /dev/./urandom path bypasses the blocking /dev/random on Linux,
#   preventing SecureRandom from stalling under high login concurrency.
#   The /dev/./ prefix is required to avoid Java treating it as /dev/urandom
#   directly (which some JVMs route differently).
#
# https.protocols=TLSv1.2,TLSv1.3:
#   Disable TLS 1.0 / 1.1 for all outbound connections made by this service
#   (Kafka TLS, Redis TLS) — OWASP A02:2021 / PCI-DSS 4.0 requirement.
#
# jdk.tls.ephemeralDHKeySize=2048:
#   Enforce minimum 2048-bit Diffie-Hellman key exchange for outbound TLS —
#   mitigates Logjam (CVE-2015-4000) class attacks.
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=72.0 \
  -XX:InitialRAMPercentage=45.0 \
  -XX:MinRAMPercentage=25.0 \
  -XX:+ExitOnOutOfMemoryError \
  -Djava.security.egd=file:/dev/./urandom \
  -Dhttps.protocols=TLSv1.2,TLSv1.3 \
  -Djdk.tls.ephemeralDHKeySize=2048"

EXPOSE 8088

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider \
      http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
