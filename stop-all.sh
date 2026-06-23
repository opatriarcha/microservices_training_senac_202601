#!/usr/bin/env bash

ROOT="$(cd "$(dirname "$0")" && pwd)"
PIDS="$ROOT/.pids"

GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'

for pid_file in "$PIDS"/*.pid; do
  [ -f "$pid_file" ] || continue
  name=$(basename "$pid_file" .pid)
  pid=$(cat "$pid_file")
  if kill -0 "$pid" 2>/dev/null; then
    echo -e "${YELLOW}[STOP]${NC}  Stopping $name (PID $pid)..."
    kill "$pid"
  else
    echo -e "${GREEN}[INFO]${NC}  $name (PID $pid) was already stopped."
  fi
  rm -f "$pid_file"
done

echo -e "${GREEN}[DONE]${NC}  All services stopped."
