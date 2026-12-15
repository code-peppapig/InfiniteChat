<template>
  <LoginView v-if="!state.user" />
  <MainView v-else />
  <div v-if="state.toast" class="toast">{{ state.toast }}</div>
</template>

<script setup>
import { onMounted } from 'vue'
import { state, restore } from './store'
import LoginView from './views/LoginView.vue'
import MainView from './views/MainView.vue'

onMounted(() => {
  restore()
})
</script>
