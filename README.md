# InfiniteChat（千言）

一套从零搭建的即时通讯（IM）系统后端 + 浏览器版前端。

技术路线是 Java 微服务 + 消息中间件 + 长连接推送：
**Spring Cloud Alibaba / Nacos** 做服务注册与网关路由，**Netty** 做 WebSocket 长连接，
**Kafka** 做消息异步落库，**Redis** 存路由与在线状态，**MySQL** 存业务数据，
**MinIO** 存图片与头像。

---

## 1. 功能

| 模块 | 说明 |
|---|---|
| 账号 | 手机号 / 邮箱注册登录，JWT 签发，图形与短信验证码 |
| 单聊 | 会话列表、未读计数、消息历史、已读回执 |
| 群聊 | 建群、邀请成员、群公告、群内消息与 @ |
| 好友 | 好友申请 / 同意 / 拒绝、好友列表、黑名单 |
| 朋友圈 | 发动态、配图、点赞、评论 |
| 红包 | 发红包、抢红包、名额限制（Redis + Lua 原子扣减） |
| 离线消息 | Kafka 异步落库，重连后补拉历史（服务在 **8085**） |
| 文件 | MinIO 预签名直传，前后端都不落地文件 |
| 在线状态 | 心跳保活、Netty 节点注册与路由 |

---

## 2. 架构

```
                          ┌──────────────┐
   浏览器 (Vue3 + Vite) ──▶│   GateWay    │  10010
                          │  (Spring     │  统一入口 / 路由 / CORS
                          │  Cloud GW)   │
                          └──────┬───────┘
                                 │  lb:// 按服务名路由（Nacos 发现的实例）
        ┌────────────┬───────────┼───────────┬────────────┬────────────┐
        ▼            ▼           ▼           ▼            ▼            ▼
  Authentication  Contact     Messaging   RealTime      Moment     OfflineData
   Service        Service      Service     Comm. Service  Service     Store Service
   8082           8084         8091        8083+9999     8086        8085
        │            │           │            │            │            │
        │            │           │  发消息    │  Netty     │            │ 消费
        │            │           ▼            │  长连接     │            │ Kafka
        │            │     ┌──────────┐      │  推送      │            ▼
        │            │     │  Kafka   │──────┘            │       MySQL
        │            │     │thousands_│                   │      （离线消息）
        │            │     │ word_msg │                   │
        │            │     └──────────┘                   │
        └────────────┴────────────────────────────────────┘
                              │
                    MySQL / Redis / MinIO / Nacos
```

### 为什么这么拆

- **网关做唯一入口**：前端只认 10010，微服务直接对外暴露端口会让跨域、鉴权、
  服务发现全散落在各处。
- **消息落库与推送解耦**：写消息走 Kafka 异步落库（`OfflineDataStoreService` 消费），
  实时推送走 Netty。持久化链路是权威链路，推送失败也不丢消息，重连后补拉即可。
- **一个用户一个 Netty 节点**：Redis 里 `user:session:{userId}` → Netty 节点地址。
  Netty 节点自己注册到 Redis 集合 `netty:nodes`，消息服务用**一致性哈希**
  （MD5 + 100 虚拟节点）选节点，避免所有消息都压到一个实例。

---

## 3. 技术栈

| | |
|---|---|
| 语言 / 框架 | Java 8、Spring Boot 2.6、Spring Cloud Alibaba、MyBatis-Plus |
| 长连接 | Netty（WebSocket + 心跳 + 读空闲 5 分钟踢线） |
| 消息队列 | Kafka（会话内有序：`sessionId` 作为 Key） |
| 缓存 | Redis（路由、在线状态、红包名额、未读计数） |
| 数据库 | MySQL 8（建表脚本见 `deploy/local/init/01-schema.sql`） |
| 对象存储 | MinIO（预签名 URL 直传） |
| 注册中心 | Nacos |
| 网关 | Spring Cloud Gateway |
| 前端 | Vue 3 + Vite（浏览器版，无构建工具负担） |

---

## 4. 目录结构

```
.
├── AuthenticationService/          认证：注册 / 登录 / JWT / 邮件验证码
├── ContanctService/                联系人：好友 / 群 / 申请
├── MessageingService/              消息：发送 / 会话查询 / 红包
├── RealTimeCommunicationService/   长连接：Netty WebSocket / 推送 / 接收
├── MomentService/                  朋友圈
├── OfflineDataStoreService/        离线消息：消费 Kafka 落库 + 历史查询
├── GateWay/                        网关：路由 / 跨域
├── web-frontend/                   浏览器版前端（Vue 3 + Vite）
├── deploy/local/                   本地环境：compose / 建表 SQL / 启停脚本
├── Learn/                          学习路线与八股笔记
```

包名统一为 `com.itpeppapig.infinitechat.*`。

---

## 5. 本地跑起来

### 5.1 前置

- **JDK 8**（`jjwt 0.9.1` 依赖 `javax.xml.bind`，JDK 9+ 运行时会抛 `NoClassDefFoundError`）
- Maven 3.6+、Docker（跑中间件）

### 5.2 配置密码

**仓库里不含任何真实凭据。** 密码分两处配置：

```bash
# ① 中间件密码（docker compose 读同目录的 .env）
cp deploy/local/.env.example deploy/local/.env

# ② 应用密码（每个服务一份，Spring Boot 自动加载）
for m in AuthenticationService ContanctService MessageingService \
         RealTimeCommunicationService MomentService OfflineDataStoreService; do
  cp "$m/src/main/resources/application-local.yml.example" \
     "$m/src/main/resources/application-local.yml"
done
```

两边填同一套密码。也可以完全用环境变量注入（优先级最高，CI / 生产用这个）：

| 环境变量 | 含义 |
|---|---|
| `MYSQL_USERNAME` / `MYSQL_PASSWORD` | MySQL 账号密码 |
| `REDIS_PASSWORD` | Redis 密码 |
| `MINIO_URL` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | MinIO 地址与账号 |
| `NETTY_PUBLIC_URL` | 下发给前端的 WebSocket 地址（真机调试填局域网 IP） |
| `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | 发件邮箱与 SMTP 授权码 |
| `JWT_SECRET_KEY` | JWT 签名密钥，**两个服务必须一致** |
| `GROUP_AVATAR_URL` / `IMAGE_BASE_URL` | 头像 / 图片基地址 |
| `ALIYUN_SMS_ACCESS_KEY_ID` / `ALIYUN_SMS_ACCESS_KEY_SECRET` | 阿里云短信（可选） |

> `JWT_SECRET_KEY` 要 Base64 编码的 64 字节密钥（HS512 长度要求），
> 且 AuthenticationService 与 RealTimeCommunicationService 必须完全一致，
> 否则 Netty 校验 token 必然失败。

### 5.3 启动中间件

```bash
docker compose -f deploy/local/docker-compose.yml up -d
```

中间件：MySQL `33061`、Redis `59001`、Nacos `8848`、Kafka `19092`、MinIO `9100`（控制台 `9101`）。
首次启动 MySQL 会自动执行 `deploy/local/init/01-schema.sql` 建库建表。

### 5.4 启动服务

先各自生成依赖 classpath（只需一次，pom 变了再跑）：

```bash
docker run --rm -v "$PWD:/src" -v "$HOME/.m2/repository:/root/.m2/repository" \
  -w /src maven:3.9-eclipse-temurin-8 mvn -B -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt
```

然后二选一：

```bash
# A. 一键脚本（推荐）
bash deploy/local/run-all.sh    # 起 7 个服务，日志在 deploy/local/logs/
bash deploy/local/stop-all.sh   # 全停
```

```bash
# B. IDEA 里逐个 Run
```

启动顺序有讲究：**AuthenticationService 第一个**（其它服务要拿用户数据），
**GateWay 最后**（它靠 Nacos 找下游）。

| 服务 | 端口 |
|---|---|
| AuthenticationService | 8082 |
| RealTimeCommunicationService | 8083（+ Netty 9999） |
| ContanctService | 8084 |
| OfflineDataStoreService | **8085** |
| MomentService | 8086 |
| MessageingService | **8091** |
| GateWay | 10010 |

### 5.5 启动前端

```bash
cd web-frontend
npm install
npm run dev      # http://localhost:5173
```

开发期 `/api` 由 Vite 代理到网关 `10010`（见 `web-frontend/vite.config.js`）。

### 5.6 测试账号

| 账号 | 密码 | 昵称 |
|---|---|---|
| 13800000002 | 123456 | 笨笨的小猪 |
| 13800000003 | 123456 | 小羊 |
| 13800000004 | 123456 | 阿黄 |

---

## 6. 值得一看的实现

- **消息可靠链路**：Kafka 异步落库 + Netty 实时推送，两条路分离，
  推送失败不丢消息，重连后走 `/api/v1/offline/message` 补拉（**8085**）。
- **红包名额**：Redis + Lua 脚本原子扣减，避免超发；
  业务失败时手动 `INCR` 归还名额（Lua 扣减不在数据库事务里）。
- **一致性哈希选节点**：`MessageingService/util/ConsistentHash.java`
  （MD5 + 100 虚拟节点），避免单点压力。
- **幂等**：Kafka 至少一次语义，消费端按 `messageId` 去重。
- **JWT 校验**：Netty 侧独立校验 token 签名，与认证服务共用同一密钥。
- **多端在线**：同一账号可以同时在多个标签页保持长连接。

工程细节与踩过的坑，见 [`deploy/local/README.md`](deploy/local/README.md)（40+ 条）。

---

## 7. 已知限制

- ACK 报文的接收入口有了，但**送达状态更新、超时重发、待确认记录管理**还没闭环。
- 会话内严格递增的 `sequence`、客户端缺口补拉**未实现**。
- Redis 路由的 **TTL 与条件删除**未实现（节点宕机可能残留旧 IP，
  但用户重连会覆盖）。
- Kafka 发送失败**只记日志**，没有完整补偿（可用 Outbox 方案改进）。
- 群头像等少数资源地址依赖 MinIO 桶里已有对应文件。

---

## 8. 相关文档

| 文档 | 内容 |
|---|---|
| [`deploy/local/README.md`](deploy/local/README.md) | 本地环境搭建、启停、**代码里已修正的坑清单** |
| [`InfiniteChat项目解析与面试文档.md`](InfiniteChat项目解析与面试文档.md) | 消息可靠性等 6 个面试深挖问题 |
| [`Learn/`](Learn/) | 30/50/60 天学习路线与八股笔记 |
| [`web-frontend/README.md`](web-frontend/README.md) | 前端结构与浏览器版相对原 uni-app 版的变化 |

---

## 9. 说明

- 本仓库是**学习 / 作品展示**用途，代码可自由阅读参考。
- 仓库中**不含任何真实凭据**：所有密码、密钥、AccessKey 都在
  `application-local.yml` / `.env` / 环境变量里，模板以 `.example` 形式提供。
- 上线前请务必替换 `JWT_SECRET_KEY`、数据库密码等，并关闭不需要的对外端口。
