#!/usr/bin/env bash
set -euo pipefail

container=$(docker run --rm -d -p 127.0.0.1:18080:8080 "$1")
trap 'docker stop --time 2 "$container" >/dev/null' EXIT
url=http://127.0.0.1:18080

curl -fs --retry 12 --retry-all-errors --retry-delay 1 --max-time 5 "$url/health" |
  jq -e '.status == "ok"' >/dev/null

result=$(curl -fsS -H 'Content-Type: application/json' -d '{"latencies":[100,10,40,30,20]}' "$url/stats")
echo "POST /stats -> $result"
jq -e '. == {"count":5,"min":10,"max":100,"mean":40,"p50":30,"p95":100,"p99":100}' <<< "$result" >/dev/null

status=$(curl -sS -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' -d '{"latencies":[-1]}' "$url/stats")
echo "POST /stats with negative latency -> HTTP $status"
test "$status" = 400
