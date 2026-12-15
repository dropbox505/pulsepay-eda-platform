# ════════════════════════════════════════════════════════════════════════════
#  PulsePay Frontend (React 19 + Vite) — Production Dockerfile
#  Build context : frontend/   (not the EDA root)
#  Build         : docker build -t pulsepay/frontend:latest frontend/
#  Run           : docker run --rm -p 80:80 pulsepay/frontend:latest
# ════════════════════════════════════════════════════════════════════════════

# ─── Stage 1 : Build ────────────────────────────────────────────────────────
# Node LTS on Alpine keeps the builder layer compact (~180 MB).
# Pin to a specific LTS major so upstream changes are deliberate, not implicit.
FROM node:22-alpine AS builder

WORKDIR /app

# ── Dependency-cache layer ───────────────────────────────────────────────────
# Copy only the dependency manifest files first.
# Docker caches this layer until package.json or package-lock.json changes —
# source file edits do not bust the npm install step.
COPY package.json package-lock.json ./

# Install production + dev dependencies (dev deps needed for Vite build step).
# --frozen-lockfile ensures the installed versions match the lockfile exactly,
# preventing silent dependency drift between environments.
RUN npm ci --frozen-lockfile

# ── Source layer ─────────────────────────────────────────────────────────────
# Copy application source AFTER dependencies — minimises cache invalidation.
COPY . .

# Compile TypeScript, bundle assets with Vite, and optimise for production.
# Output lands in /app/dist.
RUN npm run build

# ─── Stage 2 : Runtime ──────────────────────────────────────────────────────
# Official Nginx on Alpine (~25 MB) — smallest viable web server image.
# 'unprivileged' variant (1.27-alpine) runs the master process as root but
# worker processes as the built-in 'nginx' user; we override below to go
# fully rootless with the official nginx:alpine + rootless config approach.
FROM nginx:1.27-alpine AS runtime

# ── OWASP / CIS hardening ────────────────────────────────────────────────────
# Remove the default Nginx sample config — we provide our own hardened config.
RUN rm -rf /etc/nginx/conf.d/default.conf \
 && rm -rf /var/cache/apk/*

# Copy the project's production-hardened Nginx configuration.
# The config already includes: gzip, security headers, SPA fallback, proxy to
# the API gateway, static asset caching, and /health check endpoint.
COPY nginx.conf /etc/nginx/nginx.conf

# Copy the Vite build output from the build stage.
# /usr/share/nginx/html is the default root referenced in nginx.conf.
COPY --from=builder /app/dist /usr/share/nginx/html

# ── Nginx needs write access to its runtime directories ──────────────────────
# Running as non-root requires that nginx can write to its pid, cache, and log
# directories.  We chown them to the built-in nginx user (UID 101 on Alpine).
RUN chown -R nginx:nginx \
      /usr/share/nginx/html \
      /var/cache/nginx \
      /var/log/nginx \
      /etc/nginx/conf.d \
 && touch /var/run/nginx.pid \
 && chown nginx:nginx /var/run/nginx.pid

# Switch to the non-root nginx user — OWASP D-05 / CIS Docker Benchmark 4.1.
USER nginx

# Document the port Nginx listens on (see nginx.conf: listen 80).
EXPOSE 80

# ── Docker HEALTHCHECK ───────────────────────────────────────────────────────
# Probe the /health endpoint defined in nginx.conf.
# Kubernetes will also apply its own liveness/readiness probes in the manifest.
#   --start-period=15s : Nginx starts in <1 s but we give a small grace period
#   --interval=30s     : probe frequency
#   --timeout=5s       : lightweight static response; timeout can be short
#   --retries=3        : mark unhealthy after 3 consecutive failures
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost/health || exit 1

# ── Entry point ───────────────────────────────────────────────────────────────
# exec form is mandatory — shell form wraps PID 1 in /bin/sh, which swallows
# SIGTERM and prevents Docker / Kubernetes from stopping the container cleanly.
# -g 'daemon off;' keeps Nginx in the foreground so Docker can track its PID.
CMD ["nginx", "-g", "daemon off;"]
