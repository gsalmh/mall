#!/usr/bin/env bash
# 启动独立的开发用 MySQL 实例（3307 端口，root 空密码），不影响本机已有 3306 实例
# 说明：MySQL 8.0.30 在 APFS 上初始化后立即启动会报 "Can't create UNDO tablespace"，
#       初始化完成后删除 undo_001/undo_002，让 mysqld 启动时自行重建即可。
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
DATA_DIR="$ROOT_DIR/.mysql-data"
SOCK="$ROOT_DIR/.mysql.sock"
PORT=3307
MYSQLD="${MYSQLD:-/usr/local/mysql/bin/mysqld}"
MYSQL="${MYSQL:-/usr/local/mysql/bin/mysql}"

if [ ! -d "$DATA_DIR/mysql" ]; then
  echo "[dev-mysql] 初始化数据目录 $DATA_DIR ..."
  rm -rf "$DATA_DIR"
  mkdir -p "$DATA_DIR"
  "$MYSQLD" --initialize-insecure --datadir="$DATA_DIR" --basedir=/usr/local/mysql > "$ROOT_DIR/.mysql-init.log" 2>&1
  rm -f "$DATA_DIR"/undo_00*
fi

if ! "$MYSQL" -uroot -h127.0.0.1 -P$PORT -e "SELECT 1" >/dev/null 2>&1; then
  echo "[dev-mysql] 启动 $PORT 实例 ..."
  nohup "$MYSQLD" --datadir="$DATA_DIR" --basedir=/usr/local/mysql --port=$PORT \
    --socket="$SOCK" --pid-file="$ROOT_DIR/.mysql.pid" --log-error="$ROOT_DIR/.mysql.err" \
    --mysqlx=0 >/dev/null 2>&1 &
  ready=0
  for _ in $(seq 1 40); do
    if "$MYSQL" -uroot -h127.0.0.1 -P$PORT -e "SELECT 1" >/dev/null 2>&1; then
      ready=1
      break
    fi
    sleep 1
  done
  if [ "$ready" -ne 1 ]; then
    echo "[dev-mysql] 启动失败，最近日志："
    tail -30 "$ROOT_DIR/.mysql.err"
    exit 1
  fi
else
  echo "[dev-mysql] $PORT 实例已在运行"
fi

"$MYSQL" -uroot -h127.0.0.1 -P$PORT -e "CREATE DATABASE IF NOT EXISTS mall DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
echo "[dev-mysql] 就绪: mysql -uroot -h127.0.0.1 -P$PORT mall"
