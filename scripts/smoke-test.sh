#!/usr/bin/env bash
# Starts every service (jars already built, Kafka and Keycloak already up) and checks they work together.
set -euo pipefail
cd "$(dirname "$0")/../microservices"
mkdir -p logs
declare -A PIDS
trap 'kill "${PIDS[@]}" 2>/dev/null || true' EXIT

start() { # name port
  java -Xmx256m -jar "$1"/target/*.jar > "logs/$1.log" 2>&1 &
  PIDS[$1]=$!
  for _ in $(seq 90); do
    curl -sf "http://localhost:$2/actuator/health" > /dev/null && { echo "UP $1"; return; }
    sleep 2
  done
  echo "FAILED to start $1"; tail -50 "logs/$1.log"; exit 1
}
token() {
  curl -sSf http://localhost:8180/realms/ebank/protocol/openid-connect/token \
    -d grant_type=password -d client_id=ebank-angular -d username="$1" -d password=1234 | jq -r .access_token
}
expect() { # status path [token]
  local code
  for _ in $(seq 45); do
    code=$(curl -s -o /tmp/body -w '%{http_code}' ${3:+-H "Authorization: Bearer $3"} "http://localhost:9999$2")
    [ "$code" = "$1" ] && { echo "OK $1 $2"; return; }
    sleep 2
  done
  echo "FAILED $2: expected $1, got $code"; cat /tmp/body; tail -30 logs/gateway-service.log; exit 1
}

start config-service 8888
start discovery-service 8761
start customer-service 8056
start ebank-service 8057
start gateway-service 9999
start credit-service 8068
start notification-service 8071
start telegram-bot-service 8070

ADVISOR=$(token advisor)
CLIENT=$(token client1)
expect 200 /customers "$ADVISOR"
expect 200 /accounts "$ADVISOR"
expect 200 /accounts/mine "$CLIENT"
expect 200 /credits/mine "$CLIENT"
expect 200 /notifications "$CLIENT"
# The assistant is reachable through the gateway and keeps its role checks (no AI key here, hence 503)
expect 401 "/chat?question=hello"
expect 403 "/chat?question=hello" "$CLIENT"
expect 503 "/chat?question=hello" "$ADVISOR"
# The browser needs exactly one CORS header
n=$(curl -s -D - -o /dev/null -H 'Origin: http://localhost:4200' -H "Authorization: Bearer $ADVISOR" \
  "http://localhost:9999/chat?question=hello" | grep -ci '^access-control-allow-origin')
[ "$n" = 1 ] || { echo "FAILED: $n CORS headers"; exit 1; }
echo "OK CORS"

# Kafka: a decision in credit-service reaches the client through notification-service
REF=$(curl -sf -H "Authorization: Bearer $CLIENT" -H 'Content-Type: application/json' \
  -d '{"amount":50000,"months":24}' http://localhost:9999/credits | jq -r .reference)
curl -sf -o /dev/null -X PUT -H "Authorization: Bearer $ADVISOR" -H 'Content-Type: application/json' \
  -d '{"accepted":true,"reason":"Stable income"}' "http://localhost:9999/credits/$REF/decision"
for _ in $(seq 30); do
  curl -sf -H "Authorization: Bearer $CLIENT" http://localhost:9999/notifications > /tmp/notifications || true
  grep -q "$REF: ACCEPTED" /tmp/notifications && break
  sleep 2
done
grep -q "$REF: ACCEPTED" /tmp/notifications || { echo "FAILED: no notification for $REF"; tail -30 logs/notification-service.log; exit 1; }
echo "OK Kafka notification"

# Circuit breaker: accounts still answer when customer-service is down
curl -sf -H "Authorization: Bearer $ADVISOR" http://localhost:9999/accounts > /tmp/before
kill "${PIDS[customer-service]}"
wait "${PIDS[customer-service]}" || true
unset 'PIDS[customer-service]'
expect 200 /accounts "$ADVISOR"
echo "before: $(head -c 250 /tmp/before)"
echo "after:  $(head -c 250 /tmp/body)"
grep -q "Not available" /tmp/body || { echo "FAILED: fallback not used"; exit 1; }
echo "OK circuit breaker"
