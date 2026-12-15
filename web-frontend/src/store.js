import { reactive } from 'vue'
import { api, getToken, setToken, isEmail } from './api'

const USER_KEY = 'ic_user'
const convKey = (uid) => `ic_conv_${uid}`
// 上次同步离线消息的时间点
const SYNC_KEY = 'ic_last_sync'
// 首次同步时拉取全部历史
const DEFAULT_SYNC_TIME = '2020-01-01 00:00:00'
// 下次同步的起点往前推 10 分钟，容忍服务端/本地的时间边界误差
const SYNC_BACKOFF_MS = 10 * 60 * 1000

/**
 * 资源地址里的 IP 是会变的（换 WiFi / 切热点后本机 IP 就变了）。
 * 库里存的是绝对地址，那个 IP 一旦不再是本机，图片就加载不出来，
 * 头像位置只剩一块浅灰底色，看起来像「头像是灰的」。
 * 这里把本地 MinIO(9100) 的地址统一换成当前访问的主机名，以后换网络不用改数据。
 */
export function fixAssetUrl(url) {
  if (!url) return url
  if (!/^https?:\/\//i.test(url)) return url
  try {
    const u = new URL(url)
    if (u.port !== '9100') return url
    const proto = location.protocol === 'https:' ? 'https' : 'http'
    return `${proto}://${location.hostname}:${u.port}${u.pathname}${u.search}`
  } catch (e) {
    return url
  }
}

export const state = reactive({
  user: null, // { userId, userName, nickname, avatar, token, nettyUrl }
  friends: [],
  applies: [],
  // 服务端统计的未处理好友申请数（拿不到时退回 applies.length）
  applyUnread: 0,
  /** peerId -> { peer, messages: [], unread } */
  conversations: {},
  activePeerId: null,
  wsStatus: 'offline', // offline | connecting | online
  loading: false,
  toast: '',
  balance: 0,
  // 对方在线状态缓存：userId -> true/false
  peerOnline: {},
})

let ws = null
let heartbeat = null
let toastTimer = null

// 调试用：浏览器控制台/自动化脚本可以直接读 __ic.wsStatus、__ic.user 等
if (typeof window !== 'undefined') window.__ic = state

export function toast(msg) {
  state.toast = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => (state.toast = ''), 2600)
}

// ---------------- 登录态 ----------------
/**
 * 判断本地存的 token 是否已经过期。
 * <p>
 * JWT 的中间段是 base64url，直接解出 exp 就行（不需要验签，这里只判断时间）。
 * <p>
 * 为什么必须在前端判断：token 有效期只有 24 小时。过期后如果还拿去连 WebSocket，
 * 后端会一直抛 JWT expired，界面却因为 localStorage 里还有用户信息而显示「已登录」，
 * 连接状态永远是「未连接」，用户完全不知道到底发生了什么。
 */
export function isTokenExpired(token) {
  try {
    const part = String(token || '').split('.')[1]
    if (!part) return false
    const payload = JSON.parse(atob(part.replace(/-/g, '+').replace(/_/g, '/')))
    if (!payload.exp) return false
    return Date.now() >= payload.exp * 1000
  } catch (e) {
    // 解不出来就按「没过期」处理，别因为解析失败把用户踢下线
    return false
  }
}

/** 后端签名验证失败的业务码 */
const AUTH_EXPIRED_CODE = 40101

/**
 * 本地清理登录态（不通知后端）。
 * 会话数据保留在 localStorage 里，重新登录后还能看到之前的历史。
 */
function clearSession() {
  closeWs()
  state.user = null
  state.friends = []
  state.applies = []
  state.activePeerId = null
  state.wsStatus = 'offline'
  setToken('')
  localStorage.removeItem(USER_KEY)
}

/** 统一的「登录已过期」处理：清登录态并提示用户重新登录 */
function handleAuthExpired(e) {
  if (e?.code !== AUTH_EXPIRED_CODE && !isTokenExpired(state.user?.token)) return false
  clearSession()
  toast('登录已过期，请重新登录')
  return true
}


export function restore() {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw || !getToken()) return false
  try {
    state.user = JSON.parse(raw)
  } catch (e) {
    return false
  }
  // token 过期了就别硬连 WebSocket 了，直接回到登录页并说明原因
  if (isTokenExpired(state.user.token)) {
    clearSession()
    toast('登录已过期，请重新登录')
    return false
  }
  loadConversations()
  refreshAll()
  connectWs()
  // 从服务端补一份离线消息（清缓存/换设备后能把历史拉回来）
  syncOfflineMessages()
  // 把本地已经失效的红包消息（服务端数据被清理过）清掉
  cleanupGoneRedPackets()
  return true
}

export async function loginByPassword(account, password) {
  const data = await api.loginPwd(account, password)
  await applyLogin(data)
}

export async function loginByCode(account, code) {
  const data = await api.loginCode(account, code)
  await applyLogin(data)
}

/**
 * 注册。account 可以是手机号或邮箱，验证码按账号类型分别走短信/邮件。
 */
export async function register(account, password, code) {
  const payload = { password, code }
  if (isEmail(account)) {
    payload.email = account
  } else {
    payload.phone = account
  }
  await api.register(payload)
}

async function applyLogin(data) {
  const user = {
    userId: String(data.userId),
    userName: data.userName || data.nickname || '',
    nickname: data.nickname || data.userName || '',
    avatar: data.avatar || '',
    // 登录响应里 username 是「手机号或邮箱」，直接存下来给「我的」页展示
    account: data.username || data.phone || data.email || '',
    phone: data.phone || '',
    email: data.email || '',
    token: data.token,
    nettyUrl: data.nettyUrl || '',
  }
  state.user = user
  setToken(user.token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
  loadConversations()
  await refreshAll()
  connectWs()
  syncOfflineMessages()
  cleanupGoneRedPackets()
}

export async function logout() {
  try {
    await api.logout()
  } catch (e) {
    /* 后端只是返回成功，失败不影响本地退出 */
  }
  closeWs()
  state.user = null
  state.friends = []
  state.applies = []
  state.conversations = {}
  state.activePeerId = null
  setToken('')
  localStorage.removeItem(USER_KEY)
}

// ---------------- 数据加载 ----------------
/**
 * 拉取当前用户资料，补全手机号 / 邮箱。
 * 旧版本登录过的用户 localStorage 里没有 account 字段，进页面时补一次；
 * 同时也能同步到在别处改过的昵称 / 头像。
 */
export async function loadUserInfo() {
  if (!state.user?.token) return
  try {
    const info = await api.userInfo()
    if (!info) return
    state.user = {
      ...state.user,
      userName: info.userName || state.user.userName,
      nickname: info.nickname || state.user.nickname,
      avatar: info.avatar || state.user.avatar,
      account: info.account || state.user.account || '',
      phone: info.phone || '',
      email: info.email || '',
      signature: info.signature ?? state.user.signature ?? '',
      gender: info.gender ?? state.user.gender ?? 2,
    }
    localStorage.setItem(USER_KEY, JSON.stringify(state.user))
  } catch (e) {
    // 拿不到就沿用本地缓存，不打断页面
  }
}

export async function refreshAll() {
  if (!state.user) return
  state.loading = true
  try {
    const [friends, applies] = await Promise.all([
      api.friendList(state.user.userId).catch((e) => { handleAuthExpired(e); return { list: [] } }),
      api.applyList(state.user.userId).catch((e) => { handleAuthExpired(e); return { data: [] } }),
    // 未处理申请数以服务端统计为准，拿不到就用列表长度兜底
    api.applyCount(state.user.userId)
      .then((r) => { state.applyUnread = Number(r?.count ?? 0) })
      .catch(() => { state.applyUnread = state.applies.length })
    ])
    state.friends = friends?.list || []
    // 只展示「别人申请加我、且还没处理」的，isReceiver=1 才是我能同意/拒绝的
    state.applies = (applies?.data || []).filter((a) => a.status === 0 && a.isReceiver === 1)

    // 会话是缓存在 localStorage 里的，好友改名/换头像后旧数据不会自己更新，
    // 这里用最新好友信息把缓存里的 peer 同步一遍
    let convDirty = false
    for (const f of state.friends) {
      const conv = state.conversations[String(f.userUuid)]
      if (conv && (conv.peer.userName !== f.userName || conv.peer.avatar !== (f.avatar || ''))) {
        conv.peer.userName = f.userName
        conv.peer.avatar = f.avatar || ''
        convDirty = true
      }
    }
    if (convDirty) saveConversations()

    // 顺便刷新余额（红包发送后需要更新）
    refreshBalance()
  } finally {
    state.loading = false
  }
}

export async function searchUser(phone) {
  return api.searchUser(state.user.userId, phone)
}

export async function addFriend(peerId, msg) {
  // 后端会返回 { duplicated, message }：重复申请时不应该再提示「已发送」
  const res = await api.addFriend(state.user.userId, peerId, msg)
  toast(res?.message || '好友申请已发送')
}

export async function handleApply(apply, accept) {
  // 参数是「申请方」的 uuid
  await api.handleApply(state.user.userId, accept ? 1 : 2, [String(apply.userUuid)])
  toast(accept ? '已同意' : '已拒绝')
  await refreshAll()
}

// ---------------- 会话 ----------------
function loadConversations() {
  const uid = state.user?.userId
  if (!uid) return
  try {
    state.conversations = JSON.parse(localStorage.getItem(convKey(uid)) || '{}')
  } catch (e) {
    state.conversations = {}
  }
}

export function saveConversations() {
  const uid = state.user?.userId
  if (!uid) return
  localStorage.setItem(convKey(uid), JSON.stringify(state.conversations))
}

export function openChat(peer) {
  const peerId = String(peer.userUuid || peer.userId)
  if (!state.conversations[peerId]) {
    state.conversations[peerId] = {
      peer: {
        userId: peerId,
        userName: peer.userName || peer.nickname || peerId,
        avatar: peer.avatar || '',
        // 2 表示群聊，1 表示单聊
        sessionType: peer.sessionType || 1,
      },
      messages: [],
      unread: 0,
    }
  } else if (peer.sessionType) {
    state.conversations[peerId].peer.sessionType = peer.sessionType
  }
  state.conversations[peerId].unread = 0
  state.activePeerId = peerId
  saveConversations()
}

export function closeChat() {
  state.activePeerId = null
}

export function conversationList() {
  return Object.values(state.conversations).sort((a, b) => {
    const ta = a.messages.length ? a.messages[a.messages.length - 1].time : 0
    const tb = b.messages.length ? b.messages[b.messages.length - 1].time : 0
    return tb - ta
  })
}

// ---------------- 余额 / 红包 ----------------
/**
 * 刷新指定用户的在线状态。
 * <p>
 * 服务端判据是 Netty 上还有没有活跃连接，同一账号多端时只要有一端在线就算在线。
 * 查询失败静默忽略，界面上保持上一次的状态，不要因为一次网络抖动就闪成离线。
 */
export async function refreshPeerOnline(ids) {
  const list = (ids || []).map(String).filter(Boolean)
  if (!list.length) return
  try {
    const res = await api.onlineStatus(list)
    if (res && typeof res === 'object') {
      state.peerOnline = { ...state.peerOnline, ...res }
    }
  } catch (e) {
    /* 静默失败，保持原状态 */
  }
}


export async function refreshBalance() {
  if (!state.user) return
  try {
    const res = await api.balance(state.user.userId)
    state.balance = Number(res?.balance ?? 0)
  } catch (e) {
    state.balance = 0
  }
}

/** 发红包：成功后本地先插一条红包消息，对方由 WS 推送 */
export async function sendRedPacket({ amount, count, wrapperText }) {
  const peerId = state.activePeerId
  if (!peerId) return
  const conv = state.conversations[peerId]
  const isGroup = conv.peer.sessionType === 2

  const res = await api.sendRedPacket({
    sessionId: isGroup ? String(peerId) : '0',
    receiveUserId: isGroup ? '0' : String(peerId),
    sendUserId: String(state.user.userId),
    type: 5,
    sessionType: isGroup ? 2 : 1,
    body: {
      // 群聊用拼手气红包（金额随机分配，跟抢红包一样）；
      // 单聊只有一份，用哪种都一样
      redPacketType: isGroup ? 2 : 1,
      totalAmount: Number(amount),
      totalCount: Number(count),
      redPacketWrapperText: wrapperText || '恭喜发财，大吉大利',
    },
  })

  const redPacketId = String(res?.body?.content ?? '')
  pushMessage(peerId, {
    id: 'local-' + Date.now(),
    kind: 'redpacket',
    redPacketId,
    wrapperText: wrapperText || '恭喜发财，大吉大利',
    amount: Number(amount),
    content: '[红包]',
    time: Date.now(),
    self: true,
    status: 'ok',
  })
  refreshBalance()
  return res
}

/** 领红包，返回领取到的金额 */
export async function receiveRedPacket(redPacketId) {
  const res = await api.receiveRedPacket(state.user.userId, redPacketId)
  refreshBalance()
  return {
    amount: Number(res?.receivedAmount ?? 0),
    // 后端已领过时不会再加钱，而是把原金额返回；status 非 0 表示没抢到
    status: Number(res?.status ?? 0),
  }
}

/** 查询红包真实状态（是否已被我领取、是否领完/过期） */
export async function getRedPacketDetail(redPacketId, pageNum = 1, pageSize = 50) {
  return api.getRedPacket(redPacketId, state.user.userId, pageNum, pageSize)
}

/**
 * 判断是不是「服务端已经没有这个红包了」
 */
export function isRedPacketGone(e) {
  const msg = String(e?.message || '')
  return msg.includes('红包不存在') || msg.includes('红包已被清理')
}

/**
 * 清理本地已失效的红包消息。
 * <p>
 * 服务端的数据被清理过（比如测试数据被删）后，本地缓存里还留着那条消息，
 * 点开只会报「红包不存在」，消息还杵在聊天记录里。这里加载时批量对一下账，
 * 把服务端已经没有的直接去掉，顺便把「我已领取」的标记同步上。
 */
export async function cleanupGoneRedPackets() {
  if (!state.user?.token) return
  try {
    const targets = []
    for (const conv of Object.values(state.conversations)) {
      for (const m of conv.messages || []) {
        if (m.kind === 'redpacket' && m.redPacketId) {
          targets.push({ conv, m })
        }
      }
    }
    if (!targets.length) return

    // 只查最近 20 条，避免请求过多
    const list = targets.slice(-20)
    const results = await Promise.all(list.map(async ({ conv, m }) => {
      try {
        const info = await api.getRedPacket(m.redPacketId, state.user.userId, 1, 1)
        return { conv, m, gone: false, info }
      } catch (e) {
        return { conv, m, gone: isRedPacketGone(e), info: null }
      }
    }))

    let changed = false
    for (const r of results) {
      if (r.gone) {
        const i = r.conv.messages.findIndex((x) => String(x.id) === String(r.m.id))
        if (i >= 0) {
          r.conv.messages.splice(i, 1)
          changed = true
        }
      } else if (r.info?.myReceived && !r.m.received) {
        r.m.received = true
        r.m.receivedAmount = Number(r.info.myReceivedAmount ?? 0)
        changed = true
      }
    }
    if (changed) saveConversations()
  } catch (e) {
    // 对账失败就静默忽略，不影响正常使用
  }
}

/**
 * 更新个人资料（个性签名 / 性别），并同步到本地缓存
 */
export async function updateUserProfile(profile) {
  const res = await api.updateProfile(profile)
  state.user = {
    ...state.user,
    signature: res?.signature ?? state.user.signature,
    gender: res?.gender ?? state.user.gender,
  }
  localStorage.setItem(USER_KEY, JSON.stringify(state.user))
  return res
}

/**
 * 拉取服务端落库的离线消息，合并进本地会话。
 * - 只做「补充」：本地已有的消息不覆盖、不重复（按 messageId 去重）
 * - 本地没有的会话会新建，peer 信息取服务端返回的对端用户
 * - 拉取失败静默忽略，不影响正常使用
 */
export async function syncOfflineMessages() {
  if (!state.user?.token) return
  try {
    const time = localStorage.getItem(SYNC_KEY) || DEFAULT_SYNC_TIME
    const res = await api.offlineMessages(state.user.userId, time)
    const list = res?.offlineMessages || []
    let changed = false

    for (const s of list) {
      const isGroup = Number(s.sessionType) === 2
      // 群聊用 sessionId 作 key，单聊用对端 userId —— 与实时消息的会话 key 保持一致
      const convId = isGroup ? String(s.sessionId) : String(s.peerUserId || '')
      if (!convId) continue

      let conv = state.conversations[convId]
      if (!conv) {
        conv = {
          peer: {
            userId: convId,
            userName: isGroup ? (s.sessionName || '群聊') : (s.peerUserName || convId),
            avatar: isGroup ? '' : (s.peerUserAvatar || ''),
            sessionType: isGroup ? 2 : 1,
          },
          messages: [],
          unread: 0,
        }
        state.conversations[convId] = conv
        changed = true
      }

      const exist = new Set((conv.messages || []).map((m) => String(m.id)))
      for (const d of s.offlineMessageDetails || []) {
        const mid = String(d.messageId || '')
        if (!mid || exist.has(mid)) continue
        exist.add(mid)
        conv.messages.push(toOfflineMessage(d))
        changed = true
      }
      if (conv.messages.length > 1) {
        conv.messages.sort((a, b) => (a.time || 0) - (b.time || 0))
      }
    }

    if (changed) saveConversations()
    localStorage.setItem(SYNC_KEY, fmtSyncTime(new Date(Date.now() - SYNC_BACKOFF_MS)))
  } catch (e) {
    // 拉取失败不影响使用，下次进页面再试
    if (handleAuthExpired(e)) return
  }
}

/**
 * 服务端离线消息 -> 前端本地消息格式
 */
function toOfflineMessage(d) {
  const body = d.offlineMessageBody || {}
  const isRp = Number(d.type) === 5
  // type = 2 是图片消息，离线落库时 content 存的就是图片地址
  const isImage = Number(d.type) === 2
  const msg = {
    id: String(d.messageId || ''),
    kind: isRp ? 'redpacket' : (isImage ? 'image' : 'text'),
    url: isImage ? (body.url || body.content || '') : undefined,
    content: isRp ? '[红包]' : (isImage ? '[图片]' : (body.content || '')),
    time: parseSyncTime(body.createdAt),
    self: String(d.sendUserId || '') === String(state.user.userId),
    status: 'ok',
    senderId: String(d.sendUserId || ''),
    senderName: d.userName || '',
    senderAvatar: d.avatar || '',
  }
  if (isRp) {
    msg.redPacketId = body.content
    msg.wrapperText = body.redPacketWrapperText || ''
  }
  return msg
}

function parseSyncTime(s) {
  if (!s) return Date.now()
  const t = new Date(String(s).replace(/-/g, '/')).getTime()
  return Number.isNaN(t) ? Date.now() : t
}

function fmtSyncTime(d) {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

function pushMessage(peerId, msg, { incoming = false } = {}) {
  let conv = state.conversations[peerId]
  if (!conv) {
    conv = {
      peer: {
        userId: peerId,
        userName: msg.peerName || peerId,
        avatar: msg.peerAvatar || '',
        sessionType: msg.sessionType || 1,
      },
      messages: [],
      unread: 0,
    }
    state.conversations[peerId] = conv
  }
  // 同一条消息重复推送时（补推、重连补发）只更新字段，不要追加出两条
  const exist = conv.messages.find((x) => x.id === msg.id)
  if (exist) {
    Object.assign(exist, msg)
    saveConversations()
    return
  }
  conv.messages.push(msg)
  if (incoming && state.activePeerId !== peerId) conv.unread += 1
  saveConversations()
}

export async function sendMessage(text) {
  const peerId = state.activePeerId
  if (!peerId || !text.trim()) return
  const conv = state.conversations[peerId]
  const localId = 'local-' + Date.now()

  pushMessage(peerId, {
    id: localId,
    kind: 'text',
    content: text,
    time: Date.now(),
    self: true,
    status: 'sending',
  })

  try {
    // 群聊：sessionId 必须是群 id；单聊：后端只认 receiveUserId，sessionId 传 0
    const isGroup = conv.peer.sessionType === 2
    await api.sendMsg({
      // 雪花 ID 是 18 位，超过 JS 安全整数范围，一旦 Number() 就会变成 …654000 这种错误值，
      // 所以这里必须以字符串传给后端（Jackson 能自动转 Long）
      sessionId: isGroup ? String(peerId) : '0',
      sendUserId: String(state.user.userId),
      sessionType: isGroup ? 2 : 1,
      type: 1,
      receiveUserId: isGroup ? '0' : String(peerId),
      body: { content: text, replyId: null },
    })
    const m = conv.messages.find((x) => x.id === localId)
    if (m) m.status = 'ok'
  } catch (e) {
    const m = conv.messages.find((x) => x.id === localId)
    if (m) m.status = 'fail'
    toast(e.message || '发送失败')
  }
  saveConversations()
}

/**
 * 发送图片消息。
 * <p>
 * 后端实时推送走 PictureMessageBody（字段是 url / size），
 * 而离线落库的 TextMessageBody 只认 content，所以两个字段都带上，
 * 否则实时能收到、离线补拉就变成空白消息。
 */
export async function sendImageMessage({ url, size }) {
  const peerId = state.activePeerId
  if (!peerId || !url) return
  const conv = state.conversations[peerId]
  const localId = 'local-' + Date.now()

  pushMessage(peerId, {
    id: localId,
    kind: 'image',
    url,
    content: '[图片]',
    time: Date.now(),
    self: true,
    status: 'sending',
  })

  try {
    const isGroup = conv.peer.sessionType === 2
    await api.sendMsg({
      sessionId: isGroup ? String(peerId) : '0',
      sendUserId: String(state.user.userId),
      sessionType: isGroup ? 2 : 1,
      type: 2,
      receiveUserId: isGroup ? '0' : String(peerId),
      body: { url, size: Number(size) || 0, content: url, replyId: null },
    })
    const m = conv.messages.find((x) => x.id === localId)
    if (m) m.status = 'ok'
  } catch (e) {
    const m = conv.messages.find((x) => x.id === localId)
    if (m) m.status = 'fail'
    toast(e.message || '图片发送失败')
  }
  saveConversations()
}

/**
 * 处理「新会话」推送（PushTypeEnum = 1）。
 * <p>
 * 单聊推的 userId 是对方，群聊要用 sessionId 当会话 key。
 * 已存在的会话不重建，避免把本地消息记录冲掉。
 */
function applyNewSession(d) {
  const isGroup = Number(d.sessionType) === 2
  const convId = isGroup ? String(d.sessionId || '') : String(d.userId || '')
  if (!convId) return
  if (state.conversations[convId]) return
  state.conversations[convId] = {
    peer: {
      userId: convId,
      userName: isGroup ? (d.sessionName || '群聊') : (d.sessionName || convId),
      avatar: isGroup ? '' : (d.avatar || ''),
      sessionType: isGroup ? 2 : 1,
    },
    messages: [],
    unread: 0,
  }
  saveConversations()
}

// ---------------- WebSocket ----------------
let reconnectTimer = null
let reconnectCount = 0

/** 断线自动重连：指数退避，最多 8 次（约 2 分钟内恢复） */
function scheduleReconnect() {
  if (!state.user) return
  if (reconnectCount >= 8) return
  const delay = Math.min(1000 * 2 ** reconnectCount, 30000)
  reconnectCount += 1
  clearTimeout(reconnectTimer)
  reconnectTimer = setTimeout(() => {
    if (!state.user) return
    state.wsStatus = 'connecting'
    connectWs()
  }, delay)
}

/**
 * 解析 WebSocket 地址。
 * <p>
 * 后端登录响应里的 nettyUrl 写的是它自己配置的网卡 IP（如 ws://192.168.1.10:9999/...），
 * 一旦换了网络、切了热点，这个 IP 就失效了，前端会一直卡在「连接中」——
 * 连接既没有 onopen 也没有 onclose，状态就停在 connecting。
 * 浏览器版直接以当前访问的主机名为准，只沿用后端给的端口和路径。
 */
function resolveNettyUrl(raw) {
  const proto = location.protocol === 'https:' ? 'wss' : 'ws'
  const fallback = `${proto}://${location.hostname}:9999/api/v1/netty`
  if (!raw) return fallback
  try {
    const u = new URL(raw)
    const port = u.port || '9999'
    return `${proto}://${location.hostname}:${port}${u.pathname}`
  } catch (e) {
    return fallback
  }
}

export function connectWs() {
  if (!state.user?.nettyUrl) return
  // token 过期：连上去也会被后端拒掉，直接结束，别再无意义地重连
  if (isTokenExpired(state.user.token)) {
    clearSession()
    toast('登录已过期，请重新登录')
    return
  }
  // keepReconnect=true：重连过程中不要清掉退避计数
  closeWs(true)
  state.wsStatus = 'connecting'

  // 浏览器 WebSocket 不能自定义 header，token 放 query（后端已兼容）
  const base = resolveNettyUrl(state.user.nettyUrl)
  const url = `${base}?token=${encodeURIComponent(state.user.token)}&userUuid=${state.user.userId}`

  try {
    ws = new WebSocket(url)
  } catch (e) {
    state.wsStatus = 'offline'
    scheduleReconnect()
    return
  }

  ws.onopen = () => {
    state.wsStatus = 'online'
    reconnectCount = 0
    heartbeat = setInterval(() => {
      if (ws && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify({ type: 5 }))
    }, 30000)
  }

  ws.onmessage = (ev) => {
    let payload
    try {
      payload = JSON.parse(ev.data)
    } catch (e) {
      return
    }
    // 1 会话推送 / 2 会话消息 / 3 朋友圈通知 / 4 好友申请 / 5 心跳
    if (payload.type === 2 && payload.data) {
      const d = payload.data
      const isGroup = d.sessionType === 2
      // 群消息归到「群会话」，单聊归到「对方会话」
      const convId = isGroup ? String(d.sessionId) : String(d.sendUserId ?? '')
      if (!convId || convId === state.user.userId) return
      // type = 5 是红包消息，body 是 { content: redPacketId, redPacketWrapperText }
      // type = 2 是图片消息，body 是 { url, size }
      const isRedPacket = d.type === 5
      const isImage = d.type === 2
      pushMessage(
        convId,
        {
          id: String(d.messageId ?? Date.now()),
          kind: isRedPacket ? 'redpacket' : (isImage ? 'image' : 'text'),
          url: isImage ? (d.body?.url || d.body?.content || '') : undefined,
          redPacketId: isRedPacket ? String(d.body?.content ?? '') : undefined,
          wrapperText: isRedPacket ? d.body?.redPacketWrapperText : undefined,
          // 明确标记「尚未领取」，与历史缓存里没有该字段的旧消息区分开
          received: isRedPacket ? false : undefined,
          content: isRedPacket ? '[红包]' : (isImage ? '[图片]' : d.body?.content ?? ''),
          time: d.createdAt ? new Date(d.createdAt.replace(/-/g, '/')).getTime() : Date.now(),
          self: false,
          status: 'ok',
          // 群聊里每条消息可能是不同人发的，必须记下「这条消息是谁发的」，
          // 原来只存了 peerName（群聊时是群名），导致所有消息都显示成群名
          senderId: String(d.sendUserId ?? ''),
          senderName: d.userName || '',
          senderAvatar: d.avatar || '',
          peerName: isGroup ? d.sessionName : d.userName,
          // 群头像不取发送者头像（原来这里错把 d.avatar 当群头像，群里每个人的头像都变成了最后说话那个人的）
          peerAvatar: isGroup ? '' : d.avatar,
          sessionType: isGroup ? 2 : 1,
        },
        { incoming: true }
      )
    } else if (payload.type === 1 && payload.data) {
      // 新会话通知：别人加你为好友、或你被拉进群时服务端会推这个
      applyNewSession(payload.data)
    } else if (payload.type === 3) {
      // 朋友圈有新的点赞/评论通知
      window.dispatchEvent(new CustomEvent('ic-moment-notice'))
    } else if (payload.type === 4) {
      refreshAll()
    }
  }

  ws.onclose = () => {
    state.wsStatus = 'offline'
    clearInterval(heartbeat)
    scheduleReconnect()
  }
  ws.onerror = () => {
    state.wsStatus = 'offline'
  }
}

export function closeWs(keepReconnect = false) {
  clearInterval(heartbeat)
  clearTimeout(reconnectTimer)
  if (!keepReconnect) reconnectCount = 0
  if (ws) {
    ws.onclose = null
    try {
      ws.close()
    } catch (e) {
      /* ignore */
    }
    ws = null
  }
  state.wsStatus = 'offline'
}
