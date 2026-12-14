#!/usr/bin/env bash
# Boots a temporary mysqld (3307, --initialize-insecure), creates the test schema,
# runs the full Maven build including integration tests, then stops the instance
# and removes the temporary data directory (Docs/08 §5 测试环境约束).
#
# Usage: bash scripts/run-it.sh [extra maven args...]
set -euo pipefail

cd "$(dirname "$0")/.."

MYSQLD_BIN="${MYSQLD_BIN:-$(command -v mysqld || echo '/c/Program Files/MySQL/MySQL Server 8.2/bin/mysqld.exe')}"
MYSQL_BIN="${MYSQL_BIN:-$(command -v mysql || echo '/c/Program Files/MySQL/MySQL Server 8.2/bin/mysql.exe')}"
PORT=3307
WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/yuemanmew-it.XXXXXX")"
DATA_DIR="$WORK_DIR/data"
MYSQLD_PID=""

cleanup() {
  if [[ -n "$MYSQLD_PID" ]]; then
    kill "$MYSQLD_PID" 2>/dev/null || true
    sleep 2
    kill -9 "$MYSQLD_PID" 2>/dev/null || true
  fi
  rm -rf "$WORK_DIR"
}
trap cleanup EXIT

echo "== initializing temp datadir: $DATA_DIR"
"$MYSQLD_BIN" --no-defaults --initialize-insecure --datadir="$(cygpath -w "$DATA_DIR" 2>/dev/null || echo "$DATA_DIR")"

echo "== starting temp mysqld on port $PORT"
"$MYSQLD_BIN" --no-defaults --datadir="$(cygpath -w "$DATA_DIR" 2>/dev/null || echo "$DATA_DIR")" \
  --port="$PORT" --bind-address=127.0.0.1 --console &
MYSQLD_PID=$!

for attempt in $(seq 1 60); do
  if "$MYSQL_BIN" --no-defaults -h 127.0.0.1 -P "$PORT" -u root -e "SELECT 1" >/dev/null 2>&1; then
    break
  fi
  if [[ "$attempt" == 60 ]]; then
    echo "mysqld failed to become ready" >&2
    exit 1
  fi
  sleep 1
done

echo "== creating test schema"
"$MYSQL_BIN" --no-defaults -h 127.0.0.1 -P "$PORT" -u root \
  -e "CREATE DATABASE IF NOT EXISTS yuemanmew_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"

echo "== running maven verify (integration tests enabled)"
mvn -B clean verify -Dym.integration.enabled=true "$@"

echo "== integration build finished; cleaning up temp instance"
