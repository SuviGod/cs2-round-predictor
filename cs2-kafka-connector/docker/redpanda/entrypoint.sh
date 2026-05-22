#!/bin/bash
set -e

rpk redpanda start \
  --overprovisioned \
  --smp 1 \
  --memory 512M \
  --reserve-memory 0M \
  --node-id 0 \
  --check=false \
  --kafka-addr PLAINTEXT://0.0.0.0:9092,DOCKER://0.0.0.0:9093 \
  --advertise-kafka-addr PLAINTEXT://localhost:9092,DOCKER://host.docker.internal:9093 &

REDPANDA_PID=$!

echo "Waiting for Redpanda to be healthy..."
until rpk cluster health 2>/dev/null | grep -q "Healthy:.*true"; do
  sleep 1
done

rpk topic create cs2.gsi.events           --partitions 1 --replicas 1 --if-not-exists
rpk topic create cs2.gsi.predictions      --partitions 1 --replicas 1 --if-not-exists
rpk topic create cs2.gsi.manual.requests  --partitions 1 --replicas 1 --if-not-exists -c retention.ms=3600000
rpk topic create cs2.gsi.manual.responses --partitions 1 --replicas 1 --if-not-exists -c retention.ms=300000

echo "Broker ready. Topics: cs2.gsi.events, cs2.gsi.predictions, cs2.gsi.manual.requests, cs2.gsi.manual.responses"

wait $REDPANDA_PID
