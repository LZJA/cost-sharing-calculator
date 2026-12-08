#!/bin/bash
set -euo pipefail

# 成本分摊与记账簿后端：本地打包 -> 生产备份 -> 上传重建 -> 健康检查 -> 失败自动回滚 -> 清理悬空镜像
# 用法：
#   ./scripts/deploy-backend.sh                 # 标准发布（先跑单测再打包发布）
#   ./scripts/deploy-backend.sh --skip-tests    # 跳过单测直接打包发布
#   ./scripts/deploy-backend.sh --sync-local    # 发布生产的同时重建本地后端容器
#   ./scripts/deploy-backend.sh --check         # 仅检查本地 Docker、SSH 连通性与生产状态（不发布）

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
BACKEND_DIR="${ROOT_DIR}/backend"
JAR_LOCAL="${BACKEND_DIR}/target/cost-sharing-backend-1.0.0.jar"
MAVEN_IMAGE="${MAVEN_IMAGE:-maven:3.9.12-eclipse-temurin-17}"

DEPLOY_HOST="${DEPLOY_HOST:-root@8.136.193.199}"
DEPLOY_DIR="${DEPLOY_DIR:-/opt/cost-sharing/backend}"
COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
BACKEND_SERVICE="${BACKEND_SERVICE:-backend}"
BACKEND_CONTAINER="${BACKEND_CONTAINER:-cost-sharing-backend-prod}"
BACKUP_SCRIPT="${BACKUP_SCRIPT:-/usr/local/bin/backup-cost-sharing-db.sh}"
HEALTH_URLS=(
  "${DEPLOY_HEALTH_URL:-https://cost.higheq.top/api/auth/me}"
  "https://cost.higheq.top/api/ledger/categories"
  "https://cost.higheq.top/api/ledger/statistics"
)

SKIP_TESTS=0
SYNC_LOCAL=0
CHECK_ONLY=0

for arg in "$@"; do
  case "$arg" in
    --skip-tests) SKIP_TESTS=1 ;;
    --sync-local) SYNC_LOCAL=1 ;;
    --check) CHECK_ONLY=1 ;;
    -h|--help)
      sed -n '3,11p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "未知参数: $arg" >&2
      exit 1
      ;;
  esac
done

log() {
  printf '[%s] %s\n' "$(date '+%H:%M:%S')" "$*"
}

require_cmd() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "缺少依赖命令: $1" >&2
    exit 1
  fi
}

require_cmd docker
require_cmd ssh
require_cmd scp
require_cmd curl

if ! docker info >/dev/null 2>&1; then
  echo "Docker 未启动，请先打开 Docker Desktop。" >&2
  exit 1
fi

log "检查生产服务器 SSH 连通性与容器状态 (${DEPLOY_HOST})..."
ssh -o BatchMode=yes -o ConnectTimeout=8 "$DEPLOY_HOST" "
  set -euo pipefail
  test -d '${DEPLOY_DIR}'
  test -f '${DEPLOY_DIR}/${COMPOSE_FILE}'
  docker ps --format '{{.Names}}\t{{.Status}}'
  df -h / | tail -n 1
"

if [ "$CHECK_ONLY" -eq 1 ]; then
  log "预检完成（--check 模式，未执行发布）。"
  exit 0
fi

# 1. 本地 Java 17 Maven 测试与打包（零服务器编译负担）
if [ "$SKIP_TESTS" -eq 0 ]; then
  log "运行后端单元测试并打包 JAR..."
  docker run --rm \
    -v "${BACKEND_DIR}:/app" \
    -v "${HOME}/.m2:/root/.m2" \
    -w /app \
    "$MAVEN_IMAGE" \
    mvn clean package -q
else
  log "跳过单测，直接打包 JAR..."
  docker run --rm \
    -v "${BACKEND_DIR}:/app" \
    -v "${HOME}/.m2:/root/.m2" \
    -w /app \
    "$MAVEN_IMAGE" \
    mvn clean package -DskipTests -q
fi

if [ ! -s "$JAR_LOCAL" ]; then
  echo "打包失败：未生成 ${JAR_LOCAL}" >&2
  exit 1
fi
log "本地打包完成：$(ls -lh "$JAR_LOCAL" | awk '{print $5}') -> ${JAR_LOCAL}"

# 2. 发布前自动做一次生产库快照（失败不阻断前先告警，存在备份脚本时强制执行成功）
log "执行发布前生产数据库快照备份..."
ssh -o BatchMode=yes "$DEPLOY_HOST" "
  set -euo pipefail
  if [ -x '${BACKUP_SCRIPT}' ]; then
    '${BACKUP_SCRIPT}'
  else
    echo '提示：未找到 ${BACKUP_SCRIPT}，跳过发布前数据库备份'
  fi
"

# 3. 上传新 JAR（先上传到临时文件，再原子备份替换）
log "上传 JAR 至 ${DEPLOY_HOST}:${DEPLOY_DIR}/app.jar.new ..."
scp -o BatchMode=yes "$JAR_LOCAL" "${DEPLOY_HOST}:${DEPLOY_DIR}/app.jar.new"

rollback_remote() {
  echo "" >&2
  log "⚠️ 检测到新版本启动或健康检查失败，正在自动回滚至 app.jar.bak..." >&2
  ssh -o BatchMode=yes "$DEPLOY_HOST" "
    set -euo pipefail
    cd '${DEPLOY_DIR}'
    if [ -f app.jar.bak ]; then
      cp app.jar.bak app.jar
      docker compose -f '${COMPOSE_FILE}' up -d --build --no-deps '${BACKEND_SERVICE}'
      echo '已恢复旧版 app.jar.bak 并重新启动容器。'
    else
      echo '未找到 app.jar.bak，无法自动回滚！' >&2
    fi
  " || true
}

log "备份旧包并重建启动 ${BACKEND_CONTAINER}（--no-deps，不影响数据库与同机服务）..."
if ! ssh -o BatchMode=yes "$DEPLOY_HOST" "
  set -euo pipefail
  cd '${DEPLOY_DIR}'
  if [ -f app.jar ]; then
    cp app.jar app.jar.bak
  fi
  mv app.jar.new app.jar
  docker compose -f '${COMPOSE_FILE}' up -d --build --no-deps '${BACKEND_SERVICE}'
"; then
  rollback_remote
  exit 1
fi

# 4. 等待 Spring Boot 启动就绪 + 校验公网接口返回 401（鉴权与路由正常）
log "等待 ${BACKEND_CONTAINER} 启动完成（最多 45 秒）..."
if ! ssh -o BatchMode=yes "$DEPLOY_HOST" "
  set -euo pipefail
  for i in \$(seq 1 45); do
    if docker logs '${BACKEND_CONTAINER}' 2>&1 | grep -q 'Started CostSharingApplication'; then
      echo 'SPRING_STARTED'
      exit 0
    fi
    if ! docker ps --format '{{.Names}}' | grep -qx '${BACKEND_CONTAINER}'; then
      echo 'CONTAINER_EXITED' >&2
      docker logs --tail 40 '${BACKEND_CONTAINER}' 2>&1 >&2 || true
      exit 1
    fi
    sleep 1
  done
  echo 'STARTUP_TIMEOUT' >&2
  docker logs --tail 40 '${BACKEND_CONTAINER}' 2>&1 >&2 || true
  exit 1
"; then
  rollback_remote
  exit 1
fi

log "核验公网 HTTPS 接口可用性..."
HEALTH_OK=1
for url in "${HEALTH_URLS[@]}"; do
  code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 8 "$url" || echo '000')"
  log "  ${url} -> HTTP ${code}"
  if [ "$code" != "401" ] && [ "$code" != "200" ]; then
    HEALTH_OK=0
  fi
done

if [ "$HEALTH_OK" -ne 1 ]; then
  rollback_remote
  exit 1
fi

# 5. 发布成功后清理悬空旧镜像层，防止 40G 磁盘被旧镜像占满
log "清理生产服务器悬空 Docker 镜像..."
ssh -o BatchMode=yes "$DEPLOY_HOST" "
  set -euo pipefail
  docker image prune -f >/dev/null 2>&1 || true
  docker ps --format '{{.Names}}\t{{.Status}}'
  df -h / | tail -n 1
"

# 6. 可选：同步重建本地 Docker 后端
if [ "$SYNC_LOCAL" -eq 1 ]; then
  log "同步重建本地后端容器..."
  docker compose -f "${BACKEND_DIR}/docker-compose.yml" up -d --build --no-deps backend
fi

log "✅ 生产后端安全发布完成！"
