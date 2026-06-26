#!/usr/bin/env bash
# Drive CPU load through the ingress so the HorizontalPodAutoscaler scales the deployment out.
# Watch it react in another terminal: kubectl -n store-api get hpa store-api --watch
source "$(dirname "$0")/lib.sh"

HOST="${HOST:-store-api.localtest.me}"
WORKERS="${WORKERS:-40}"
DURATION="${DURATION:-180}"
MILLIS="${MILLIS:-400}"
URL="http://${HOST}/api/load?millis=${MILLIS}"

echo "Driving load with $WORKERS workers against $URL for ${DURATION}s"
echo "Watch the autoscaler: kubectl -n $NAMESPACE get hpa $RELEASE --watch"

deadline=$(( $(date +%s) + DURATION ))
pids=()
for _ in $(seq 1 "$WORKERS"); do
  ( while [ "$(date +%s)" -lt "$deadline" ]; do curl -s -o /dev/null "$URL" || true; done ) &
  pids+=($!)
done

trap 'kill "${pids[@]}" 2>/dev/null || true' INT TERM
wait
echo "Load finished — the HPA will scale back down after the stabilization window (~5m)."
