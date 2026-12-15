# InfiniteChat Web（浏览器版前端）

原工程 `InfiniteChat_frontend_rebuild` 是 uni-app + **nvue 原生渲染**（29 个 `.nvue` 页面，依赖 `plus.*` / weex），
只能在 HBuilderX 里跑真机，没法在浏览器打开。这个工程是用 **Vue 3 + Vite** 重写的浏览器版本，
用于联调、演示，以及后续继续演进。

## 启动

```bash
cd web-frontend
npm install          # 首次
npm run dev          # http://localhost:5173
```

前置：后端 7 个服务已启动（见 `../deploy/local/README.md`，或直接 `bash ../deploy/local/run-all.sh`）。
开发期 `/api` 由 Vite 代理到 `http://localhost:10010`（网关），见 `vite.config.js`。

打包：

```bash
npm run build        # 产物在 dist/
```

## 测试账号

| 账号 | 密码 | 昵称 |
|---|---|---|
| 13800000002 | 123456 | 笨笨的小猪 |
| 13800000003 | 123456 | 小羊 |

两个号已经是好友关系（直接写进 `friend` 表），可以开两个浏览器窗口分别登录，互发消息。

## 已实现

- 密码登录 / 手机号验证码登录 / 注册（验证码由 `/api/v1/user/noToken/sms` 返回，会直接提示并自动填入）
- 会话列表（本地缓存，按最后消息时间排序、未读数）
- 聊天：发送走 `POST /api/v1/chat/session`，接收走 Netty WebSocket，30 秒心跳，**断线自动重连**（指数退避，最多 8 次）
- 通讯录：好友列表、按手机号搜索用户、加好友、处理好友申请（同意/拒绝）
- **群聊**：通讯录右上角「发起群聊」→ 多选好友 → 创建群；群消息按 `sessionId` 归到群会话；
  点聊天标题打开群成员面板（移出成员 / 邀请好友 / 退出群聊）
- **朋友圈**：发文字 + 多图（图片直传 MinIO）、列表、点赞/取消、评论、删除自己的动态，好友动态 / 我的动态切换
- **余额 / 红包**：我的页显示余额；聊天里点「红包」填金额/个数/祝福语发送，红包以卡片形式呈现在消息流，
  对方点击 → 开 → 领取入账（`/chat/redPacket/send|receive`）
- **好友管理**：点聊天标题打开好友资料，可删除好友 / 加入黑名单
- 我的：昵称、**手机号 / 邮箱**（自动带类型标签）、余额、更换头像（上传 + 回写地址）、连接状态、退出登录

## 目录结构

```
src/
  api.js          所有接口封装（含朋友圈、群聊、文件上传）
  store.js        全局状态：登录态、会话缓存、WS 连接与重连
  style.css       设计变量 + 全部样式
  views/
    LoginView.vue   登录
    MainView.vue    主框架（导航栏 / 会话列表 / 聊天区 / 我的）
    MomentsView.vue 朋友圈
```

> `scripts/`（CDP 无头截图脚本）与 `shots/`（截图产物）属于本地调试工具，不入库。

## 和原工程的关系

原工程保留未动（`InfiniteChat_frontend_rebuild`），功能对照看它的 `pages/` 与 `http/`。
本工程复用了它的接口约定（路径、字段名），但不依赖它。

## 已知限制

- **同一账号可以多端同时在线**：Netty 侧 `ChannelManager` 用「一个用户 → 多条连接」
  管理，新连接进来不再关闭同账号的旧连接，消息会推给该账号的所有连接。
- 群聊还没有「群公告 / 改群名 / 群头像」；群头像走后端下发的 `GROUP_AVATAR_URL`
  （默认指向本地 MinIO 的公开桶，桶里没有对应文件时会 404，不影响用字母兜底）
- 余额没有充值入口，本地联调直接改库：`UPDATE user_balance SET balance=1000 WHERE user_id=xxx`
- 浏览器 WebSocket 不能自定义 header，token 通过 query 传给 Netty：
  `ws://host:9999/api/v1/netty?token=xxx&userUuid=yyy`，后端 `WebSocketTokenAuthHeader` 已兼容
- 离线消息由后端提供：Kafka 异步落库到 `OfflineDataStoreService`（**8085**），
  重新登录 / 重连后可调 `GET /api/v1/offline/message` 补拉历史
