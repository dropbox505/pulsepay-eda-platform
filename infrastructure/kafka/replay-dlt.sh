#!/usr/bin/env bash
set -euo pipefail

KAFKA_BOOTSTRAP="${KAFKA_BOOTSTRAP:-localhost:9092}"
SOURCE_TOPIC="${1:-}"
TARGET_TOPIC="${2:-}"
MAX_MESSAGES="${MAX_MESSAGES:-1000}"

if [[ -z "$SOURCE_TOPIC" || -z "$TARGET_TOPIC" ]]; then
  echo "Usage: replay-dlt.sh <source.dlt-topic> <target-topic>" >&2
  exit 2
fi

echo "Replaying up to ${MAX_MESSAGES} records from ${SOURCE_TOPIC} to ${TARGET_TOPIC}"

kafka-console-consumer.sh \
  --bootstrap-server "$KAFKA_BOOTSTRAP" \
  --topic "$SOURCE_TOPIC" \
  --from-beginning \
  --max-messages "$MAX_MESSAGES" \
  --property print.key=true \
  --property key.separator="|" \
| kafka-console-producer.sh \
  --bootstrap-server "$KAFKA_BOOTSTRAP" \
  --topic "$TARGET_TOPIC" \
  --property parse.key=true \
  --property key.separator="|"
