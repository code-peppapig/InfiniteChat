<template>
  <div class="shell">
    <!-- 左侧导航 -->
    <aside class="rail">
      <div class="avatar me-avatar" :style="avatarStyle(displayName(state.user), state.user.avatar)" :title="displayName(state.user)">
        {{ initial(displayName(state.user)) }}
      </div>

      <button class="tab" :class="{ on: tab === 'chat' }" title="聊天" @click="tab = 'chat'">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8z"/>
        </svg>
        <span v-if="totalUnread" class="dot"></span>
      </button>

      <button class="tab" :class="{ on: tab === 'contacts' }" title="通讯录" @click="tab = 'contacts'">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
          <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/>
          <circle cx="9" cy="7" r="4"/>
          <path d="M22 21v-2a4 4 0 0 0-3-3.87"/>
          <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
        </svg>
        <span v-if="applyUnreadCount" class="dot"></span>
      </button>

      <button class="tab" :class="{ on: tab === 'moments' }" title="朋友圈" @click="tab = 'moments'">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="3" width="18" height="18" rx="3"/>
          <circle cx="8.5" cy="8.5" r="1.5"/>
          <path d="M21 15l-5-5L5 21"/>
        </svg>
        <span v-if="momentNoticeCount" class="dot"></span>
      </button>

      <button class="tab" :class="{ on: tab === 'me' }" title="我" @click="tab = 'me'">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="12" cy="12" r="3"/>
          <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>
        </svg>
      </button>

      <div class="spacer"></div>

      <button class="tab" title="退出登录" @click="onLogout">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/>
          <polyline points="16 17 21 12 16 7"/>
          <line x1="21" y1="12" x2="9" y2="12"/>
        </svg>
      </button>
    </aside>

    <!-- 会话列表 -->
    <section v-if="tab === 'chat'" class="list-col">
      <header class="list-head">
        <h3>聊天</h3>
        <span v-if="conversations.length" class="count">{{ conversations.length }}</span>
        <div class="acts">
          <button class="icon-btn" title="刷新" @click="refreshAll">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
              <polyline points="23 4 23 10 17 10"/>
              <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
            </svg>
          </button>
        </div>
      </header>

      <div class="list-body">
        <template v-if="conversations.length">
          <div
            v-for="c in conversations"
            :key="c.peer.userId"
            class="item"
            :class="{ on: c.peer.userId === state.activePeerId }"
            @click="openChat(c.peer)"
          >
            <div class="avatar" :style="peerAvatarStyle(c.peer)">
              {{ peerInitial(c.peer) }}
            </div>
            <div class="meta">
              <div class="name">{{ c.peer.userName }}</div>
              <div class="desc">{{ lastText(c) }}</div>
            </div>
            <div class="side">
              <span class="time">{{ lastTime(c) }}</span>
              <span v-if="c.unread" class="badge">{{ c.unread > 99 ? '99+' : c.unread }}</span>
            </div>
          </div>
        </template>
        <p v-else class="empty-item">
          还没有会话。去「通讯录」点一位好友，就能开始聊天。
        </p>
      </div>
    </section>

    <!-- 通讯录 -->
    <section v-if="tab === 'contacts'" class="list-col">
      <header class="list-head">
        <h3>{{ groupMode ? '选择群成员' : '通讯录' }}</h3>
        <div class="acts">
          <button
            class="icon-btn"
            :title="groupMode ? '退出群聊创建' : '发起群聊'"
            @click="toggleGroupMode"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
              <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/>
              <circle cx="9" cy="7" r="4"/>
              <path d="M19 8v6"/>
              <path d="M22 11h-6"/>
            </svg>
          </button>
          <button class="icon-btn" title="刷新" @click="refreshAll">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
              <polyline points="23 4 23 10 17 10"/>
              <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/>
            </svg>
          </button>
        </div>
      </header>

      <div class="search-box">
        <div class="wrap">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
            <circle cx="11" cy="11" r="7"/>
            <line x1="21" y1="21" x2="16.65" y2="16.65"/>
          </svg>
          <input v-model.trim="searchPhone" placeholder="输入手机号添加好友" @keyup.enter="doSearch" />
        </div>
      </div>

      <div class="list-body">
        <div v-if="searchResult" class="item">
          <div class="avatar" :style="avatarStyle(searchResult.nickname, searchResult.avatar)">
            {{ initial(searchResult.nickname) }}
          </div>
          <div class="meta">
            <div class="name">{{ searchResult.nickname }}</div>
            <div class="desc">{{ searchResult.phone }}</div>
          </div>
          <div class="side">
            <button class="btn-line sm" @click="onAddFriend(searchResult)">加好友</button>
          </div>
        </div>

        <template v-if="state.applies.length">
          <div class="section-title">新的朋友</div>
          <div v-for="a in state.applies" :key="a.userUuid" class="item" style="cursor: default">
            <div class="avatar" :style="avatarStyle(a.nickname, a.avatar)">{{ initial(a.nickname) }}</div>
            <div class="meta">
              <div class="name">{{ a.nickname || a.userUuid }}</div>
              <div class="desc">{{ a.msg || '请求添加你为好友' }}</div>
            </div>
            <div class="side" style="flex-direction: row; gap: 6px; align-items: center">
              <button class="btn-line sm" @click="onApply(a, true)">同意</button>
              <button class="btn-line sm danger" @click="onApply(a, false)">拒绝</button>
            </div>
          </div>
        </template>

        <div class="section-title">好友 · {{ state.friends.length }}</div>
        <div
          v-for="f in state.friends"
          :key="f.userUuid"
          class="item"
          @click="groupMode ? togglePick(f) : openChat(f)"
        >
          <span v-if="groupMode" class="pick" :class="{ on: selected.includes(f.userUuid) }">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round">
              <polyline points="20 6 9 17 4 12"/>
            </svg>
          </span>
          <div class="avatar" :style="avatarStyle(f.userName, f.avatar)">{{ initial(f.userName) }}</div>
          <div class="meta">
            <div class="name">{{ f.userName }}</div>
            <div class="desc">{{ f.phone }}</div>
          </div>
        </div>
        <p v-if="!state.friends.length && !searchResult" class="empty-item">
          还没有好友，用上面的手机号搜索添加。
        </p>
      </div>

      <div v-if="groupMode" class="group-bar">
        <span class="tip">已选 {{ selected.length }} 位好友</span>
        <button class="btn-line" @click="toggleGroupMode">取消</button>
        <button class="send-btn" :disabled="!selected.length || creatingGroup" @click="createGroup">
          {{ creatingGroup ? '创建中' : '创建群聊' }}
        </button>
      </div>
    </section>

    <!-- 聊天窗口 -->
    <main v-if="tab === 'chat'" class="chat-col">
      <template v-if="activeConv">
        <header class="chat-head">
          <button class="title-btn" @click="openPeerInfo">
            <span class="title">{{ activeConv.peer.userName }}</span>
            <span v-if="activeConv.peer.sessionType === 2" class="sub">群聊</span>
          </button>
          <span
            v-if="activeConv.peer.sessionType !== 2"
            class="ws"
            :class="{ online: peerOnline }"
            :title="peerOnline ? '对方当前在线' : '对方当前离线'"
          >
            <i class="ws-dot"></i>{{ peerOnline ? '在线' : '离线' }}
          </span>
        </header>

        <div ref="bodyRef" class="chat-body">
          <template v-for="(m, i) in activeConv.messages" :key="m.id">
            <div v-if="showTimeSep(activeConv.messages, i)" class="time-sep">
              <span>{{ fmtSep(m.time) }}</span>
            </div>
            <div class="msg" :class="{ self: m.self }">
              <div class="avatar" :style="avatarStyle(msgName(m), msgAvatar(m))">
                {{ initial(msgName(m)) }}
              </div>
              <div class="body">
                <div class="who">{{ msgName(m) }}</div>

                <!-- 红包气泡 -->
                <div v-if="m.kind === 'redpacket'" class="rp" :class="{ done: m.received }" @click="openPacket(m)">
                  <div class="rp-icon">福</div>
                  <div class="rp-text">
                    <div class="rp-title">{{ m.wrapperText || '恭喜发财，大吉大利' }}</div>
                    <div class="rp-tip">{{ rpTip(m) }}</div>
                  </div>
                </div>

                <!-- 图片消息 -->
                <div v-else-if="m.kind === 'image'" class="img-msg">
                  <img
                    v-if="m.url"
                    :src="fixAssetUrl(m.url)"
                    alt="图片"
                    @click="previewUrl = m.url"
                  />
                  <div v-else class="img-broken">图片已失效</div>
                  <span v-if="m.status === 'sending'" class="state">发送中…</span>
                  <span v-else-if="m.status === 'fail'" class="state fail">发送失败</span>
                </div>

                <!-- 普通文本 -->
                <div v-else class="bubble">
                  {{ m.content }}
                  <span v-if="m.status === 'sending'" class="state">发送中…</span>
                  <span v-else-if="m.status === 'fail'" class="state fail">发送失败</span>
                </div>
              </div>
            </div>
          </template>

          <div v-if="!activeConv.messages.length" class="empty">
            <div class="art">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">
                <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8z"/>
              </svg>
            </div>
            <div class="t1">开始和 {{ activeConv.peer.userName }} 聊天</div>
            <div>消息通过 WebSocket 实时送达</div>
          </div>
        </div>

        <footer class="chat-foot">
          <div class="composer">
            <input ref="imageInput" type="file" accept="image/*" hidden @change="onImagePick" />
            <textarea
              v-model="draft"
              placeholder="输入消息…"
              @keydown.enter.exact.prevent="onSend"
            ></textarea>
            <div class="bar">
              <button class="rp-btn" title="发送图片" :disabled="uploadingImage" @click="pickImage">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="3" y="4" width="18" height="16" rx="3"/>
                  <circle cx="9" cy="10" r="1.8"/>
                  <path d="M21 16.5L16 11.5 7.5 20"/>
                </svg>
                {{ uploadingImage ? '上传中' : '图片' }}
              </button>
              <button class="rp-btn" title="发红包" @click="openRedPacketDialog">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="3" y="6" width="18" height="14" rx="3"/>
                  <path d="M3 11h18"/>
                  <path d="M12 11v9"/>
                </svg>
                红包
              </button>
              <span class="hint">Enter 发送 · Shift + Enter 换行</span>
              <button class="send-btn" :disabled="!draft.trim() || sending" @click="onSend">
                {{ sending ? '发送中' : '发送' }}
              </button>
            </div>
          </div>
        </footer>
      </template>

      <div v-else class="empty">
        <div class="art">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8z"/>
          </svg>
        </div>
        <div class="t1">选择一个会话</div>
        <div>从左边列表里点开一位好友</div>
      </div>
    </main>

    <!-- 通讯录右侧占位，避免出现大片空白 -->
    <main v-else-if="tab === 'contacts'" class="chat-col">
      <div class="empty">
        <div class="art">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">
            <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/>
            <circle cx="9" cy="7" r="4"/>
            <path d="M22 21v-2a4 4 0 0 0-3-3.87"/>
            <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
          </svg>
        </div>
        <div class="t1">通讯录</div>
        <div>点左侧好友即可开始聊天</div>
      </div>
    </main>

    <!-- 朋友圈 -->
    <MomentsView v-if="tab === 'moments'" />

    <!-- 我的 -->
    <section v-if="tab === 'me'" class="panel">
      <div class="panel-inner">
        <h2>我的</h2>

        <div class="profile-card">
          <div class="profile-top">
            <label class="avatar avatar-edit" :style="avatarStyle(displayName(state.user), state.user.avatar)" title="点击更换头像">
              {{ initial(displayName(state.user)) }}
              <input type="file" accept="image/*" hidden @change="onAvatarPick" />
            </label>
            <div class="profile-meta">
              <div class="nm">{{ displayName(state.user) }}</div>
              <div class="acc">
                <span class="acc-kind">{{ accountKind }}</span>
                <span class="acc-val">{{ state.user.account || '未绑定' }}</span>
              </div>
            </div>
          </div>

          <div class="kv">
            <span class="k">个性签名</span>
            <span class="v">
              <input
                v-if="editingProfile"
                v-model="profileForm.signature"
                class="profile-input"
                maxlength="60"
                placeholder="写点什么介绍自己"
              />
              <template v-else>{{ state.user.signature || '这个人很懒，什么都没写~' }}</template>
            </span>
          </div>
          <div class="kv">
            <span class="k">性别</span>
            <span class="v">
              <select v-if="editingProfile" v-model.number="profileForm.gender" class="profile-input">
                <option :value="0">男</option>
                <option :value="1">女</option>
                <option :value="2">保密</option>
              </select>
              <template v-else>{{ genderText(state.user.gender) }}</template>
            </span>
          </div>
          <div class="kv">
            <span class="k">余额</span>
            <span class="v" style="font-weight: 600">¥{{ state.balance.toFixed(2) }}</span>
          </div>
          <div class="kv">
            <span class="k">连接状态</span>
            <span class="v">
              <span class="pill" :class="state.wsStatus === 'online' ? 'ok' : 'warn'">
                <i class="ws-dot" :style="{ background: state.wsStatus === 'online' ? 'var(--brand)' : '#c4c8ce' }"></i>
                {{ wsText }}
              </span>
            </span>
          </div>
          <div class="kv">
            <span class="k">WebSocket</span>
            <span class="v mono">{{ state.user.nettyUrl || '—' }}</span>
          </div>

          <div class="profile-acts">
            <template v-if="!editingProfile">
              <button class="btn-line" @click="startEditProfile">编辑资料</button>
            </template>
            <template v-else>
              <button class="btn-line" @click="editingProfile = false">取消</button>
              <button class="btn-line" :disabled="savingProfile" @click="saveProfile">
                {{ savingProfile ? '保存中…' : '保存' }}
              </button>
            </template>
          </div>
        </div>

        <button class="btn-line danger" @click="onLogout">退出登录</button>
      </div>
    </section>

    <!-- 图片大图预览 -->
    <div v-if="previewUrl" class="img-preview" @click="previewUrl = ''">
      <img :src="fixAssetUrl(previewUrl)" alt="" />
    </div>

    <!-- ============ 弹层 ============ -->
    <div v-if="dialog" class="modal-mask" @click.self="dialog = null">
      <!-- 发红包 -->
      <div v-if="dialog.type === 'redpacket'" class="modal">
        <h3>发红包</h3>
        <p class="modal-sub">给 {{ activeConv?.peer.userName }}</p>
        <label class="mf">
          <span>金额</span>
          <input v-model="rpAmount" type="number" min="0.01" step="0.01" />
        </label>
        <label class="mf">
          <span>个数</span>
          <!-- 单聊红包固定 1 个，只有群聊才能设置份数 -->
          <input v-if="isActiveGroup" v-model="rpCount" type="number" min="1" />
          <input v-else value="1" type="number" disabled title="单聊红包固定为 1 个" />
        </label>
        <label class="mf">
          <span>祝福语</span>
          <input v-model="rpText" maxlength="30" />
        </label>
        <div class="modal-foot">
          <span class="bal">余额 ¥{{ state.balance.toFixed(2) }}</span>
          <button class="btn-line" @click="dialog = null">取消</button>
          <button class="send-btn" :disabled="rpSending" @click="doSendRedPacket">
            {{ rpSending ? '发送中' : '塞钱进红包' }}
          </button>
        </div>
      </div>

      <!-- 拆红包 -->
      <div v-else-if="dialog.type === 'packet'" class="modal modal-rp">
        <div class="pk-top">
          <div class="pk-avatar" :style="avatarStyle(packetSenderName, packetSenderAvatar)">
            {{ initial(packetSenderName) }}
          </div>
          <div class="pk-name">{{ packetSenderName }} 的红包</div>
          <div class="pk-text">{{ dialog.msg?.wrapperText || '恭喜发财，大吉大利' }}</div>
        </div>
        <div class="pk-body">
          <!-- 刚领取成功 -->
          <template v-if="packetAmount !== null">
            <div class="pk-amount">¥{{ packetAmount.toFixed(2) }}</div>
            <div class="pk-tip">已存入余额</div>
          </template>
          <!-- 正在向后端确认状态 -->
          <template v-else-if="packetLoadingDetail">
            <div class="pk-tip">加载中…</div>
          </template>
          <!-- 我之前就领过：以后端记录为准，刷新/换设备也不会变回「可领」 -->
          <template v-else-if="packetInfo?.myReceived">
            <div class="pk-amount">¥{{ Number(packetInfo.myReceivedAmount || 0).toFixed(2) }}</div>
            <div class="pk-tip">你已领取过这个红包</div>
          </template>
          <!-- 已领完 / 已过期 -->
          <template v-else-if="blockedPacketText">
            <div class="pk-tip">{{ blockedPacketText }}</div>
          </template>
          <!-- 我自己发的，但还没领过 —— 现在自己也能领 -->
          <template v-else-if="dialog.msg?.self && canSelfClaim">
            <button class="pk-open" :disabled="packetLoading" @click="claimPacket">
              {{ packetLoading ? '领取中…' : '开' }}
            </button>
          </template>
          <!-- 我自己发的（查不到详情时的兜底提示） -->
          <template v-else-if="dialog.msg?.self">
            <div class="pk-tip">{{ selfPacketText }}</div>
          </template>
          <!-- 可以领 -->
          <template v-else>
            <button class="pk-open" :disabled="packetLoading" @click="claimPacket">
              {{ packetLoading ? '领取中…' : '开' }}
            </button>
          </template>
        </div>
        <!-- 领取者列表 -->
        <div class="pk-list">
          <div class="pk-list-title">
            领取详情
            <span v-if="packetInfo?.totalCount">{{ receivedCount }}/{{ packetInfo.totalCount }}</span>
          </div>
          <div v-if="packetLoadingDetail" class="pk-empty">加载中…</div>
          <div v-else-if="packetInfo?.list?.length" class="pk-items">
            <div v-for="(u, i) in packetInfo.list" :key="i" class="pk-item">
              <div class="avatar pk-item-avatar" :style="avatarStyle(u.userName, u.avatar)">
                {{ initial(u.userName) }}
              </div>
              <div class="pk-item-name">{{ u.userName }}</div>
              <div class="pk-item-amt">¥{{ Number(u.amount || 0).toFixed(2) }}</div>
            </div>
          </div>
          <div v-else class="pk-empty">还没有人领取</div>
        </div>
        <div class="modal-foot center">
          <button class="btn-line" @click="closePacket">关闭</button>
        </div>
      </div>

      <!-- 好友资料 -->
      <div v-else-if="dialog.type === 'friend'" class="modal">
        <div class="fi-head">
          <div class="avatar fi-avatar" :style="avatarStyle(dialog.peer.userName, dialog.peer.avatar)">
            {{ initial(dialog.peer.userName) }}
          </div>
          <div>
            <div class="fi-name">{{ dialog.peer.userName }}</div>
            <div class="fi-id">{{ friendPhone(dialog.peer.userId) || '用户' }}</div>
          </div>
        </div>
        <!-- 详细资料来自服务端的好友详情接口 -->
        <div v-if="friendDetailInfo" class="fi-detail">
          <div class="kv">
            <span class="k">手机号</span>
            <span class="v">{{ friendDetailInfo.phone || '未填写' }}</span>
          </div>
          <div class="kv">
            <span class="k">邮箱</span>
            <span class="v">{{ friendDetailInfo.email || '未填写' }}</span>
          </div>
          <div class="kv">
            <span class="k">性别</span>
            <span class="v">{{ genderText(friendDetailInfo.gender) }}</span>
          </div>
          <div class="kv">
            <span class="k">个性签名</span>
            <span class="v">{{ friendDetailInfo.signature || '这个人很懒，什么都没写~' }}</span>
          </div>
        </div>
        <div v-else class="fi-detail"><div class="kv"><span class="v">加载中…</span></div></div>
        <div class="modal-foot">
          <button class="btn-line danger" @click="doDeleteFriend">删除好友</button>
          <button class="btn-line danger" @click="doBlockFriend">加入黑名单</button>
          <button class="btn-line" @click="dialog = null">关闭</button>
        </div>
      </div>

      <!-- 群成员管理 -->
      <div v-else-if="dialog.type === 'group'" class="modal">
        <h3>{{ activeConv?.peer.userName }}</h3>
        <p class="modal-sub">群成员 · {{ groupMembers.length }}</p>

        <div class="gm-list">
          <div v-for="gm in groupMembers" :key="gm.userId" class="gm-item">
            <div class="avatar" :style="avatarStyle(gm.userName, gm.avatar)">{{ initial(gm.userName) }}</div>
            <div class="gm-name">
              {{ gm.userName }}
              <span v-if="gm.userId === state.user.userId" class="tag">我</span>
            </div>
            <button
              v-if="gm.userId !== state.user.userId"
              class="btn-line sm danger"
              @click="doKick(gm)"
            >移出</button>
          </div>
        </div>

        <template v-if="inviteMode">
          <div class="modal-sub">选择要邀请的好友</div>
          <div class="gm-list">
            <div v-for="f in invitableFriends" :key="f.userUuid" class="gm-item" @click="toggleInvite(f.userUuid)">
              <span class="pick" :class="{ on: invitePicked.includes(f.userUuid) }">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round"><polyline points="20 6 9 17 4 12"/></svg>
              </span>
              <div class="avatar" :style="avatarStyle(f.userName, f.avatar)">{{ initial(f.userName) }}</div>
              <div class="gm-name">{{ f.userName }}</div>
            </div>
            <p v-if="!invitableFriends.length" class="empty-item">好友都已在群里了</p>
          </div>
        </template>

        <div class="modal-foot">
          <button class="btn-line danger" @click="doExitGroup">退出群聊</button>
          <template v-if="inviteMode">
            <button class="btn-line" @click="inviteMode = false">取消</button>
            <button class="send-btn" :disabled="!invitePicked.length" @click="doInvite">邀请入群</button>
          </template>
          <template v-else>
            <button class="btn-line" @click="inviteMode = true">邀请好友</button>
            <button class="btn-line" @click="dialog = null">关闭</button>
          </template>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  state,
  conversationList,
  openChat as openChatStore,
  refreshAll,
  sendMessage,
  searchUser,
  addFriend,
  handleApply,
  logout,
  toast,
  sendRedPacket,
  receiveRedPacket,
  refreshBalance,
  loadUserInfo,
  connectWs,
  getRedPacketDetail,
  fixAssetUrl,
  isRedPacketGone,
  updateUserProfile,
  saveConversations,
  sendImageMessage,
  refreshPeerOnline,
} from '../store'
import { api } from '../api'
import MomentsView from './MomentsView.vue'

const tab = ref('chat')
const draft = ref('')
// 图片消息
const imageInput = ref(null)
const uploadingImage = ref(false)
const previewUrl = ref('')
const searchPhone = ref('')
const searchResult = ref(null)
const bodyRef = ref(null)
const sending = ref(false)
const momentNoticeCount = ref(0)
const groupMode = ref(false)
const selected = ref([])
const creatingGroup = ref(false)

// 弹层
const dialog = ref(null)
const rpAmount = ref('8.88')
const rpCount = ref('1')
const rpText = ref('恭喜发财，大吉大利')
const rpSending = ref(false)
const packetAmount = ref(null)
const packetLoading = ref(false)
// 打开红包时从后端查到的真实状态（是否已被我领过、是否领完/过期）
const packetInfo = ref(null)

// 好友详情（服务端返回的邮箱/手机号/个性签名/性别等）
const friendDetailInfo = ref(null)

// 个人资料编辑
const editingProfile = ref(false)
const savingProfile = ref(false)
const profileForm = ref({ signature: '', gender: 2 })

function startEditProfile() {
  profileForm.value = {
    signature: state.user?.signature || '',
    gender: state.user?.gender ?? 2,
  }
  editingProfile.value = true
}

async function saveProfile() {
  savingProfile.value = true
  try {
    await updateUserProfile({
      signature: profileForm.value.signature,
      gender: Number(profileForm.value.gender),
    })
    editingProfile.value = false
    toast('资料已保存')
  } catch (e) {
    toast(e.message || '保存失败')
  } finally {
    savingProfile.value = false
  }
}

// 红包真正的发送者。群聊里会话对象是「群名」，不是发红包的那个人，
// 后端返回的 senderName / senderAvatar 才是准确信息。
const packetSenderName = computed(() => {
  const info = packetInfo.value
  if (info?.senderName) return info.senderName
  const m = dialog.value?.msg
  if (!m) return ''
  return m.self ? displayName(state.user) : (activeConv.value?.peer?.userName || '')
})

const packetSenderAvatar = computed(() => {
  const info = packetInfo.value
  if (info?.senderName) return info.senderAvatar || ''
  const m = dialog.value?.msg
  if (!m) return ''
  return m.self ? (state.user.avatar || '') : (activeConv.value?.peer?.avatar || '')
})

// 自己发的红包自己也能领：还有剩余份数、没过期、自己没领过
const canSelfClaim = computed(() => {
  const info = packetInfo.value
  if (!info) return false
  if (info.myReceived) return false
  if (info.status === 3) return false
  return (info.remainingCount ?? 0) > 0
})

// 已领取的份数：总数 - 剩余数
const receivedCount = computed(() => {
  const info = packetInfo.value
  if (!info) return 0
  if (info.totalCount != null && info.remainingCount != null) {
    return Math.max(0, info.totalCount - info.remainingCount)
  }
  return info.list?.length || 0
})
const packetLoadingDetail = ref(false)
const groupMembers = ref([])
const inviteMode = ref(false)
const invitePicked = ref([])

const conversations = computed(() => conversationList())
const totalUnread = computed(() =>
  Object.values(state.conversations).reduce((n, c) => n + (c.unread || 0), 0)
)
const activeConv = computed(() => state.conversations[state.activePeerId] || null)
// 当前会话是不是群聊（决定红包份数能不能设置）
const isActiveGroup = computed(() => activeConv.value?.peer?.sessionType === 2)
// 通讯录红点：优先用服务端统计的未处理申请数
const applyUnreadCount = computed(() => state.applyUnread || state.applies.length)
// 对方是否在线（单聊才有意义；群聊不显示这个指示器）
const peerOnline = computed(() => {
  const c = activeConv.value
  if (!c || c.peer.sessionType === 2) return false
  return !!state.peerOnline[String(c.peer.userId)]
})

// 在线状态轮询：只查当前会话的对方，15 秒一次，够用又不至于太吵
let onlineTimer = null
function stopPeerOnlinePolling() {
  if (onlineTimer) {
    clearInterval(onlineTimer)
    onlineTimer = null
  }
}
function startPeerOnlinePolling() {
  stopPeerOnlinePolling()
  const c = activeConv.value
  if (!c || c.peer.sessionType === 2) return
  refreshPeerOnline([c.peer.userId])
  onlineTimer = setInterval(() => {
    const cur = activeConv.value
    if (cur && cur.peer.sessionType !== 2) refreshPeerOnline([cur.peer.userId])
  }, 15000)
}
watch(() => state.activePeerId, startPeerOnlinePolling)
onMounted(startPeerOnlinePolling)
onBeforeUnmount(stopPeerOnlinePolling)


const wsText = computed(() => {
  if (state.wsStatus === 'online') return '已连接'
  if (state.wsStatus === 'connecting') return '连接中'
  return '未连接'
})

/**
 * 自己发的红包：显示领取进度。以前这里固定写「等待对方领取」，
 * 即使全被领完了也还是这句。
 */
const selfPacketText = computed(() => {
  const info = packetInfo.value
  if (!info) return '你发出的红包，等待对方领取'
  const total = info.totalCount || 0
  const left = info.remainingCount || 0
  const got = total - left
  if (got <= 0) return '你发出的红包，等待对方领取'
  if (left <= 0) return '红包已全部领完'
  // 具体份数放在下面的「领取详情」标题里，这里不再重复一遍
  return '已有好友领取'
})

/** 不能领的原因：领完了 or 过期了 */
const blockedPacketText = computed(() => {
  const info = packetInfo.value
  if (!info) return ''
  if (info.status === 3) return '红包已过期'
  if (info.status === 2 || (info.remainingCount ?? 1) <= 0) return '手慢了，红包已被领完'
  return ''
})

function rpTip(m) {
  if (m.self) return '你发的红包'
  if (m.received) return '已领取'
  // 历史缓存里的旧消息没有 received 字段，此时还不知道真实状态，别写成「点击领取」误导
  return m.received === false ? '点击领取' : '点击查看'
}

/** 「我的」页展示的账号类型：填了邮箱就显示邮箱，否则手机号 */
const accountKind = computed(() => {
  const acc = state.user?.account || ''
  return acc.includes('@') ? '邮箱' : '手机号'
})

function displayName(u) {
  return u?.nickname || u?.userName || u?.phone || '未命名'
}
function initial(name) {
  const s = (name || '?').toString().trim()
  return s ? s.slice(0, 1).toUpperCase() : '?'
}

/** 没有头像时按名字生成一个稳定的渐变色，比灰色块好看也便于区分 */
/** 群会话统一用「群」字头像：后端返回的默认群头像是原作者服务器地址，本地会 404 */
function peerInitial(peer) {
  return peer?.sessionType === 2 ? '群' : initial(peer?.userName)
}

function peerAvatarStyle(peer) {
  return avatarStyle(peerInitial(peer), peer?.sessionType === 2 ? '' : (peer?.avatar || ''))
}

/**
 * 某条消息的发送者。群聊里每条消息可能是不同人发的，
 * 原来直接用 activeConv.peer.userName（群名），所以看起来永远是同一个人。
 */
function msgName(m) {
  if (m.self) return displayName(state.user)
  if (m.senderName) return m.senderName
  // 群聊里没存发送者的历史消息，宁可显示「群成员」也不要退回群名——
  // 显示群名会让人误以为是同一个人发的
  if (activeConv.value?.peer.sessionType === 2) return '群成员'
  return activeConv.value?.peer.userName || ''
}

function msgAvatar(m) {
  if (m.self) return state.user.avatar || ''
  if (m.senderAvatar) return m.senderAvatar
  // 群聊不要退回到群头像，否则又变成所有人共用一个头像
  return activeConv.value?.peer.sessionType === 2 ? '' : (activeConv.value?.peer.avatar || '')
}

function avatarStyle(name, url) {
  const fixed = fixAssetUrl(url)
  if (fixed) return { backgroundImage: `url("${fixed}")`, color: 'transparent' }
  let h = 0
  const s = (name || '?').toString()
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) % 360
  return { background: `linear-gradient(135deg, hsl(${h} 58% 63%), hsl(${(h + 26) % 360} 56% 47%))` }
}

function lastText(c) {
  const m = c.messages
  if (!m.length) return '暂无消息'
  const last = m[m.length - 1]
  return (last.self ? '我：' : '') + (last.content || '')
}

function pad(n) {
  return String(n).padStart(2, '0')
}
function isSameDay(a, b) {
  const x = new Date(a)
  const y = new Date(b)
  return x.getFullYear() === y.getFullYear() && x.getMonth() === y.getMonth() && x.getDate() === y.getDate()
}
function lastTime(c) {
  const m = c.messages
  if (!m.length) return ''
  const t = m[m.length - 1].time
  const d = new Date(t)
  const now = Date.now()
  if (isSameDay(t, now)) return `${pad(d.getHours())}:${pad(d.getMinutes())}`
  if (isSameDay(t, now - 86400000)) return '昨天'
  return `${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}
function showTimeSep(list, i) {
  if (i === 0) return true
  return list[i].time - list[i - 1].time > 5 * 60 * 1000
}
function fmtSep(t) {
  const d = new Date(t)
  const now = Date.now()
  const hm = `${pad(d.getHours())}:${pad(d.getMinutes())}`
  if (isSameDay(t, now)) return hm
  if (isSameDay(t, now - 86400000)) return `昨天 ${hm}`
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${hm}`
}

function openChat(peer) {
  openChatStore(peer)
  tab.value = 'chat'
}

async function onSend() {
  const text = draft.value
  if (!text.trim() || sending.value) return
  draft.value = ''
  sending.value = true
  try {
    await sendMessage(text)
  } finally {
    sending.value = false
  }
}

function pickImage() {
  if (!state.activePeerId) {
    toast('请先选择一个会话')
    return
  }
  imageInput.value?.click()
}

/** 发送图片：拿预签名地址 → PUT 直传 MinIO → 发 type=2 消息 */
async function onImagePick(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (!file.type.startsWith('image/')) {
    toast('只能发送图片')
    return
  }
  if (!state.activePeerId) {
    toast('请先选择一个会话')
    return
  }
  uploadingImage.value = true
  try {
    const ext = file.name.split('.').pop() || 'png'
    const name = `chat-${state.user.userId}-${Date.now()}.${ext}`
    const { uploadUrl, downloadUrl } = await api.uploadUrl(name)
    const res = await fetch(uploadUrl, {
      method: 'PUT',
      headers: { 'Content-Type': file.type || 'application/octet-stream' },
      body: file,
    })
    if (!res.ok) throw new Error('图片上传失败')
    await sendImageMessage({ url: downloadUrl, size: file.size })
  } catch (err) {
    toast(err.message || '图片发送失败')
  } finally {
    uploadingImage.value = false
  }
}

async function doSearch() {
  if (!searchPhone.value) return
  searchResult.value = null
  try {
    searchResult.value = await searchUser(searchPhone.value)
  } catch (e) {
    toast(e.message || '未找到该用户')
  }
}

async function onAddFriend(u) {
  try {
    await addFriend(u.userUuid, '你好，我是 ' + displayName(state.user))
    searchResult.value = null
    searchPhone.value = ''
  } catch (e) {
    toast(e.message || '添加失败')
  }
}

async function onApply(a, accept) {
  try {
    await handleApply(a, accept)
  } catch (e) {
    toast(e.message || '操作失败')
  }
}

async function onLogout() {
  await logout()
}

/** 换头像：拿预签名地址 → PUT 直传 MinIO → 把地址写回后端 */
async function onAvatarPick(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  try {
    const name = `avatar-${state.user.userId}-${Date.now()}.${(file.name.split('.').pop() || 'png')}`
    const { uploadUrl, downloadUrl } = await api.uploadUrl(name)
    const res = await fetch(uploadUrl, {
      method: 'PUT',
      headers: { 'Content-Type': file.type || 'application/octet-stream' },
      body: file,
    })
    if (!res.ok) throw new Error('图片上传失败')
    await api.updateAvatar(downloadUrl)
    state.user.avatar = downloadUrl
    localStorage.setItem('ic_user', JSON.stringify(state.user))
    toast('头像已更新')
  } catch (err) {
    toast(err.message || '头像更新失败')
  }
}

// ---------------- 群聊 ----------------
function toggleGroupMode() {
  groupMode.value = !groupMode.value
  selected.value = []
}

function togglePick(friend) {
  const id = String(friend.userUuid)
  const i = selected.value.indexOf(id)
  if (i >= 0) selected.value.splice(i, 1)
  else selected.value.push(id)
}

async function createGroup() {
  if (!selected.value.length || creatingGroup.value) return
  creatingGroup.value = true
  try {
    // 注意：后端会自己把创建者写进 user_session，这里只传被邀请的成员，
    // 否则会触发唯一键冲突（Duplicate entry 'userId-sessionId'）
    const res = await api.createGroup(state.user.userId, selected.value)
    const groupName = res.sessionName || '群聊'
    openChat({ userId: String(res.sessionId), userName: groupName, sessionType: 2 })
    groupMode.value = false
    selected.value = []
    tab.value = 'chat'
    toast('群聊已创建')
  } catch (e) {
    toast(e.message || '创建群聊失败')
  } finally {
    creatingGroup.value = false
  }
}

// ---------------- 弹层：红包 / 好友 / 群 ----------------
function friendPhone(userId) {
  return state.friends.find((f) => String(f.userUuid) === String(userId))?.phone || ''
}

function openRedPacketDialog() {
  rpAmount.value = '8.88'
  rpCount.value = '1'
  rpText.value = '恭喜发财，大吉大利'
  dialog.value = { type: 'redpacket' }
}

async function doSendRedPacket() {
  const amount = Number(rpAmount.value)
  // 单聊红包固定 1 份（后端也会校验，这里再兜一层，别只指望后端）
  const count = isActiveGroup.value ? Number(rpCount.value) : 1
  if (!(amount > 0)) return toast('请输入正确金额')
  if (amount > state.balance) return toast('余额不足')
  rpSending.value = true
  try {
    await sendRedPacket({ amount, count, wrapperText: rpText.value })
    dialog.value = null
    toast('红包已发出')
  } catch (e) {
    toast(e.message || '发送失败')
  } finally {
    rpSending.value = false
  }
}

/**
 * 打开红包弹窗。
 * 以前只看消息上的 m.received —— 那个标记只存在内存里，刷新/换设备就没了，
 * 于是同一个红包每次进来都能点「开」，看着像能重复领（其实后端不会重复加钱，
 * 只是把已领金额又返回了一次，弹窗还写着「已存入余额」，很容易误会）。
 * 现在先向后端查真实状态再渲染。
 */
async function openPacket(m) {
  packetAmount.value = null
  packetInfo.value = null
  dialog.value = { type: 'packet', msg: m }
  packetLoadingDetail.value = true
  try {
    const info = await getRedPacketDetail(m.redPacketId)
    packetInfo.value = info
    // 用后端的结论校正本地标记，下次进来就不用再查了
    if (info?.myReceived) {
      m.received = true
      m.receivedAmount = Number(info.myReceivedAmount ?? 0)
      saveConversations()
    }
  } catch (e) {
    // 服务端已经没有这个红包了（数据被清理或删除）：把本地这条消息也一并去掉。
    // 不然点开永远是「红包不存在」，消息还杵在聊天记录里，用户会以为功能坏了。
    if (isRedPacketGone(e)) {
      removeLocalPacketMessage(m)
      dialog.value = null
      toast('该红包已被清理')
    }
    // 其它情况（网络抖动等）就退回本地标记，至少不阻塞打开弹窗
  } finally {
    packetLoadingDetail.value = false
  }
}

/**
 * 把本地会话里这条已失效的红包消息删掉
 */
function removeLocalPacketMessage(m) {
  const conv = state.conversations[state.activePeerId]
  if (!conv?.messages) return
  const i = conv.messages.findIndex((x) => String(x.id) === String(m.id))
  if (i >= 0) {
    conv.messages.splice(i, 1)
    saveConversations()
  }
}

async function claimPacket() {
  const m = dialog.value?.msg
  if (!m) return
  if (packetInfo.value?.myReceived) {
    toast('这个红包你已经领过了')
    return
  }
  packetLoading.value = true
  try {
    const { amount, status } = await receiveRedPacket(m.redPacketId)
    if (status && status !== 0) {
      toast(status === 3 ? '红包已过期' : '手慢了，红包已被领完')
      packetInfo.value = await getRedPacketDetail(m.redPacketId).catch(() => packetInfo.value)
      return
    }
    packetAmount.value = amount
    m.received = true
    m.receivedAmount = amount
    saveConversations()
    packetInfo.value = await getRedPacketDetail(m.redPacketId).catch(() => packetInfo.value)
  } catch (e) {
    toast(e.message || '领取失败')
  } finally {
    packetLoading.value = false
  }
}

function closePacket() {
  packetAmount.value = null
  packetInfo.value = null
  dialog.value = null
}

function openPeerInfo() {
  const conv = activeConv.value
  if (!conv) return
  if (conv.peer.sessionType === 2) {
    inviteMode.value = false
    invitePicked.value = []
    loadGroupMembers()
    dialog.value = { type: 'group' }
  } else {
    dialog.value = { type: 'friend', peer: conv.peer }
    loadFriendDetail(conv.peer.userId)
  }
}

/**
 * 拉好友详情（邮箱/手机号/个性签名/性别）
 */
async function loadFriendDetail(friendUuid) {
  friendDetailInfo.value = null
  try {
    friendDetailInfo.value = await api.friendDetail(state.user.userId, friendUuid)
  } catch (e) {
    friendDetailInfo.value = null
  }
}

/** 性别文案 */
function genderText(g) {
  // 建表 SQL 的约定：0男 1女 2保密
  const map = { 0: '男', 1: '女', 2: '保密' }
  return map[g] || '保密'
}

async function doDeleteFriend() {
  const peer = dialog.value?.peer
  if (!peer) return
  try {
    await api.deleteFriend(state.user.userId, peer.userId)
    toast('已删除好友')
    delete state.conversations[peer.userId]
    state.activePeerId = null
    localStorage.setItem(`ic_conv_${state.user.userId}`, JSON.stringify(state.conversations))
    dialog.value = null
    refreshAll()
  } catch (e) {
    toast(e.message || '删除失败')
  }
}

async function doBlockFriend() {
  const peer = dialog.value?.peer
  if (!peer) return
  try {
    await api.blockFriend(state.user.userId, peer.userId)
    toast('已加入黑名单')
    dialog.value = null
    refreshAll()
  } catch (e) {
    toast(e.message || '操作失败')
  }
}

async function loadGroupMembers() {
  try {
    const res = await api.groupMembers(state.activePeerId)
    groupMembers.value = res?.groupMembers || []
  } catch (e) {
    groupMembers.value = []
    toast(e.message || '加载群成员失败')
  }
}

const invitableFriends = computed(() => {
  const inGroup = new Set(groupMembers.value.map((m) => String(m.userId)))
  return state.friends.filter((f) => !inGroup.has(String(f.userUuid)))
})

function toggleInvite(id) {
  const i = invitePicked.value.indexOf(id)
  if (i >= 0) invitePicked.value.splice(i, 1)
  else invitePicked.value.push(id)
}

async function doInvite() {
  if (!invitePicked.value.length) return
  try {
    await api.inviteGroup(state.activePeerId, state.user.userId, invitePicked.value)
    toast('已邀请入群')
    inviteMode.value = false
    invitePicked.value = []
    await loadGroupMembers()
  } catch (e) {
    toast(e.message || '邀请失败')
  }
}

async function doKick(member) {
  try {
    await api.kickGroup(state.activePeerId, state.user.userId, [member.userId])
    toast('已移出群聊')
    await loadGroupMembers()
  } catch (e) {
    toast(e.message || '移出失败')
  }
}

async function doExitGroup() {
  try {
    await api.exitGroup(state.activePeerId, state.user.userId)
    delete state.conversations[state.activePeerId]
    state.activePeerId = null
    localStorage.setItem(`ic_conv_${state.user.userId}`, JSON.stringify(state.conversations))
    dialog.value = null
    toast('已退出群聊')
  } catch (e) {
    toast(e.message || '退出失败')
  }
}

/** 离线期间我发的动态收到的点赞/评论数量，用来在导航上显示红点 */
async function loadMomentNotice() {
  if (!state.user) return
  try {
    const list = await api.momentNotice(state.user.userId)
    const total = (list || []).find((n) => n.noticeType === 2)?.total || 0
    momentNoticeCount.value = total
  } catch (e) {
    /* 通知拿不到不影响主流程 */
  }
}

watch(
  () => [state.activePeerId, activeConv.value?.messages.length],
  async () => {
    await nextTick()
    if (bodyRef.value) bodyRef.value.scrollTop = bodyRef.value.scrollHeight
  },
  { deep: true }
)

watch(tab, (t) => {
  if (t === 'moments') loadMomentNotice()
})

refreshAll()
loadUserInfo()
loadMomentNotice()
refreshBalance()
/**
 * 页面从后台切回前台时，如果连接确实断了才重连。
 * 原来是匿名函数且 onBeforeUnmount 是空的 —— 监听器永远不会被移除，
 * 反复登录/退出会累积多个，切回页面时同时发起多个连接，互相踢下线。
 * 另外判断条件从「不是 online」改成「明确是 offline」，
 * 避免在「连接中」时又插一脚，把正在握手的那次打断。
 */
function onPageVisible() {
  if (document.hidden || !state.user) return
  if (state.wsStatus === 'offline') {
    connectWs()
  }
}

/**
 * 朋友圈有新互动：正在朋友圈页就把红点清掉（内容由 MomentsView 自己重载），
 * 不在的话刷新红点数字。
 */
function onMomentNotice() {
  if (tab.value === 'moments') momentNoticeCount.value = 0
  else loadMomentNotice()
}

onMounted(() => {
  document.addEventListener('visibilitychange', onPageVisible)
  window.addEventListener('ic-moment-notice', onMomentNotice)
})
onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', onPageVisible)
  window.removeEventListener('ic-moment-notice', onMomentNotice)
})
</script>
