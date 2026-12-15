#!/usr/bin/env bash
# 停止 deploy/local/run-all.sh 启动的所有服务
#
# 注意：这里不用 `kill`，改用 taskkill。
# Git Bash 的 kill 对 Windows 原生进程不可靠（kill -0 一律报「进程不存在」，
# kill 也经常杀不掉 java.exe），taskkill 才能稳定终止。
# MSYS2_ARG_CONV_EXCL='*' 是为了让 /PID /F 这些参数不被 MSYS 当成路径转换掉。
set -u

LOGS="$(cd "$(dirname "$0")" && pwd)/logs"
# 项目自己用的端口：服务端口 + Netty 端口 + 网关端口
PORTS="8082 8083 8084 8085 8086 8091 9999 10010"

if [ ! -d "$LOGS" ]; then
  echo "没有找到 $LOGS，可能没启动过"
  exit 0
fi

for pidfile in "$LOGS"/*.pid; do
  [ -e "$pidfile" ] || continue
  name="$(basename "$pidfile" .pid)"
  pid="$(cat "$pidfile" 2>/dev/null)"
  if [ -z "$pid" ]; then
    echo "[$name] pid 文件为空，清理"
  elif MSYS2_ARG_CONV_EXCL='*' taskkill /PID "$pid" /F >/dev/null 2>&1; then
    echo "[$name] 已停止 pid=$pid"
  else
    echo "[$name] pid=$pid 没有响应（可能早就退出了）"
  fi
  rm -f "$pidfile"
done

# 兜底：按端口反查，把还占着端口的进程也结束掉。
# 只按 pid 文件杀会留下残留（进程异常退出后 pid 文件没更新，
# 或者服务是被别的方式启动的），结果就是端口一直被占、下次启动报「端口已被占用」。
sleep 2
for port in $PORTS; do
  owners="$(netstat -ano 2>/dev/null | grep LISTENING | grep ":$port " | awk '{print $5}' | sort -u)"
  for pid in $owners; do
    [ -z "$pid" ] && continue
    echo "端口 $port 仍被 pid=$pid 占用，强制结束"
    MSYS2_ARG_CONV_EXCL='*' taskkill /PID "$pid" /F >/dev/null 2>&1
  done
done

echo "全部停止。注意：Nacos 里的实例会在一段时间后自动摘除。"
