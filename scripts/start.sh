#!/usr/bin/env bash
# 用法：scripts/start.sh [端口，默认 8080]
set -euo pipefail
cd "$(dirname "$0")/.."

PORT="${1:-${PORT:-8080}}"
export DB_USERNAME="${DB_USERNAME:-root}"
export DB_PASSWORD="${DB_PASSWORD:-123456}"

if [ ! -f target/eduadmin-0.0.1-SNAPSHOT.jar ]; then
  echo "未找到可执行包，正在打包（跳过测试）..."
  mvn -q -DskipTests package
fi

echo "启动 EduAdmin：端口 ${PORT}，数据库 eduadmin@${DB_USERNAME}"
echo "访问 http://localhost:${PORT}  （Ctrl+C 停止）"
exec java -jar target/eduadmin-0.0.1-SNAPSHOT.jar --server.port="${PORT}"
