# ============================================================
# PulsePay EDA — Generic Spring Boot Service Dockerfile
# Usage: docker build --build-arg SERVICE_NAME=pulsepay-user-service .
# ============================================================
FROM eclipse-temurin:21-jre-alpine AS runtime

# Non-root user for security
RUN addgroup -S pulsepay && adduser -S pulsepay -G pulsepay

WORKDIR /app

# Build args
ARG SERVICE_NAME
ARG SERVICE_VERSION=1.0.0

# Copy pre-built JAR
COPY ${SERVICE_NAME}/target/${SERVICE_NAME}-${SERVICE_VERSION}.jar app.jar
RUN chown pulsepay:pulsepay app.jar

USER pulsepay

# Production JVM flags
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:+UseG1GC \
  -XX:G1HeapRegionSize=16m \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=/tmp/heapdump.hprof \
  -Djava.security.egd=file:/dev/./urandom \
  -Dspring.backgroundpreinitializer.ignore=true"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
