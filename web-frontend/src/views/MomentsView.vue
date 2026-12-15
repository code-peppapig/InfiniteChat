<template>
  <section class="moments">
    <div class="moments-inner">
      <!-- 发布 -->
      <div class="composer-card">
        <div class="composer-top">
          <div class="avatar" :style="avatarStyle(displayName(state.user), state.user.avatar)">
            {{ initial(displayName(state.user)) }}
          </div>
          <textarea
            v-model="draft"
            placeholder="这一刻的想法…"
            maxlength="500"
            @keydown.enter.exact.prevent="publish"
          ></textarea>
        </div>

        <div v-if="files.length" class="thumbs">
          <div v-for="(f, i) in files" :key="i" class="thumb">
            <img :src="fixAssetUrl(f.preview)" alt="" />
            <button class="thumb-x" @click="removeFile(i)">×</button>
          </div>
        </div>

        <div class="composer-bar">
          <label class="file-btn">
            <input type="file" accept="image/*" multiple hidden @change="onPick" />
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <rect x="3" y="3" width="18" height="18" rx="3"/>
              <circle cx="8.5" cy="8.5" r="1.5"/>
              <path d="M21 15l-5-5L5 21"/>
            </svg>
            图片
          </label>
          <span class="hint">{{ draft.length }}/500</span>
          <button class="send-btn" :disabled="!canPublish || publishing" @click="publish">
            {{ publishing ? '发布中' : '发布' }}
          </button>
        </div>
      </div>

      <!-- 切换 -->
      <div class="seg moments-seg">
        <button :class="{ on: scope === 'friends' }" @click="switchScope('friends')">好友动态</button>
        <button :class="{ on: scope === 'mine' }" @click="switchScope('mine')">我的动态</button>
      </div>

      <!-- 列表 -->
      <div v-if="loading" class="loading">加载中…</div>
      <div v-else-if="!list.length" class="empty-card">
        还没有动态，发一条试试
      </div>

      <article v-for="m in list" :key="m.momentId" class="moment-card">
        <header class="m-head">
          <div class="avatar" :style="avatarStyle(m.userName, m.avatar)">{{ initial(m.userName) }}</div>
          <div class="m-who">
            <div class="m-name">{{ m.userName }}</div>
            <div class="m-time">{{ fmtTime(m.createTime) }}</div>
          </div>
          <button
            v-if="m.userId === state.user.userId"
            class="link-btn danger"
            @click="remove(m)"
          >删除</button>
        </header>

        <p v-if="m.text" class="m-text">{{ m.text }}</p>

        <div v-if="m.mediaUrls && m.mediaUrls.length" class="m-imgs">
          <img v-for="(u, i) in m.mediaUrls" :key="i" :src="fixAssetUrl(u)" alt="" />
        </div>

        <footer class="m-foot">
          <button class="act" :class="{ liked: m.liked }" @click="toggleLike(m)">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8l1.1 1L12 21l7.7-7.6 1.1-1a5.5 5.5 0 0 0 0-7.8z"/>
            </svg>
            {{ m.likeCount ? m.likeCount : '赞' }}
          </button>
          <button class="act" @click="toggleComment(m)">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8z"/>
            </svg>
            {{ m.commentCount ? m.commentCount : '评论' }}
          </button>
        </footer>

        <div v-if="m.likes && m.likes.length" class="m-likes">
          <span class="heart">♥</span>
          <span v-for="(l, i) in m.likes" :key="i">{{ l.userName }}<template v-if="i < m.likes.length - 1">，</template></span>
        </div>

        <div v-if="m.comments && m.comments.length" class="m-comments">
          <div v-for="c in m.comments" :key="c.commentId" class="m-comment">
            <span class="c-name">{{ c.userName }}</span>
            <span class="c-text">{{ c.comment }}</span>
            <button
              v-if="String(c.userId) === String(state.user?.userId)"
              class="c-del"
              title="删除评论"
              @click="removeComment(m, c)"
            >
              删除
            </button>
          </div>
        </div>

        <div v-if="commentingId === m.momentId" class="m-input">
          <input
            v-model="commentText"
            placeholder="说点什么…"
            @keyup.enter="submitComment(m)"
          />
          <button class="send-btn sm" @click="submitComment(m)">发送</button>
        </div>
      </article>
    </div>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { api } from '../api'
import { state, toast, fixAssetUrl } from '../store'

const scope = ref('friends')
const list = ref([])
const loading = ref(false)
const draft = ref('')
const files = ref([])
const publishing = ref(false)
const commentingId = ref('')
const commentText = ref('')

function displayName(u) {
  return u?.nickname || u?.userName || '我'
}
function initial(name) {
  const s = (name || '?').toString().trim()
  return s ? s.slice(0, 1).toUpperCase() : '?'
}
function avatarStyle(name, url) {
  const fixed = fixAssetUrl(url)
  if (fixed) return { backgroundImage: `url("${fixed}")`, color: 'transparent' }
  let h = 0
  const s = (name || '?').toString()
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) % 360
  return { background: `linear-gradient(135deg, hsl(${h} 58% 63%), hsl(${(h + 26) % 360} 56% 47%))` }
}
function fmtTime(t) {
  if (!t) return ''
  const d = new Date(t)
  const now = Date.now()
  const p = (n) => String(n).padStart(2, '0')
  if (d.toDateString() === new Date(now).toDateString()) return `今天 ${p(d.getHours())}:${p(d.getMinutes())}`
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

// 注意：不能写成 (draft.trim() || files.length) > 0 —— 前半段是字符串时，"abc" > 0 为 false
const canPublish = computed(() => draft.value.trim().length > 0 || files.value.length > 0)

async function load(silent = false) {
  if (!state.user) return
  // silent = true 时是后台静默刷新，不闪「加载中」
  if (!silent) loading.value = true
  try {
    const res =
      scope.value === 'mine'
        ? await api.myMomentList(state.user.userId)
        : await api.momentList(state.user.userId)
    list.value = res?.list || []
  } catch (e) {
    toast(e.message || '加载失败')
  } finally {
    if (!silent) loading.value = false
  }
}

function switchScope(s) {
  if (scope.value === s) return
  scope.value = s
  load()
}

function onPick(e) {
  const picked = Array.from(e.target.files || [])
  e.target.value = ''
  picked.forEach((f) => {
    files.value.push({ file: f, preview: URL.createObjectURL(f) })
  })
}

function removeFile(i) {
  URL.revokeObjectURL(files.value[i].preview)
  files.value.splice(i, 1)
}

async function uploadOne(file) {
  const name = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}-${file.name}`
  const { uploadUrl, downloadUrl } = await api.uploadUrl(name)
  const res = await fetch(uploadUrl, {
    method: 'PUT',
    headers: { 'Content-Type': file.type || 'application/octet-stream' },
    body: file,
  })
  if (!res.ok) throw new Error('图片上传失败')
  return downloadUrl
}

async function publish() {
  if (!canPublish.value || publishing.value) return
  publishing.value = true
  try {
    const mediaUrls = []
    for (const f of files.value) {
      mediaUrls.push(await uploadOne(f.file))
    }
    await api.createMoment({
      userId: String(state.user.userId),
      text: draft.value.trim(),
      mediaUrls,
    })
    draft.value = ''
    files.value.forEach((f) => URL.revokeObjectURL(f.preview))
    files.value = []
    toast('已发布')
    await load()
  } catch (e) {
    toast(e.message || '发布失败')
  } finally {
    publishing.value = false
  }
}

async function toggleLike(m) {
  try {
    if (m.liked) {
      await api.cancelLike(m.momentId, m.myLikeId, state.user.userId)
    } else {
      await api.likeMoment(m.momentId, state.user.userId)
    }
    await load()
  } catch (e) {
    toast(e.message || '操作失败')
  }
}

function toggleComment(m) {
  commentingId.value = commentingId.value === m.momentId ? '' : m.momentId
  commentText.value = ''
}

async function submitComment(m) {
  const text = commentText.value.trim()
  if (!text) return
  try {
    await api.commentMoment(m.momentId, {
      userId: String(state.user.userId),
      comment: text,
    })
    commentText.value = ''
    commentingId.value = ''
    await load()
  } catch (e) {
    toast(e.message || '评论失败')
  }
}

async function removeComment(m, c) {
  if (!window.confirm('确定删除这条评论？')) return
  try {
    await api.deleteComment(m.momentId, c.commentId, state.user.userId)
    // 本地直接移除，省得再整体刷一次列表
    const i = (m.comments || []).findIndex((x) => String(x.commentId) === String(c.commentId))
    if (i >= 0) m.comments.splice(i, 1)
    if (typeof m.commentCount === 'number') {
      m.commentCount = Math.max(0, m.commentCount - 1)
    }
    toast('评论已删除')
  } catch (e) {
    toast(e.message || '删除失败')
  }
}

async function remove(m) {
  try {
    await api.deleteMoment(m.momentId, state.user.userId)
    toast('已删除')
    await load()
  } catch (e) {
    toast(e.message || '删除失败')
  }
}

/**
 * 朋友圈有新的点赞/评论时，服务端会推 WS type=3，store 收到后派发这个自定义事件。
 * 原来全项目没有任何地方监听它 —— 别人给我点赞/评论后必须切页签或刷新才看得到。
 */
function onMomentNotice() {
  load(true)
}

onMounted(() => {
  load()
  window.addEventListener('ic-moment-notice', onMomentNotice)
})
onBeforeUnmount(() => {
  window.removeEventListener('ic-moment-notice', onMomentNotice)
})
</script>
