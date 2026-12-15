<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="login-mark">讯</div>
      <h1 class="login-title">即时通讯系统</h1>
      <p class="login-sub">浏览器版 · 单聊 / 群聊 / 朋友圈</p>

      <div class="seg">
        <button :class="{ on: mode === 'pwd' }" @click="mode = 'pwd'">密码登录</button>
        <button :class="{ on: mode === 'code' }" @click="mode = 'code'">验证码登录</button>
        <button :class="{ on: mode === 'reg' }" @click="mode = 'reg'">注册</button>
      </div>

      <div class="field">
        <input
          v-model.trim="account"
          :placeholder="accountType === 'email' ? '邮箱' : '手机号 / 邮箱'"
          autocomplete="username"
        />
        <span v-if="accountType" class="acc-tag">{{ accountType === 'email' ? '邮箱' : '手机号' }}</span>
      </div>

      <div v-if="mode !== 'code'" class="field">
        <input v-model.trim="password" type="password" placeholder="密码（6-16 位）" autocomplete="current-password" />
      </div>

      <div v-if="mode !== 'pwd'" class="field field-row">
        <input v-model.trim="code" placeholder="6 位验证码" maxlength="6" />
        <button class="btn code" :disabled="counting || sending" @click="sendCode">
          {{ counting ? countdown + 's' : accountType === 'email' ? '发送到邮箱' : '获取验证码' }}
        </button>
      </div>

      <button class="btn primary" :disabled="loading" @click="submit">
        {{ loading ? '处理中…' : mode === 'reg' ? '注册并去登录' : '登录' }}
      </button>

      <p class="login-foot">{{ footHint }}</p>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { api, isEmail } from '../api'
import { loginByPassword, loginByCode, register, toast } from '../store'

const mode = ref('pwd')
const account = ref(localStorage.getItem('ic_last_account') || localStorage.getItem('ic_last_phone') || '13800000002')
const password = ref('123456')
const code = ref('')
const loading = ref(false)
const sending = ref(false)
const counting = ref(false)
const countdown = ref(60)
let timer = null

/** 输入内容按格式自动识别成邮箱还是手机号，免得多一步选择 */
const accountType = computed(() => {
  const v = account.value.trim()
  if (!v) return ''
  if (isEmail(v)) return 'email'
  if (/^1\d{0,10}$/.test(v)) return 'phone'
  return 'email'
})

const footHint = ref('手机号验证码为本地模拟，会直接提示；邮箱验证码会真实发送到你的收件箱')

function validAccount() {
  const v = account.value.trim()
  if (isEmail(v)) return true
  if (/^1[3-9]\d{9}$/.test(v)) return true
  toast('请输入正确的手机号或邮箱')
  return false
}

function startCountdown() {
  counting.value = true
  countdown.value = 60
  clearInterval(timer)
  timer = setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) {
      clearInterval(timer)
      counting.value = false
    }
  }, 1000)
}

async function sendCode() {
  if (!validAccount()) return
  const target = account.value.trim()
  sending.value = true
  try {
    if (isEmail(target)) {
      // 邮箱：真实发信，验证码只在收件箱，界面不显示
      await api.sendEmailCode(target)
      toast('验证码已发送到 ' + target + '，请查收邮件')
      footHint.value = '验证码已发到 ' + target + '，5 分钟内有效'
      code.value = ''
    } else {
      // 手机号：本地没有短信通道，接口会把验证码直接返回，顺便自动填入
      const c = await api.sendSms(target)
      code.value = c || ''
      toast('本地验证码：' + c)
      footHint.value = '当前没有接短信通道，验证码已自动填入'
    }
    startCountdown()
  } catch (e) {
    toast(e.message || '发送失败')
  } finally {
    sending.value = false
  }
}

async function submit() {
  if (!validAccount()) return
  const target = account.value.trim()

  if (mode.value === 'reg' && code.value.length !== 6) {
    return toast('请填写 6 位验证码')
  }
  if (mode.value === 'code' && code.value.length !== 6) {
    return toast('请填写 6 位验证码')
  }

  loading.value = true
  try {
    localStorage.setItem('ic_last_account', target)
    localStorage.removeItem('ic_last_phone')
    if (mode.value === 'reg') {
      await register(target, password.value, code.value)
      toast('注册成功，请登录')
      mode.value = 'pwd'
      code.value = ''
    } else if (mode.value === 'pwd') {
      await loginByPassword(target, password.value)
    } else {
      await loginByCode(target, code.value)
    }
  } catch (e) {
    toast(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}

onBeforeUnmount(() => clearInterval(timer))
</script>
