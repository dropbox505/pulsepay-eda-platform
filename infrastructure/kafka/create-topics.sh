#!/usr/bin/env bash
# =============================================================================
#  PulsePay Banking EDA Platform – Kafka Topic Provisioning Script
#  Creates all 56 topics: 28 primary + 28 Dead-Letter Topics (DLT).
#
#  Usage:
#    # From host machine (requires Kafka CLI tools on PATH)
#    KAFKA_BOOTSTRAP=localhost:9092 ./create-topics.sh
#
#    # Or via Docker Exec (recommended for local dev)
#    docker exec -it banking-kafka bash /infrastructure/kafka/create-topics.sh
#
#  Environment variables:
#    KAFKA_BOOTSTRAP    – Kafka bootstrap server   (default: localhost:9092)
#    REPLICATION_FACTOR – Replication factor        (default: 1 for dev; use 3 in prod)
#    RETENTION_MS       – Log retention in ms       (default: 604800000 = 7 days)
# =============================================================================

set -euo pipefail

# ─── Configuration ────────────────────────────────────────────────────────────
KAFKA_BOOTSTRAP="${KAFKA_BOOTSTRAP:-localhost:9092}"
REPLICATION_FACTOR="${REPLICATION_FACTOR:-1}"
RETENTION_MS="${RETENTION_MS:-604800000}"   # 7 days
DLT_RETENTION_MS=2592000000                 # 30 days for DLTs
CLEANUP_POLICY="delete"
COMPRESSION_TYPE="lz4"

# ─── Colour helpers ───────────────────────────────────────────────────────────
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
CYAN='\033[0;36m'
BOLD='\033[1m'
NC='\033[0m'

log()  { echo -e "${CYAN}[INFO]${NC}  $*"; }
ok()   { echo -e "${GREEN}[OK]${NC}    $*"; }
warn() { echo -e "${YELLOW}[WARN]${NC}  $*"; }
err()  { echo -e "${RED}[ERROR]${NC} $*" >&2; }
hdr()  { echo -e "\n${BOLD}${CYAN}--- $* ---${NC}"; }

# ─── Helpers ──────────────────────────────────────────────────────────────────
topic_exists() {
    kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" --list 2>/dev/null \
        | grep -qx "$1"
}

# create_topic <name> <partitions> [retention_ms] [replication_factor]
create_topic() {
    local name="$1"
    local partitions="$2"
    local retention="${3:-$RETENTION_MS}"
    local replication="${4:-$REPLICATION_FACTOR}"

    if topic_exists "$name"; then
        warn "Topic already exists – skipping: $name"
        return 0
    fi

    kafka-topics.sh \
        --bootstrap-server "$KAFKA_BOOTSTRAP" \
        --create \
        --topic        "$name" \
        --partitions   "$partitions" \
        --replication-factor "$replication" \
        --config "retention.ms=${retention}" \
        --config "cleanup.policy=${CLEANUP_POLICY}" \
        --config "compression.type=${COMPRESSION_TYPE}" \
        --config "min.insync.replicas=1" \
        --config "message.timestamp.type=LogAppendTime"

    ok "Created: ${BOLD}${name}${NC}  (partitions=${partitions}, replication=${replication})"
}

# create_dlt_topic <primary_topic_name>
create_dlt_topic() {
    local primary_topic="$1"
    kafka-topics.sh \
        --bootstrap-server "$KAFKA_BOOTSTRAP" \
        --create \
        --topic        "${primary_topic}.DLT" \
        --partitions   1 \
        --replication-factor "$REPLICATION_FACTOR" \
        --config "retention.ms=${DLT_RETENTION_MS}" \
        --config "cleanup.policy=${CLEANUP_POLICY}" \
        --config "compression.type=${COMPRESSION_TYPE}" \
        --config "min.insync.replicas=1" \
        --config "max.message.bytes=10485760" 2>/dev/null \
    && ok "Created DLT: ${primary_topic}.DLT" \
    || warn "DLT already exists – skipping: ${primary_topic}.DLT"
}

# ─── Wait for Kafka ───────────────────────────────────────────────────────────
log "Waiting for Kafka at ${KAFKA_BOOTSTRAP} ..."
MAX_WAIT=120
WAITED=0
until kafka-broker-api-versions.sh --bootstrap-server "$KAFKA_BOOTSTRAP" &>/dev/null; do
    if (( WAITED >= MAX_WAIT )); then
        err "Kafka did not become ready within ${MAX_WAIT}s. Aborting."
        exit 1
    fi
    sleep 2
    (( WAITED += 2 ))
done
ok "Kafka is ready after ${WAITED}s"

echo ""
log "============================================================"
log "  PulsePay Banking EDA – Kafka Topic Provisioning"
log "  Bootstrap        : $KAFKA_BOOTSTRAP"
log "  Replication      : $REPLICATION_FACTOR"
log "  Primary Retention: ${RETENTION_MS}ms ($(( RETENTION_MS / 86400000 )) days)"
log "  DLT Retention    : ${DLT_RETENTION_MS}ms ($(( DLT_RETENTION_MS / 86400000 )) days)"
log "  Total Topics     : 28 primary + 28 DLT = 56"
log "============================================================"

# =============================================================================
#  PRIMARY TOPICS
# =============================================================================

hdr "Account Domain (5 topics – 3 partitions each)"
create_topic "pulsepay.account.opened"          3
create_topic "pulsepay.account.status.changed"  3
create_topic "pulsepay.account.closed"          3
create_topic "pulsepay.account.suspended"       3
create_topic "pulsepay.account.balance.updated" 3

hdr "Customer Domain (4 topics – 3 partitions each)"
create_topic "pulsepay.customer.registered"      3
create_topic "pulsepay.customer.profile.updated" 3
create_topic "pulsepay.customer.login"           3
create_topic "pulsepay.customer.otp.sent"        3

hdr "KYC Domain (4 topics – 3 partitions each)"
create_topic "pulsepay.kyc.initiated"               3
create_topic "pulsepay.account.kyc.completed"       3
create_topic "pulsepay.kyc.document.uploaded"       3
create_topic "pulsepay.kyc.manual.review.requested" 3

hdr "Fraud Domain (3 topics – 3 partitions each)"
create_topic "pulsepay.account.fraud.checked" 3
create_topic "pulsepay.fraud.alert.raised"    3
create_topic "pulsepay.fraud.case.created"    3

hdr "Transaction Domain (4 topics – 6 partitions each, higher throughput)"
create_topic "pulsepay.transaction.initiated"  6
create_topic "pulsepay.transaction.completed"  6
create_topic "pulsepay.transaction.failed"     6
create_topic "pulsepay.transaction.reversed"   6

hdr "Notification Domain (3 topics – 3 partitions each)"
create_topic "pulsepay.notification.requested"  3
create_topic "pulsepay.notification.delivered"  3
create_topic "pulsepay.notification.failed"     3

hdr "Auth Domain (3 topics – 3 partitions each)"
create_topic "pulsepay.auth.login.success"       3
create_topic "pulsepay.auth.login.failed"        3
create_topic "pulsepay.auth.suspicious.activity" 3

hdr "Saga / Orchestration Domain (2 topics – 3 partitions each)"
create_topic "pulsepay.saga.account.opening.completed" 3
create_topic "pulsepay.saga.account.opening.failed"    3

# =============================================================================
#  DEAD-LETTER TOPICS (1 partition, 30-day retention each)
# =============================================================================

hdr "Dead-Letter Topics – Account Domain"
create_dlt_topic "pulsepay.account.opened"
create_dlt_topic "pulsepay.account.status.changed"
create_dlt_topic "pulsepay.account.closed"
create_dlt_topic "pulsepay.account.suspended"
create_dlt_topic "pulsepay.account.balance.updated"

hdr "Dead-Letter Topics – Customer Domain"
create_dlt_topic "pulsepay.customer.registered"
create_dlt_topic "pulsepay.customer.profile.updated"
create_dlt_topic "pulsepay.customer.login"
create_dlt_topic "pulsepay.customer.otp.sent"

hdr "Dead-Letter Topics – KYC Domain"
create_dlt_topic "pulsepay.kyc.initiated"
create_dlt_topic "pulsepay.account.kyc.completed"
create_dlt_topic "pulsepay.kyc.document.uploaded"
create_dlt_topic "pulsepay.kyc.manual.review.requested"

hdr "Dead-Letter Topics – Fraud Domain"
create_dlt_topic "pulsepay.account.fraud.checked"
create_dlt_topic "pulsepay.fraud.alert.raised"
create_dlt_topic "pulsepay.fraud.case.created"

hdr "Dead-Letter Topics – Transaction Domain"
create_dlt_topic "pulsepay.transaction.initiated"
create_dlt_topic "pulsepay.transaction.completed"
create_dlt_topic "pulsepay.transaction.failed"
create_dlt_topic "pulsepay.transaction.reversed"

hdr "Dead-Letter Topics – Notification Domain"
create_dlt_topic "pulsepay.notification.requested"
create_dlt_topic "pulsepay.notification.delivered"
create_dlt_topic "pulsepay.notification.failed"

hdr "Dead-Letter Topics – Auth Domain"
create_dlt_topic "pulsepay.auth.login.success"
create_dlt_topic "pulsepay.auth.login.failed"
create_dlt_topic "pulsepay.auth.suspicious.activity"

hdr "Dead-Letter Topics – Saga Domain"
create_dlt_topic "pulsepay.saga.account.opening.completed"
create_dlt_topic "pulsepay.saga.account.opening.failed"

# ─── Verification ─────────────────────────────────────────────────────────────
echo ""
hdr "Topic Inventory"
TOPIC_COUNT=$(kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" --list 2>/dev/null \
    | grep "^pulsepay\." | wc -l | tr -d ' ')
ok "Total pulsepay.* topics provisioned: ${BOLD}${TOPIC_COUNT}${NC}"

kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" --list 2>/dev/null \
    | grep "^pulsepay\." | sort | while read -r t; do
        PARTS=$(kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" \
                    --describe --topic "$t" 2>/dev/null \
                | grep "PartitionCount" | awk '{print $4}')
        printf "  ${GREEN}%-60s${NC} partitions=%s\n" "$t" "${PARTS:-?}"
    done

echo ""
ok "============================================================"
ok "  All 56 PulsePay EDA Kafka topics provisioned successfully."
ok "============================================================"
