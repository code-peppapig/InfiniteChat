#!/usr/bin/env bash
# InfiniteChat 本地一键启动（Git Bash）
#
# 前置条件：
#   1. 中间件已启动：docker compose -f deploy/local/docker-compose.yml up -d
#   2. 每个模块的依赖 classpath 已生成，见 deploy/local/README.md「3.1 生成 classpath」
#   3. 密码已配置：deploy/local/.env + 各服务的 application-local.yml
#
# 说明：项目必须用 JDK 8 跑（jjwt 0.9.1 依赖 javax.xml.bind，JDK 9+ 会在签发 token 时失败）。
#      本机默认 java 可能是 21，所以脚本会自动找一个 JDK 8；
#      找不到就用 JAVA=... 手动指定，例如：
#        JAVA=/c/Program\ Files/Java/jdk1.8.0_xxx/bin/java bash deploy/local/run-all.sh

set -u

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
LOGS="$ROOT/deploy/local/logs"

# 自动探测 JDK 8：优先用 JAVA 环境变量，否则找常见安装位置，
# 再不行就退回 PATH 里的 java（此时要保证它本身就是 8）。
detect_java() {
  if [ -n "${JAVA:-}" ]; then
    echo "$JAVA"
    return
  fi
  # 常见的 JDK 8 安装位置（通配，避免写死某台机器的路径）
  local candidates
  candidates="$(ls -d /c/Users/*/.jdks/*8* /c/Users/*/.jdks/corretto-1.8* \
                      /c/Program\ Files/Java/jdk1.8* /c/Program\ Files/Eclipse\ Adoptium/*jdk*8* \
                      /c/Program\ Files/Zulu/*zulu8* 2>/dev/null | head -5)"
  local c
  for c in $candidates; do
    if [ -x "$c/bin/java" ]; then
      echo "$c/bin/java"
      return
    fi
  done
  command -v java 2>/dev/null || echo ""
}

JAVA="$(detect_java)"

# Maven 本地仓库：默认 ~/.m2/repository，可用 M2=... 覆盖
M2="${M2:-$HOME/.m2/repository}"

# 加载本地私有配置（deploy/local/.env），让密码等设置能透传给各个服务。
# 环境变量优先级高于这里，所以 CI / 生产环境直接注入环境变量即可。
if [ -f "$ROOT/deploy/local/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$ROOT/deploy/local/.env"
  set +a
fi

# 从 cmd 里直接调 bash.exe 时，MSYS 会把带中文的 Windows 路径（C:/Users/xxx/...）
# 转换失真：java 能起来，但依赖 jar 全找不到，报
#   NoClassDefFoundError: org/springframework/boot/SpringApplication
# 解决：java 先转成 Windows 路径，启动时用 MSYS2_ARG_CONV_EXCL 关掉参数路径转换。
# 在 Git Bash 窗口里跑时这两步基本是空操作，不影响原有行为。
if command -v cygpath >/dev/null 2>&1; then
  JAVA_WIN="$(cygpath -w "$JAVA" 2>/dev/null || echo "$JAVA")"
else
  JAVA_WIN="$JAVA"
fi

mkdir -p "$LOGS"

if [ -z "$JAVA" ] || [ ! -x "$JAVA" ]; then
  echo "找不到 java，请设置 JAVA 环境变量，例如："
  echo "  JAVA=/c/Program\\ Files/Java/jdk1.8.0_xxx/bin/java bash deploy/local/run-all.sh"
  exit 1
fi

# 版本必须是 8，否则 jjwt 签发 token 时会抛 NoClassDefFoundError: javax/xml/bind/DatatypeConverter
JAVA_VERSION="$("$JAVA" -version 2>&1 | head -1 | sed 's/.*version "\([^"]*\)".*/\1/')"
case "$JAVA_VERSION" in
  1.8*) ;;
  *)
    echo "⚠ 当前 java 版本是 $JAVA_VERSION，项目需要 JDK 8（jjwt 0.9.1 依赖 javax.xml.bind）"
    echo "  请用 JAVA=... 指定 JDK 8 的路径"
    ;;
esac

start() {
  local module="$1" main="$2" port="$3"

  local cpfile="$ROOT/$module/target/cp.txt"
  if [ ! -f "$cpfile" ]; then
    echo "[$module] 缺少 $cpfile，先执行 mvn dependency:build-classpath"
    return 1
  fi

  # 已经在跑就别重复启动。
  # 判断依据是「端口有没有在监听」，而不是 kill -0 ——
  # Git Bash 的 kill -0 对 Windows 原生进程一律返回「进程不存在」，
  # 用它判断会让「已在运行」永远不成立，每次都重复起一遍（端口冲突 + 进程堆积）。
  if netstat -ano 2>/dev/null | grep -q ":$port .*LISTENING"; then
    local running_pid
    running_pid="$(netstat -ano 2>/dev/null | grep LISTENING | grep ":$port " | awk '{print $5}' | head -1)"
    if [ -n "$running_pid" ]; then
      echo "$running_pid" > "$LOGS/$module.pid"
    fi
    echo "[$module] 端口 $port 已在监听（pid=${running_pid:-未知}），跳过"
    return 0
  fi

  # cp.txt 里是容器内的 /root/.m2 路径和 Linux 分隔符，转成 Windows 可用的形式
  local deps
  deps="$(sed "s#/root/.m2/repository#__M2__#g; s#:#;#g; s#__M2__#$M2#g" "$cpfile")"

  # 依赖路径不可用时给出明确提示，而不是让 java 抛一堆 ClassNotFound 看不出原因
  local firstjar="${deps%%;*}"
  if [ -z "$deps" ] || [ ! -f "$firstjar" ]; then
    echo "[$module] ⚠ 依赖路径不可用：${firstjar:-（空）}"
    echo "        请确认 $M2 存在；必要时重新生成 cp.txt（见 README 3.1）"
  fi

  cd "$ROOT" || return 1
  MSYS2_ARG_CONV_EXCL='*' nohup "$JAVA_WIN" -cp "$module/target/classes;$deps" "$main" --server.port="$port" \
    > "$LOGS/$module.log" 2>&1 &
  echo $! > "$LOGS/$module.pid"
  echo "[$module] 启动中 pid=$(cat "$LOGS/$module.pid") port=$port"
}

wait_port() {
  local port="$1" label="$2" waited=0
  while [ "$waited" -lt 90 ]; do
    if netstat -ano 2>/dev/null | grep -q ":$port .*LISTENING"; then
      # 端口起来了，把「真正持有这个端口的进程号」写回 pid 文件。
      # 原因：nohup ... & 里的 $! 在 Windows 上取到的是包装进程，
      # 跟真正的 java.exe 不是一个 pid，导致 stop-all.sh 按 pid 杀不掉服务。
      # 这里改成按端口反查，保证记下来的是能被杀掉的真实 pid。
      local owner
      owner="$(netstat -ano 2>/dev/null | grep LISTENING | grep ":$port " | awk '{print $5}' | head -1)"
      if [ -n "$owner" ]; then
        echo "$owner" > "$LOGS/$label.pid"
      fi
      echo "[$label] 端口 $port 已就绪（${waited}s）"
      return 0
    fi
    sleep 3
    waited=$((waited + 3))
  done
  echo "[$label] ⚠ 端口 $port 90 秒内未监听，看日志：$LOGS/$label.log"
  return 1
}

# 顺序：先把认证服务拉起来，其他服务依赖用户数据；网关最后起。
# 注意必须「起一个、等它就绪、再起下一个」——同时启动会让 Nacos gRPC 瞬时过载，
# 后起的服务会报 Client not connected, current status: STARTING 然后退出。
start AuthenticationService        com.itpeppapig.infinitechat.authenticationservice.AuthenticationServiceApplication          8082
wait_port 8082 AuthenticationService

start RealTimeCommunicationService com.itpeppapig.infinitechat.realtimecommunicationservice.RealTimeCommunicationServiceApplication 8083
wait_port 8083 RealTimeCommunicationService
wait_port 9999 RealTimeCommunicationService

start MessageingService            com.itpeppapig.infinitechat.messageingservice.MessageingServiceApplication              8091
wait_port 8091 MessageingService

start OfflineDataStoreService      com.itpeppapig.infinitechat.offlinedatastoreservice.OfflineDataStoreServiceApplication  8085
wait_port 8085 OfflineDataStoreService

start ContanctService              com.itpeppapig.infinitechat.contactservice.ContanctServiceApplication                   8084
wait_port 8084 ContanctService

start MomentService                com.itpeppapig.infinitechat.momentservice.MomentServiceApplication                        8086
wait_port 8086 MomentService

start GateWay                      com.itpeppapig.infinitechat.gateway.GateWayApplication                                    10010
wait_port 10010 GateWay

echo
echo "日志目录：$LOGS"
echo "前端：cd web-frontend && npm run dev  →  http://localhost:5173"
