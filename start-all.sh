#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
LOGS="$ROOT/.logs"
PIDS="$ROOT/.pids"

mkdir -p "$LOGS" "$PIDS"

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'

log()  { echo -e "${GREEN}[START]${NC} $*"; }
warn() { echo -e "${YELLOW}[WAIT] ${NC} $*"; }
err()  { echo -e "${RED}[ERROR]${NC} $*"; }

# Build all modules first (skip tests for speed)
log "Building all modules..."
cd "$ROOT"
mvn clean package -DskipTests -q
log "Build complete."

wait_for_health() {
  local name=$1 url=$2 retries=${3:-30}
  warn "Waiting for $name at $url ..."
  for i in $(seq 1 $retries); do
    if curl -sf "$url" > /dev/null 2>&1; then
      log "$name is UP"
      return 0
    fi
    sleep 2
  done
  err "$name did not start after $((retries * 2))s"
  return 1
}

start_service() {
  local name=$1 jar=$2 port=$3
  log "Starting $name on port $port..."
  java -jar "$jar" \
    > "$LOGS/$name.log" 2>&1 &
  echo $! > "$PIDS/$name.pid"
  log "$name started (PID $(cat "$PIDS/$name.pid")) — logs: $LOGS/$name.log"
}

# --- config-server ---
start_service config-server \
  "$ROOT/config-server/target/config-server-1.0.0-SNAPSHOT.jar" 8888
wait_for_health config-server "http://localhost:8888/actuator/health"

# --- eureka-server ---
start_service eureka-server \
  "$ROOT/eureka-server/target/eureka-server-1.0.0-SNAPSHOT.jar" 8761
wait_for_health eureka-server "http://localhost:8761/actuator/health"

# --- student-service ---
start_service student-service \
  "$ROOT/student-service/target/student-service-1.0.0-SNAPSHOT.jar" 8081
wait_for_health student-service "http://localhost:8081/actuator/health"

# --- course-service ---
start_service course-service \
  "$ROOT/course-service/target/course-service-1.0.0-SNAPSHOT.jar" 8082
wait_for_health course-service "http://localhost:8082/actuator/health"

# --- api-gateway ---
start_service api-gateway \
  "$ROOT/api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar" 8080
wait_for_health api-gateway "http://localhost:8080/actuator/health"

echo ""
log "All services are running!"
echo ""
echo "  Eureka Dashboard : http://localhost:8761"
echo "  Config Server    : http://localhost:8888"
echo "  API Gateway      : http://localhost:8080"
echo "  Student Service  : http://localhost:8081/students"
echo "  Course Service   : http://localhost:8082/courses"
echo ""
echo "  Run ./stop-all.sh to stop everything."
