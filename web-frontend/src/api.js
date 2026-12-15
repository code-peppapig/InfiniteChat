/**
 * 后端接口封装。
 * 开发期走 vite 代理（/api -> 网关 10010），所以 base 留空即可。
 * 如果直接把打包产物丢到别的域名下，用 VITE_API_BASE=http://ip:10010 覆盖。
 */
const BASE = import.meta.env.VITE_API_BASE || ''

const TOKEN_KEY = 'ic_token'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}
export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token)
  else localStorage.removeItem(TOKEN_KEY)
}

async function request(path, { method = 'GET', body } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  const token = getToken()
  if (token) headers.Authorization = token

  const res = await fetch(BASE + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  const text = await res.text()
  let json
  try {
    json = text ? JSON.parse(text) : {}
  } catch (e) {
    throw new Error(`响应不是 JSON（HTTP ${res.status}）：${text.slice(0, 120)}`)
  }

  // 后端统一返回 { code, msg, data }，业务失败也走 200
  if (!res.ok) {
    throw new Error(json.msg || json.message || `HTTP ${res.status}`)
  }
  if (json.code !== undefined && json.code !== 200) {
    const err = new Error(json.msg || json.message || `业务错误 ${json.code}`)
    // 把业务码带上，调用方要靠它区分「登录过期」这类需要跳登录页的情况
    err.code = json.code
    throw err
  }
  return json.data
}

/** 判断输入的是邮箱还是手机号 */
export function isEmail(input) {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test((input || '').trim())
}

export function isPhone(input) {
  return /^1[3-9]\d{9}$/.test((input || '').trim())
}

export const api = {
  // ---------- 认证 ----------
  sendSms: (phone) => request('/api/v1/user/noToken/sms', { method: 'POST', body: { phone } }),
  /** 发送邮箱验证码（真实发信，验证码只进收件箱） */
  sendEmailCode: (email) =>
    request('/api/v1/user/noToken/email', { method: 'POST', body: { email } }),
  /** 邮件通道是否已配置 */
  mailEnabled: () => request('/api/v1/user/noToken/mailEnabled'),
  register: (data) => request('/api/v1/user/noToken/register', { method: 'POST', body: data }),
  loginPwd: (account, password) =>
    request('/api/v1/user/noToken/loginPwd', {
      method: 'POST',
      body: isEmail(account) ? { email: account, password } : { phone: account, password },
    }),
  loginCode: (account, code) =>
    request('/api/v1/user/noToken/loginCode', {
      method: 'POST',
      body: isEmail(account) ? { email: account, code } : { phone: account, code },
    }),
  logout: () => request('/api/v1/user/logout', { method: 'POST', body: {} }),
  /** 当前登录用户资料（含手机号 / 邮箱） */
  userInfo: () => request('/api/v1/user/info'),

  // ---------- 联系人 ----------
  friendList: (userId) => request(`/api/v1/contact/${userId}/friend`),
  // 注意参数名必须和 ApplyListRequest 的字段一致（pageSize 驼峰）：
  // 写成 pagesize 时 Spring 绑定不到，pageSize 取默认值 0，接口会返回 SQL 语法错误
  applyList: (userId) => request(`/api/v1/contact/${userId}/apply?pageNum=1&pageSize=200`),
  searchUser: (userId, phone) => request(`/api/v1/contact/${userId}/user?phone=${encodeURIComponent(phone)}`),
  // 未处理的好友申请数量（通讯录红点）
  applyCount: (userId) => request(`/api/v1/contact/${userId}/applyCount`),
  addFriend: (userId, peerId, msg = '你好') =>
    request(`/api/v1/contact/${userId}/friend/${peerId}`, { method: 'POST', body: { msg } }),
  /**
   * status: 1 同意 2 拒绝 3 已读
   * 注意：后端用的是 @ModelAttribute（表单绑定），不解析 JSON body，
   * 数组必须放在 query 里（逗号分隔），否则 receiveUserUuids 绑不到、校验直接失败。
   */
  handleApply: (userId, status, receiveUserUuids) =>
    request(
      `/api/v1/contact/${userId}/application/${status}?receiveUserUuids=${encodeURIComponent(receiveUserUuids.join(','))}`,
      { method: 'POST' },
    ),

  // ---------- 消息 ----------
  sendMsg: (data) => request('/api/v1/chat/session', { method: 'POST', body: data }),
  /** 批量查询用户在线状态（服务端 Netty 上还有活跃连接即为在线） */
  onlineStatus: (userIds) =>
    request(`/api/v1/message/online?userIds=${encodeURIComponent(userIds.map(String).join(','))}`),

  // ---------- 朋友圈 ----------
  momentList: (userId, time = '') =>
    request(`/api/v1/moment/list/${userId}?time=${encodeURIComponent(time)}`),
  myMomentList: (userId, time = '') =>
    request(`/api/v1/moment/list/self/${userId}?time=${encodeURIComponent(time)}`),
  momentNotice: (userId, time = '') =>
    request(`/api/v1/moment/offline/notice/${userId}?time=${encodeURIComponent(time)}`),
  createMoment: (data) => request('/api/v1/moment', { method: 'POST', body: data }),
  likeMoment: (momentId, userId) =>
    request(`/api/v1/moment/like/${momentId}`, { method: 'POST', body: { userId: String(userId) } }),
  cancelLike: (momentId, likeId, userId) =>
    request(`/api/v1/moment/like/${momentId}?likeId=${likeId}&userId=${userId}`, { method: 'DELETE' }),
  commentMoment: (momentId, data) =>
    request(`/api/v1/moment/comment/${momentId}`, { method: 'POST', body: data }),
  // 删除自己的评论（后端用 @ModelAttribute 绑定，参数必须放 query）
  deleteComment: (momentId, commentId, userId) =>
    request(`/api/v1/moment/comment/${momentId}?commentId=${encodeURIComponent(commentId)}` +
      `&userId=${encodeURIComponent(userId)}`, { method: 'DELETE' }),
  deleteMoment: (momentId, userId) =>
    request(`/api/v1/moment/${momentId}?userId=${userId}`, { method: 'DELETE' }),

  // ---------- 文件上传 ----------
  /** 拿 MinIO 预签名地址，再用 PUT 把二进制直传对象存储 */
  uploadUrl: (fileName) =>
    request(`/api/v1/user/uploadUrl?fileName=${encodeURIComponent(fileName)}`),

  /** 更新个人资料（个性签名 / 性别，需要带 token） */
  updateProfile: (data) => request('/api/v1/user/profile', { method: 'PATCH', body: data }),

  /** 更新头像地址（需要带 token） */
  updateAvatar: (avatarUrl) =>
    request('/api/v1/user/avatar', { method: 'PATCH', body: { avatarUrl } }),

  // ---------- 群聊 ----------
  createGroup: (creatorId, memberIds) =>
    request('/api/v1/contact/groups', {
      method: 'POST',
      body: { creatorId: String(creatorId), memberIds: memberIds.map(String) },
    }),
  inviteGroup: (sessionId, inviterId, inviteeIds) =>
    request('/api/v1/contact/group/invite', {
      method: 'POST',
      body: { sessionId: String(sessionId), inviterId: String(inviterId), inviteeIds: inviteeIds.map(String) },
    }),
  groupMembers: (sessionId) => request(`/api/v1/contact/group/${sessionId}/members`),
  exitGroup: (sessionId, userId) =>
    request('/api/v1/contact/group/exit', {
      method: 'POST',
      body: { sessionId: String(sessionId), userId: String(userId) },
    }),
  kickGroup: (sessionId, operatorId, memberIds) =>
    request('/api/v1/contact/group/kick', {
      method: 'POST',
      body: { sessionId: String(sessionId), operatorId: String(operatorId), memberIds: memberIds.map(String) },
    }),
  // 好友详情（邮箱/手机号/个性签名/性别等，后端用 @ModelAttribute 绑定，路径参数即可）
  friendDetail: (userId, friendUuid) =>
    request(`/api/v1/contact/${userId}/friend/${friendUuid}`),
  deleteFriend: (userId, friendId) =>
    request(`/api/v1/contact/${userId}/friend/${friendId}`, { method: 'DELETE' }),
  blockFriend: (userId, friendId) =>
    request(`/api/v1/contact/${userId}/block/${friendId}`, { method: 'POST' }),

  // ---------- 余额 / 红包 ----------
  balance: (userId) => request(`/api/v1/contact/balance/${userId}`),
  sendRedPacket: (data) => request('/api/v1/chat/redPacket/send', { method: 'POST', body: data }),
  receiveRedPacket: (userId, redPacketId) =>
    request('/api/v1/chat/redPacket/receive', {
      method: 'POST',
      body: { userId: String(userId), redPacketId: String(redPacketId) },
    }),
  // 离线消息（服务端 Kafka 异步落库的内容），time 格式必须是 yyyy-MM-dd HH:mm:ss
  offlineMessages: (userId, time) =>
    request(`/api/v1/offline/message?userId=${encodeURIComponent(userId)}&time=${encodeURIComponent(time)}`),
  getRedPacket: (redPacketId, userId, pageNum = 1, pageSize = 50) =>
    request(`/api/v1/chat/redPacket/${redPacketId}?userId=${encodeURIComponent(userId)}` +
      `&pageNum=${pageNum}&pageSize=${pageSize}`),
}
