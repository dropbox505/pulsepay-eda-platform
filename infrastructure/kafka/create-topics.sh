#!/usr/bin/env bash
# =============================================================================
#  PulsePay Banking EDA Platform – Kafka Topic Provisioning Script
#  Creates 64 active topics (32 primary + 32 DLT) and 2 migration topics.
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
#    REPLICATION_FACTOR – Replication factor        (default: 3; set 1 for a single-node dev broker)
#    RETENTION_MS       – Log retention in ms       (default: 604800000 = 7 days)
#    KAFKA_SECURITY_PROTOCOL, KAFKA_SASL_MECHANISM,
#    KAFKA_API_KEY, KAFKA_API_SECRET – optional authenticated Kafka admin credentials
# =============================================================================

set -euo pipefail

# ─── Configuration ────────────────────────────────────────────────────────────
KAFKA_BOOTSTRAP="${KAFKA_BOOTSTRAP:-localhost:9092}"
REPLICATION_FACTOR="${REPLICATION_FACTOR:-3}"
RETENTION_MS="${RETENTION_MS:-604800000}"   # 7 days
DLT_RETENTION_MS=2592000000                 # 30 days for DLTs
CLEANUP_POLICY="delete"
COMPRESSION_TYPE="lz4"
MIN_INSYNC_REPLICAS="${MIN_INSYNC_REPLICAS:-2}"
USER_REGISTERED_TOPIC="${KAFKA_TOPIC_USER_REGISTERED:-pulsepay.user.registered}"
USER_UPDATED_TOPIC="${KAFKA_TOPIC_USER_UPDATED:-pulsepay.user.updated}"
USER_LOGIN_SUCCESS_TOPIC="${KAFKA_TOPIC_USER_LOGIN_SUCCESS:-pulsepay.user.login.success}"
USER_LOGIN_FAILED_TOPIC="${KAFKA_TOPIC_USER_LOGIN_FAILED:-pulsepay.user.login.failed}"
USER_SUSPICIOUS_ACTIVITY_TOPIC="${KAFKA_TOPIC_USER_SUSPICIOUS_ACTIVITY:-pulsepay.user.suspicious.activity}"
USER_LOGOUT_TOPIC="${KAFKA_TOPIC_USER_LOGOUT:-pulsepay.user.logout}"
USER_PASSWORD_RESET_REQUESTED_TOPIC="${KAFKA_TOPIC_USER_PASSWORD_RESET_REQUESTED:-pulsepay.user.password.reset.requested}"
LEGACY_USER_EVENTS_TOPIC="${KAFKA_TOPIC_LEGACY_USER_EVENTS:-user.events}"

KAFKA_COMMAND_CONFIG_ARGS=()
KAFKA_COMMAND_CONFIG=""
if [[ -n "${KAFKA_SECURITY_PROTOCOL:-}" && "$KAFKA_SECURITY_PROTOCOL" != "PLAINTEXT" ]]; then
    : "${KAFKA_API_KEY:?KAFKA_API_KEY is required for authenticated Kafka administration}"
    : "${KAFKA_API_SECRET:?KAFKA_API_SECRET is required for authenticated Kafka administration}"
    KAFKA_SASL_MECHANISM="${KAFKA_SASL_MECHANISM:-PLAIN}"
    KAFKA_COMMAND_CONFIG="$(mktemp)"
    chmod 600 "$KAFKA_COMMAND_CONFIG"
    printf 'security.protocol=%s\nsasl.mechanism=%s\nsasl.jaas.config=org.apache.kafka.common.security.plain.PlainLoginModule required username="%s" password="%s";\n' \
        "$KAFKA_SECURITY_PROTOCOL" "$KAFKA_SASL_MECHANISM" "$KAFKA_API_KEY" "$KAFKA_API_SECRET" \
        > "$KAFKA_COMMAND_CONFIG"
    KAFKA_COMMAND_CONFIG_ARGS=(--command-config "$KAFKA_COMMAND_CONFIG")
    trap '[[ -z "${KAFKA_COMMAND_CONFIG:-}" ]] || rm -f -- "$KAFKA_COMMAND_CONFIG"' EXIT
fi

EXPECTED_TOPICS=()
EXPECTED_PARTITIONS=()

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
    kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" "${KAFKA_COMMAND_CONFIG_ARGS[@]}" --list 2>/dev/null \
        | grep -qx "$1"
}

# create_topic <name> <partitions> [retention_ms] [replication_factor]
create_topic() {
    local name="$1"
    local partitions="$2"
    local retention="${3:-$RETENTION_MS}"
    local replication="${4:-$REPLICATION_FACTOR}"

    if topic_exists "$name"; then
        warn "Topic already exists – keeping it unchanged: $name"
        EXPECTED_TOPICS+=("$name")
        EXPECTED_PARTITIONS+=("$partitions")
        return 0
    fi

    kafka-topics.sh \
        --bootstrap-server "$KAFKA_BOOTSTRAP" \
        "${KAFKA_COMMAND_CONFIG_ARGS[@]}" \
        --create \
        --if-not-exists \
        --topic        "$name" \
        --partitions   "$partitions" \
        --replication-factor "$replication" \
        --config "retention.ms=${retention}" \
        --config "cleanup.policy=${CLEANUP_POLICY}" \
        --config "compression.type=${COMPRESSION_TYPE}" \
        --config "min.insync.replicas=${MIN_INSYNC_REPLICAS}" \
        --config "message.timestamp.type=LogAppendTime"

    ok "Created: ${BOLD}${name}${NC}  (partitions=${partitions}, replication=${replication})"
    EXPECTED_TOPICS+=("$name")
    EXPECTED_PARTITIONS+=("$partitions")
}

# create_dlt_topic <primary_topic_name>
create_dlt_topic() {
    local primary_topic="$1"
    local name="${primary_topic}.DLT"
    EXPECTED_TOPICS+=("$name")
    EXPECTED_PARTITIONS+=(1)
    kafka-topics.sh \
        --bootstrap-server "$KAFKA_BOOTSTRAP" \
        "${KAFKA_COMMAND_CONFIG_ARGS[@]}" \
        --create \
        --if-not-exists \
        --topic        "$name" \
        --partitions   1 \
        --replication-factor "$REPLICATION_FACTOR" \
        --config "retention.ms=${DLT_RETENTION_MS}" \
        --config "cleanup.policy=${CLEANUP_POLICY}" \
        --config "compression.type=${COMPRESSION_TYPE}" \
        --config "min.insync.replicas=${MIN_INSYNC_REPLICAS}" \
        --config "max.message.bytes=10485760"
    ok "Ensured DLT: ${name}"
}

# ─── Wait for Kafka ───────────────────────────────────────────────────────────
log "Waiting for Kafka at ${KAFKA_BOOTSTRAP} ..."
MAX_WAIT=120
WAITED=0
until kafka-broker-api-versions.sh --bootstrap-server "$KAFKA_BOOTSTRAP" "${KAFKA_COMMAND_CONFIG_ARGS[@]}" &>/dev/null; do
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
log "  Total Topics     : 32 primary + 32 DLT + 2 legacy migration topics = 66"
log "============================================================"

# =============================================================================
#  PRIMARY TOPICS
# =============================================================================

hdr "User Domain (7 topics – 3 partitions each)"
create_topic "$USER_REGISTERED_TOPIC"                   3
create_topic "$USER_UPDATED_TOPIC"                      3
create_topic "$USER_LOGIN_SUCCESS_TOPIC"                 3
create_topic "$USER_LOGIN_FAILED_TOPIC"                  3
create_topic "$USER_SUSPICIOUS_ACTIVITY_TOPIC"           3
create_topic "$USER_LOGOUT_TOPIC"                        3
create_topic "$USER_PASSWORD_RESET_REQUESTED_TOPIC"      3

hdr "Legacy User Events (temporary migration compatibility)"
create_topic "$LEGACY_USER_EVENTS_TOPIC"                  2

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

hdr "Saga / Orchestration Domain (2 topics – 3 partitions each)"
create_topic "pulsepay.saga.account.opening.completed" 3
create_topic "pulsepay.saga.account.opening.failed"    3

# =============================================================================
#  DEAD-LETTER TOPICS (1 partition, 30-day retention each)
# =============================================================================

hdr "Dead-Letter Topics – User Domain"
create_dlt_topic "$USER_REGISTERED_TOPIC"
create_dlt_topic "$USER_UPDATED_TOPIC"
create_dlt_topic "$USER_LOGIN_SUCCESS_TOPIC"
create_dlt_topic "$USER_LOGIN_FAILED_TOPIC"
create_dlt_topic "$USER_SUSPICIOUS_ACTIVITY_TOPIC"
create_dlt_topic "$USER_LOGOUT_TOPIC"
create_dlt_topic "$USER_PASSWORD_RESET_REQUESTED_TOPIC"
create_dlt_topic "$LEGACY_USER_EVENTS_TOPIC"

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

hdr "Dead-Letter Topics – Saga Domain"
create_dlt_topic "pulsepay.saga.account.opening.completed"
create_dlt_topic "pulsepay.saga.account.opening.failed"

# ─── Verification ─────────────────────────────────────────────────────────────
echo ""
hdr "Topic Inventory"
TOPIC_LIST=$(kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" "${KAFKA_COMMAND_CONFIG_ARGS[@]}" --list 2>/dev/null)
for topic_index in "${!EXPECTED_TOPICS[@]}"; do
    expected_topic="${EXPECTED_TOPICS[$topic_index]}"
    if ! grep -Fxq "$expected_topic" <<< "$TOPIC_LIST"; then
        err "Expected topic is missing after provisioning: $expected_topic"
        exit 1
    fi
    description=$(kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" \
        "${KAFKA_COMMAND_CONFIG_ARGS[@]}" --describe --topic "$expected_topic")
    actual_partitions=$(sed -n 's/.*PartitionCount: \([0-9][0-9]*\).*/\1/p' <<< "$description" | head -n 1)
    if [[ "$actual_partitions" != "${EXPECTED_PARTITIONS[$topic_index]}" ]]; then
        err "Topic $expected_topic has ${actual_partitions:-unknown} partitions; expected ${EXPECTED_PARTITIONS[$topic_index]}"
        exit 1
    fi
done
TOPIC_COUNT=$(printf '%s\n' "$TOPIC_LIST" \
    | grep "^pulsepay\." | wc -l | tr -d ' ')
ok "Verified ${BOLD}${#EXPECTED_TOPICS[@]}${NC} required topics and partition counts; broker has ${BOLD}${TOPIC_COUNT}${NC} pulsepay.* topics"

kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" "${KAFKA_COMMAND_CONFIG_ARGS[@]}" --list 2>/dev/null \
    | grep "^pulsepay\." | sort | while read -r t; do
        PARTS=$(kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP" \
                    "${KAFKA_COMMAND_CONFIG_ARGS[@]}" \
                    --describe --topic "$t" 2>/dev/null \
                | grep "PartitionCount" | awk '{print $4}')
        printf "  ${GREEN}%-60s${NC} partitions=%s\n" "$t" "${PARTS:-?}"
    done

echo ""
ok "============================================================"
ok "  All required PulsePay EDA Kafka topics provisioned successfully."
ok "============================================================"
