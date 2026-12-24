#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUNTIME="$ROOT/runtime"
JAR="$RUNTIME/College_Navigation.jar"
PIDFILE="$RUNTIME/college-navigation.pid"
mkdir -p "$RUNTIME/logs" "$RUNTIME/output"
if [ ! -f "$JAR" ]; then
  echo "Missing runtime JAR: $JAR" >&2
  exit 1
fi
if [ -f "$PIDFILE" ] && kill -0 "$(cat "$PIDFILE")" 2>/dev/null; then
  echo "College Navigation already running (PID $(cat "$PIDFILE"))"
  exit 0
fi
nohup java -jar "$JAR" \
  "--college.home=$ROOT" \
  --spring.profiles.active=prod \
  "--logging.file.name=$RUNTIME/logs/application.log" \
  >> "$RUNTIME/logs/stdout.log" 2>&1 &
echo $! > "$PIDFILE"
echo "College Navigation started (PID $!); default port 8070"
