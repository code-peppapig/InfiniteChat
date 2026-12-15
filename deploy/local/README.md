# InfiniteChat 本地启动说明

## 1. 前置环境

| 组件 | 要求 | 说明 |
|---|---|---|
| JDK | **8** | 项目 `java.version=1.8`、Spring Boot 2.6.13。本机默认 Java 21 无法编译/运行 |
| Maven | 3.6+ | 本机 `mvn` 已损坏（classworlds 缺失），建议用 IDEA 内置 Maven |
| Docker | 任意较新版本 | 用于跑中间件 |

> 本机其实已有 JDK 8：`C:\Users\野猪佩奇\.jdks\corretto-1.8.0_492`（IDEA 下载的），
> 启动参数填这个路径即可。
>
> 用 JDK 17 也能编译，但 `jjwt 0.9.1` 依赖 `javax.xml.bind`，JDK 9+ 运行时会在签发 JWT 时抛
> `NoClassDefFoundError`，除非额外引入 `jaxb-api`。**最省事的是 JDK 8。**

## 2. 配置密码

仓库里**不含任何真实凭据**。密码分两处配置，缺一不可：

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

把两边填成同一套密码。也可以完全用环境变量注入（优先级最高，
CI / 生产环境就用这个，不需要这两个文件）：

| 环境变量 | 含义 |
|---|---|
| `MYSQL_USERNAME` / `MYSQL_PASSWORD` | MySQL 账号密码 |
| `REDIS_PASSWORD` | Redis 密码 |
| `MINIO_URL` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | MinIO 地址与账号 |
| `NETTY_PUBLIC_URL` | 下发给前端的 WebSocket 地址 |
| `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | 邮箱验证码的发件账号与 SMTP 授权码 |
| `JWT_SECRET_KEY` | JWT 签名密钥（**两个服务必须一致**，见下） |
| `GROUP_AVATAR_URL` / `IMAGE_BASE_URL` | 头像 / 图片的基地址 |

> `JWT_SECRET_KEY` 必须是 Base64 编码的 64 字节密钥（HS512 的长度要求），
> 且 **AuthenticationService 与 RealTimeCommunicationService 必须完全一致**，
> 否则 Netty 校验 token 必然失败。两个服务都从同一个环境变量读，
> 不设置时各自回落到同一个公开的占位密钥（仅够本地开发用）。

## 3. 启动中间件

```bash
docker compose -f deploy/local/docker-compose.yml up -d
```

首次启动 MySQL 会自动执行 `init/01-schema.sql` 建库建表，
MinIO 初始化容器会创建 `infinite-chat`、`infinitec-chat` 两个桶并设为公开读。

| 中间件 | 地址 | 账号 |
|---|---|---|
| MySQL | `localhost:33061` / 库 `InfiniteChat` | root / 见 `deploy/local/.env` |
| Redis | `localhost:59001` | 密码见 `deploy/local/.env` |
| Nacos | `localhost:8848`（gRPC 9848） | 无鉴权 |
| Kafka | `localhost:19092` | 无 |
| MinIO | `localhost:9100`（控制台 9101） | 见 `deploy/local/.env` |

> 端口刻意避开了本机已占用的 3306 / 6379 / 9000 / 9001 / 49152。

## 4. 启动顺序

两条路选一条：

**A. 一键脚本（推荐，不依赖 IDEA）**

```bash
# 先生成每个模块的依赖 classpath（只需一次，pom 变了再跑）
# mvn must 用 JDK 8，本机 mvn 坏了就用容器：
docker run --rm -v "$PWD:/src" -v "$HOME/.m2/repository:/root/.m2/repository" \
  -w /src maven:3.9-eclipse-temurin-8 mvn -B -q dependency:build-classpath -Dmdep.outputFile=target/cp.txt

bash deploy/local/run-all.sh    # 启动 7 个服务，日志在 deploy/local/logs/
bash deploy/local/stop-all.sh   # 全部停止
```

**B. IDEA 里逐个 Run**（所有模块的包名已统一为 `com.itpeppapig.infinitechat`）

1. 中间件就绪（`docker compose ps` 全 healthy，Nacos 控制台能打开）
2. **AuthenticationService**（8082）—— 其他服务要拿用户数据
3. RealTimeCommunicationService（8083 + Netty 9999）
4. MessageingService（8091，本机 8081 被其它项目占用）
5. OfflineDataStoreService（8085）
6. ContanctService（8084）
7. MomentService（8086）
8. **GateWay**（10010）—— 最后起，它靠 Nacos 找下游

所有服务注册到 Nacos 后才可访问网关。

## 5. 验证

```bash
# Nacos 服务列表（能看到 7 个业务服务 + NettyService）
curl "http://localhost:8848/nacos/v1/ns/service/list?pageNo=1&pageSize=20"

# 1) 发验证码（本地不接短信通道，验证码直接放在 data 里，同时打进日志）
curl -X POST http://localhost:10010/api/v1/user/noToken/sms \
  -H "Content-Type: application/json" -d '{"phone":"13800000002"}'

# 2) 注册（code 用上一步返回的）
curl -X POST http://localhost:10010/api/v1/user/noToken/register \
  -H "Content-Type: application/json" \
  -d '{"phone":"13800000002","password":"123456","code":"123456"}'

# 3) 登录，返回 token 和 nettyUrl（前端就拿 nettyUrl 建 WebSocket）
curl -X POST http://localhost:10010/api/v1/user/noToken/loginPwd \
  -H "Content-Type: application/json" \
  -d '{"phone":"13800000002","password":"123456"}'
```

## 6. 代码里已修正的坑（本次改动）

1. **7 个模块的 `spring-boot-maven-plugin` 都配了 `<skip>true</skip>`** → `repackage` 被跳过，
   打出来的 jar 没有 `Main-Class`，`java -jar` 直接报「没有主清单属性」，Dockerfile 里的启动命令也必然失败。
   已全部改为 `<skip>false</skip>`，现在可以正常打包出可执行 fat jar。
2. **MomentService 编译不过**：`service/UserService.java` 多导入了不存在的
   `com.itpeppapig.infinitechat.momentservice.model.entity.User`，已删除。
3. **GateWay 依赖 spring-webmvc** → 与 WebFlux 冲突，启动直接报
   `Spring MVC found on classpath, which is incompatible with Spring Cloud Gateway`。已移除该依赖。
4. **MessageingService 端口写错**：`spring.server.port: 8081` 是无效层级，实际会起在 8080。已改为顶层 `server.port`。
5. **网关路由服务名不匹配**：`lb://OfflineDataStore` 改成 `lb://OfflineDataStoreService`（注册名）。
6. **Redis 连接硬编码**在 `AuthenticationService/RedisConfig` 与 `MessageingService/RedisConfig` 里，已改为读 `application.yml`。
7. **MinIO 地址硬编码**在 `MomentService/constants/ConfigEnum`，已改为 `localhost:9100`。
8. 补齐缺失的 `AuthenticationService/Dockerfile`，修正 `docker-compose.service.yml` 里拼错的构建目录
   （`MessagingService` → `MessageingService`，`OfflineDataStore` → `OfflineDataStoreService`）。
9. Nacos 用 **v2.3.2**：2.2.3 的内嵌 Derby 在容器里会报 `load derby-schema.sql error / Login timeout exceeded`。

### 前端接入后补的修复（2026-12-03 下午）

10. **JWT 签发必失败**：`AuthenticationService/JwtUtil.generate` 用 `ES512` + 字符串密钥，jjwt 直接抛
    `Base64-encoded key bytes may only be specified for HMAC signatures`。改成 `HS512` + 64 字节 base64 密钥；
    `RealTimeCommunicationService/ConfigEnum` 的 `TOKEN_SECRET_KEY` 同步成同一个（原来两边是 `peppa` / `goat`，根本对不上）。
11. **登录响应缺字段**：补 `nickname`、`username`、`nettyUrl`。
    ⚠️ 字段不能直接命名为 `username`（与 `userName` 只差大小写，Lombok 判定冲突、不生成 setter），
    用 `userAccount` + `@JsonProperty("username")`。
12. **前端走的 `/noToken/*` 路径后端不存在**：`UserController` 增加别名 `/noToken/loginPwd`、`/noToken/register`、
    `/noToken/loginCode`、`/noToken/sms`、`/logout`、`/uploadUrl`。
13. **验证码没落 Redis**：`CommonServiceImpl.sendMail` 只发邮件不写 Redis，注册永远 `CODE_ERROR`；
    新增 `sendSmsCode(phone)`（写 `register:code:{phone}`，5 分钟，并打日志），`sendMail` 也补上写 Redis。
14. **验证码登录只认 email**：`LoginCodeRequest` 增加 `phone`，`loginCode()` 支持手机号查询。
15. **Netty 端口 9000 被占用**（本机 MinIO 用了 9000）：改 `netty.port: 9999`，`docker-compose.service.yml` 同步。
16. **MomentService 循环依赖**：`MomentServiceImpl` ↔ `MomentLikeServiceImpl` 字段注入成环，
    Boot 2.6 默认禁止 → 加 `spring.main.allow-circular-references: true`。
17. **Netty 的 switch 漏写 break**：`MessageInboundHandler.channelRead0` 里每个 case 都没有 break，
    收到心跳会一路 fall-through 到 default 抛 `MessageTypeException`，把连接直接踢掉
    （表现为「刚连上就显示未连接」）。已补 break，未知类型改成只记日志。
18. **补齐朋友圈查询接口**（原来只有发布/点赞/评论，没有列表）：
    `GET /api/v1/moment/list/{userId}`（好友动态流）、
    `GET /api/v1/moment/list/self/{userId}`（我的动态）、
    `GET /api/v1/moment/offline/notice/{userId}`（离线期间收到的点赞/评论通知）。
    新增 `data/listMoment/*`（MomentListRequest / MomentListResponse / MomentVO / MomentUserVO /
    MomentCommentVO / MomentNoticeVO），列表会带上作者、点赞列表、评论列表和 `myLikeId`。
19. **通讯录列表接口**：`GET /api/v1/contact/{userUuid}/friend`（原来只有好友详情）。
    用 mybatis-plus-join 连 `user` 表，`FriendMapper` 改成继承 `MPJBaseMapper` 才能用 `selectJoinList`。
20. **余额接口**：`GET /api/v1/contact/balance/{userId}`（前端一直在调，后端没有）。
    在 ContanctService 新增 `UserBalance` / `UserBalanceMapper`，没有记录时返回 0；
    红包扣减仍由 MessageingService 负责（同一张 `user_balance` 表）。
21. **推送接口 500**：`ReceiveMessageResponse` 是空类，Jackson 序列化报
    `No serializer found ... no properties discovered`，导致 `/api/v1/message/user` 返回 500
    （消息其实已推给客户端，但调用方当成失败）。已补 `pushedCount` / `success` 两个字段。
22. **红包消息推不到对方（消息静默丢失）**：`NettyMessageService.sendMessageToUser` 的 switch
    只写了 `TEXT_MESSAGE` / `PICTURE_MESSAGE` 两个分支，红包（type=5）落进去没有任何分支命中，
    方法直接结束 —— 不抛异常、不推数据，接口照样返回 200。表现就是「文字能收到，红包永远收不到」。
    修复：补 `RED_PACKET_MESSAGE` 分支（新增 `RedPacketMessage` / `RedPacketMessageBody` 模型），
    文件/视频/表情用通用 `Message` 兜底透传；`pushedCount` 改为真实统计下发连接数，
    MessageingService 侧解析该字段，为 0 时打 WARN（以前完全静默）。
23. **刷新页面后路由被误删**：`MessageInboundHandler.offline()` 原来**无条件**删除
    `ChannelManager` 里该 userUuid 的映射和 Redis 里的在线登记。刷新页面时新连接会先覆盖映射，
    旧连接的 `channelInactive` 随后触发，把**新连接**的路由一起删掉，于是「人明明在线，
    推送却返回 0 个连接」，后续消息全部丢失直到再次刷新。修复：只有映射仍指向当前 channel 时才清理。
24. **登录注册支持手机号 / 邮箱**：原来注册只认手机号、密码登录也只查 `phone`，
    邮件验证码接口（`/common/getCode`）没在用户端暴露，且 `SendMailUtil` 把发件邮箱和
    授权码硬编码成原作者账号。现在：
    - `POST /api/v1/user/noToken/email` 发邮箱验证码（真发信，验证码不返回给前端）
    - `GET /api/v1/user/noToken/mailEnabled` 返回邮件通道是否可用
    - `register` / `loginPwd` / `loginCode` 都接受 `phone` 或 `email`，二选一
    - SMTP 走 `application.yml` 的 `mail.*`（host/port/ssl/username/password），
      未配置时明确报错而不是静默失败
    - 验证码发送加了 **60 秒/账号** 频控（Redis 键 `register:code:limit:`）。
      实测网关会对同一请求重试一次，一次点击投递两封邮件，而 Redis 只保留最后一个验证码，
      用户拿第一封的码去注册必然失败。限流用 `setIfAbsent` 实现，并发下也只放行一个
    - 实测通过：真实投递到 QQ 邮箱 → 用邮件里的验证码注册 → 邮箱密码登录，全链路 OK
25. **用户资料接口**：`GET /api/v1/user/info`（从 Authorization 解析 userId），
    返回昵称/头像/手机号/邮箱，以及 `account`（手机号优先，否则邮箱）。
    「我的」页用它展示当前账号；老用户 localStorage 里没有该字段时，
    前端进页面会自动补拉一次（`loadUserInfo`）

26. **红包可以反复「领取」（前端状态问题）**：后端 `receiveRedPacket` 本来就做了幂等——
    已领过不会再加钱，只是把原金额返回；但前端把「已领取」只记在消息对象的 `m.received` 上，
    既没持久化也没向后端核实，刷新/重进会话后标记丢失，于是每次都能点「开」，
    弹窗还写着「已存入余额」，看着像又领了一次。
    修复：
    - `GET /api/v1/chat/redPacket/{id}?userId=` 新增返回 `myReceived` / `myReceivedAmount`，
      领取记录 `RedPacketUser` 也补了 `userId`
    - 前端打开红包时先查真实状态再渲染：已领 → 显示金额 +「你已领取过」；
      领完/过期 → 对应提示；自己发的 → 显示领取进度（x/y 个）
    - 领取成功后把 `received` 写回会话并持久化，下次进来不再重复查询
27. **不能领取自己发出的红包**：原来只在界面上挡（自己不显示「开」按钮），
    直接调接口仍可领。现在 `receiveRedPacket` 先校验 `senderId`，并把「已过期/已领完」的
    状态校验提前到扣减 Redis 名额之前（Lua 扣减不在数据库事务里，回滚不掉）。
28. **消息服务补了全局异常处理**：原来业务异常（如上面的「不能领自己的红包」）直接冒成
    500 + 网关默认错误页，前端只能显示「HTTP 500」。现在返回 `{code, msg}` 结构。

29. **加好友返回「响应不是 JSON」**：`AddFriendResponse` 是个空类（没有任何字段），
    Jackson 序列化时抛 `No serializer found for class ... no properties discovered`。
    更麻烦的是异常发生在响应**已经开始写**之后——已经输出了 `{"code":200,"msg":null,"data"}`，
    异常处理器又追加了一段 `{"code":500,...}`，前端拿到两个 JSON 拼接的串，`JSON.parse` 直接失败。
    修复：
    - 6 个服务的 `application.yml` 统一加 `spring.jackson.serialization.fail-on-empty-beans: false`，
      空 DTO 会序列化成 `{}` 而不是抛异常（同一类问题以后不会再炸）
    - `AddFriendResponse` 补 `duplicated` / `message`，重复申请时前端提示「已发送过好友申请」
    注意：**报错时申请其实已经入库了**（业务逻辑先执行完，序列化才失败），
    用户以为没成功会反复点，实际只会有一条记录。

30. **「新的朋友」永远不显示（好友申请列表接口 500）**：前端 `api.applyList` 把分页参数写成
    `pagesize=200`（全小写），而 `ApplyListRequest` 字段是 `pageSize`，Spring 绑定不到 →
    `pageSize` 取默认值 0 → MyBatis-Plus 分页查出 0 条记录、但 total 仍是 1 →
    接着用空的 userId 集合查用户，生成 `WHERE (user_id IN ())` → MySQL 语法错误 → 接口 500。
    前端 `refreshAll` 对申请列表用了 `.catch(() => ({ data: [] }))` 兜底，
    所以界面**静默地什么都不显示**，很难发现。
    修复：前端参数名改成 `pageSize`；`getUserInfo` 增加空集合判断直接返回空 Map。

31. **点「同意」好友申请报 HV000030**：`ModifyApplyRequest.receiveUserUuids` 是 `List<Long>`，
    却加了 `@Length`（只适用于 String），Hibernate Validator 直接抛
    `No validator could be found for constraint 'Length' validating type 'List<Long>'`。
    改成 `@Size(min=1,max=100)`。
32. **同意申请还有两个连带问题**：
    - 前端用 JSON body 传 `receiveUserUuids`，后端是 `@ModelAttribute`（表单绑定）不解析 body，
      字段恒为 null → 校验失败。前端改为把数组放进 query（逗号分隔）。
    - `handleAcceptStatus` 的更新条件方向写反了（`user_id=我 / target_id=对方`），
      一条都更新不到：好友关系建好了，但申请状态仍是「待处理」，列表里那条一直挂着。
      已改成 `target_id=我 / user_id=对方 / status=未处理`。
33. **校验错误提示太原始**：`@ModelAttribute` 抛的是 `BindException`，
    而 `GlobalExceptionHandler` 只处理了 `MethodArgumentNotValidException`，
    于是落到 Throwable 兜底，把 `Field error in object ... rejected value [null]` 整段弹给用户。
    已补 `BindException` 处理器，统一返回「接收者列表不能为空」这类可读文案。

34. **换网络后「一直连接中」、消息收不到**：`netty.public-url` / `minio.url` 里写的是固定网卡 IP
    （写死某个 IP 时的问题），换 WiFi/热点后 IP 变了（如 192.168.43.32），前端仍去连旧地址：
    既没有 onopen 也没有 onclose，`wsStatus` 永远停在 connecting，界面显示「连接中」。
    排查技巧：看 RTC 日志有没有新连接记录——如果完全静默，说明请求根本没到服务端，先怀疑地址。
    修复：
    - 前端 `resolveNettyUrl()`：以 `location.hostname` 为准拼地址，只沿用后端给的端口/路径，
      以后换网络不用改配置（这是根治，浏览器访问哪个 host 就连哪个）
    - `application.yml` 的 `netty.public-url` / `minio.url` 更新为当前 IP（影响 uni-app 真机和其他客户端）
    - 库里的 `user.avatar` 是绝对地址，换 IP 后要批量替换：
      `UPDATE user SET avatar=REPLACE(avatar,'旧IP','新IP') WHERE avatar LIKE '%旧IP%';`
      （MinIO 该 bucket 是公开读路径，改 host 不会影响签名）

35. **群聊消息一条都推不出去**：`MessageServiceImpl.sendGroupMessage` 里
    `addHeader("Authorization", token)`，而 token 传的是「发送者的 netty 地址」，
    群聊场景取不到这个值（群消息没有单一接收者）→ 为 null → OkHttp 对 null 的 header value
    直接抛 NPE。这行又写在 try 外面，异常被线程池的 Future 吞掉，**日志里毫无痕迹**。
    表现：群建好了、消息入库了，但其他成员收不到、会话列表里也看不到这个群。
    修复：去掉无用的 Authorization 头（RTC 接收接口并不校验它），把 Request 构建移进 try，
    异常带上堆栈打印。
36. **排查提醒：雪花 ID 不能走 Number()**：`sessionId` 之类 18 位 ID 超过 JS 安全整数范围
    （2^53-1），一旦 `Number()` 就会变成 …654000 这种错误值，后端会报「发送者不在群聊内」
    （其实是查不到成员）。前端 `sendMessage` 已统一用 String 传，curl/脚本里也要注意。

37. **群聊里每条消息都显示同一个名字（群名）**：前端消息模板写的是
    `{{ activeConv.peer.userName }}`，群聊时这个值是群名，所以不管谁发的都显示群名；
    消息头像也取了 `peer.avatar`（群头像），所有人的头像都一样。
    修复：WS 收到消息时把 `senderId/senderName/senderAvatar` 存进消息对象，
    渲染时用 `msgName(m)` / `msgAvatar(m)`；群聊的 `peer.avatar` 不再塞发送者头像。
    历史消息没有 senderName（老逻辑没存）时显示「群成员」，不回退成群名。
38. **群头像**：原先 `DEFAULT_SESSION_AVATAR` 写死的是原作者服务器地址，本地必然 404。
    现在三个服务统一读 `GROUP_AVATAR_URL`（默认指向本地 MinIO 的公开桶），可用环境变量覆盖。
    前端对 `sessionType===2` 的会话统一显示「群」字头像（`peerInitial` / `peerAvatarStyle`）。
39. **`pushMessage` 没有去重**：同一条消息被重复推送（补推/重连补发）会追加成两条，
    已按 `msg.id` 做 upsert（存在则 `Object.assign` 更新字段）。

40. **新账号领红包报「用户余额信息不存在」**：`user_balance` 只有历史账号有记录，
    邮箱/手机号新注册的账号表里没有行，`adjustUserBalance` 直接抛异常。
    而且这个异常还引出了更糟的连锁反应（见 41）。修复分三层：
    - 注册时就插入一条 0 余额（`AuthenticationService` 新增 `UserBalance` / `UserBalanceMapper`）
    - 领取时兜底：`UPDATE balance = balance + ?` 影响 0 行就 insert，并发冲突则退化成自增
    - 发红包时 `getUserBalance` 没记录也补建，提示变成「余额不足」而不是「余额不存在」
41. **红包名额被失败的领取永久吃掉**：`grabRedPacket` 用 Redis Lua 的 `decr` 抢名额，
    但这次扣减**不在数据库事务里**。上面 40 的异常让事务回滚了，Redis 的名额却回不去——
    失败几次就把名额扣光，之后 Redis 返回 CLAIMED（界面「已领完」），数据库里却还剩 N 个没人领。
    修复：`receiveRedPacket` 在 decr 之后的所有失败路径（异常、状态校验不过）都调用
    `restoreRedPacketQuota()` 把名额 `INCR` 回去；Lua 返回 0（key 丢失）时直接拒绝，避免超发。
    已经被吃掉的存量数据可以用 `redis-cli SET red_packet:count:<id> <remaining_count>` 手工校准。

42. **离线消息（Kafka 异步落库）已补全**：`GET /api/v1/offline/message`（服务在 **8085**，不是 8086）
    现在能正常返回会话 + 消息列表。改动如下：
    - `OfflineMessageRequest.userId` 的 `@NotEmpty` 改成 `@NotNull`（前者只支持字符串/集合，
      用在 Long 上会抛 HV000030，接口一调就 500）
    - 消费端按 `message_id` 幂等去重（Kafka 至少一次语义，重投会插重复消息），
      body 判空，异常在消费者里兜住不再外抛（外抛会被 Kafka 无限重试、把分区卡住）
    - `MessageServiceImpl.resolveRealSessionId()`：**单聊时前端只传 sessionId=0**，
      发送侧定位（或补建）双方的单聊会话，把真实 sessionId **只写进 Kafka 消息**。
      request / appMessage / 接口响应都不动 —— 前端完全无感（响应里的 sessionId 仍是 0）
    - 解析失败一律吞掉并退回 0，绝不阻断消息发送
    - 存量：给缺失共同会话的好友对补建了 session + 双方 user_session
    - **历史单聊消息（session_id=0）无法回填**：Kafka 消息体里只有 sendUserId 没有接收者，
      数据库也没有 receive_user_id 列，无法判断这些消息当初是发给谁的。只能从修复之后的消息开始可用。
    前端目前仍未接入该接口（会话/消息都在 localStorage），接入是独立的一步。

43. **前端已接入离线消息同步**：`store.syncOfflineMessages()` 在 `restore()`（打开网页恢复登录态）
    和 `applyLogin()`（登录成功）后各调一次，拉取服务端落库的历史消息合并进本地会话。
    - 合并只做「补充」：按 messageId 去重，本地已有的消息不覆盖不重复；
      本地没有的会话会新建（群聊用 sessionId 作 key，单聊用对端 userId，与实时消息的 key 一致）
    - 同步时间点存在 localStorage 的 `ic_last_sync`，下次从该时间往前推 10 分钟开始拉（容忍时间边界误差）
    - 拉取失败静默忽略，不影响正常使用
    - 后端 `OfflineMessage` 补了 `peerUserId/peerUserName/peerUserAvatar`（单聊对端信息），
      否则前端没法把单聊会话对应到具体联系人
    - 后端还修了：时间格式非法不再 500（按全部历史处理）；
      `red_packet`/`user` 是 leftJoin 出来的，补了判空，避免一条脏数据让整个接口 NPE
    - 脚本 `scripts/shot-offline.mjs`（全新浏览器拉回历史）、`scripts/shot-sync-idem.mjs`（幂等性）

44. **头像变成灰色底色**：头像/配图地址在库里是绝对地址（`http://<本机IP>:9100/...`），
    换网络后本机 IP 变了（比如 192.168.43.32 → 192.168.1.7 → 又变回来），
    旧地址不再是本机，图片加载不出来，div 只剩浅灰背景。
    **根治做法（已做）**：前端 `store.fixAssetUrl()` 把 `:9100` 的地址改写成
    `location.hostname`（当前访问的主机名），换网络不用改数据也不用改配置。
    已接入：`MainView.avatarStyle`（全部头像）、`MomentsView.avatarStyle` + 朋友圈配图/封面。
    验证方式：把库里的 avatar 故意改成失效的旧 IP，前端仍能正常显示。
    注意：库里和 `application.yml` 的 IP 仍需保持当前值（给 uni-app 等其他客户端用）。

45. **登录了却一直显示「未连接」**：token 有效期只有 24 小时。过期后 localStorage 里还有用户信息，
    界面显示「已登录」，但 WebSocket 鉴权一直抛 `ExpiredJwtException`，状态永远是「未连接」，
    RTC 日志里全是 JWT expired，而且前端会一直重试（8 次指数退避）。
    已修：`store.isTokenExpired(token)` 解 JWT 中段的 exp 判断是否过期（不需要验签）；
    `restore()` 和 `connectWs()` 里发现过期就 `clearSession()` 清登录态 + 提示「登录已过期，请重新登录」，
    不再盲目重连；HTTP 请求遇到后端 `40101`（签名验证失败）时统一走 `handleAuthExpired()`。
    token 有效期已从 24 小时延长到 **7 天**（`AuthenticationService` 的 `TimeOutEnum.JWT_TIME_OUT`）。
    注意 RTC 的 `TimeOutEnum.JWT_TIME_OUT` 只用于签发，校验时按 token 自带的 exp，不用改。

46. **群红包领取者列表**：后端其实早就实现了（`RedPacketResponse.list` + `myReceived`），
    只是前端弹窗没用上。这次补齐了前端：
    - `MainView` 红包弹窗新增「领取详情」区：每行 = 头像 + 昵称 + 领取金额，
      标题右侧显示「已领/总数」，没人领时显示「还没有人领取」，加载中显示「加载中…」
    - 弹窗头部的发送者改成后端返回的 `senderName`/`senderAvatar`——
      原来群聊里显示的是**群名**，不是发红包的那个人
    - 后端 `RedPacketReceiveMapper.selectByRedPacketId` 加 `ORDER BY red_packet_receive_id DESC`，
      最后领取的排最前面（和微信一致）
    - `api.getRedPacket` / `store.getRedPacketDetail` 支持 pageNum/pageSize 分页

47. **群红包改成拼手气 + 发送者自己也能领**：
    - 后端**早就实现了**随机分配（`calculateRandomRedPacket`，二倍均值法，
      金额落在 [0.01, 剩余/剩余份数*2] 区间），问题是前端一直传 `redPacketType: 1`（普通红包=均分）。
      现在前端群聊发红包用 `redPacketType: 2`（拼手气），单聊仍用 1（只有一份，无差别）。
    - 去掉了 `receiveRedPacket` 里「不能领取自己发出的红包」的拦截，发送者也能领自己那份；
      金额和其他人一样随机。发送者领到的钱会原路退回自己的余额，净损失 = 总额 - 自己那份
    - 前端弹窗相应调整：自己发的红包如果还有剩余且自己没领过，显示「开」按钮而不是「等待对方领取」；
      「已领完/过期」的判断提到「自己发的」分支之前

48. **点开红包显示「红包不存在」**：客户端把消息缓存在 localStorage 里，
    服务端的数据被清理过（比如测试数据被删）后，本地那条消息还在，点开就查不到红包了。
    已做两层自愈：
    - 点开时发现红包没了 → 提示「该红包已被清理」+ 把本地这条消息删掉（`openPacket` 的 catch）
    - 页面加载时批量对账：`store.cleanupGoneRedPackets()` 最多查最近 20 条红包消息，
      服务端没有的直接移除，顺便把「我已领取」的标记同步上（`restore()` / `applyLogin()` 里调用）
    - 判断函数 `store.isRedPacketGone(e)`（匹配「红包不存在」「红包已被清理」）
    **注意**：以后清理测试数据时，客户端本地缓存不会跟着清，
    这套自愈就是为此兜底的；删除服务端数据前要想清楚会不会影响别人正在看的页面。

## 7. 已知遗留（不影响启动，影响功能）

- 前端在**同级目录** `InfiniteChat_frontend_rebuild`（uni-app + nvue，需 HBuilderX 打真机/模拟器，H5 跑不了）；
  浏览器版另见 `../web-frontend`（Vue 3 + Vite，`npm run dev` → 5173）。
- ~~同一账号只能保持一条 WebSocket 连接~~：已改为**支持多端同时在线**。
  `ChannelManager` 从「一个用户一条连接」改成「一个用户一组连接」，
  新连接不再关闭旧连接，推送时下发到该用户所有在线端。
  之前的行为是：同账号开两个标签页会互相踢，双方都自动重连 → 死循环 →
  界面「已连接 / 未连接」反复闪。实测两条同账号连接可同时保持并向两端投递消息。
- **后端尚未实现、接口会 404 的**：
  - `GET /api/v1/contact/offline/push`（离线会话与申请推送）
  - `POST /api/v1/moment/saveMomentMedias`（服务端上传图片；浏览器版走 MinIO 预签名直传，不需要它）
- 群头像默认地址原先写死为原作者服务器的 URL，本地会 404。
  现在统一走 `GROUP_AVATAR_URL` 环境变量（默认指向本地 MinIO 的公开桶），
  分布在 `ContanctService/ConfigEnum`、`MessageingService/ConfigEnum`、
  `OfflineDataStoreService/ConfigEnum`。
- 邮件验证码原先写死 QQ 邮箱授权码（`SendMailUtil`），已失效；
  短信走阿里云 `dysmsapi`，AK 是作者的。
  现在两者都改成读环境变量（`MAIL_USERNAME` / `MAIL_PASSWORD` / `ALIYUN_SMS_ACCESS_KEY_ID`）。
  本地联调请用 `/noToken/sms`（验证码直接返回在 data 里）。
- `MessageMapper.xml` 的 resultMap 用了 `message_uuid` / `reply_uuid` 列名，与实体 `message_id` 不一致，
  这是代码生成器残留；当前没有对应 select 语句引用它，改表结构时注意别被误导。
- 建群时 `memberIds` **不要包含创建者**，后端会自己写 `user_session`，
  重复会触发唯一键冲突 `Duplicate entry 'userId-sessionId'`。
- ACK 重试、会话消息序号、Redis 路由 TTL 等属于未实现的设计（见根目录面试文档）。
