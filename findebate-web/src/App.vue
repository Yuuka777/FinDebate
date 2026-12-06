<template>
  <div class="shell">
    <div class="app-atmosphere" aria-hidden="true"></div>

    <aside class="side">
      <div class="brand">
        <span class="brand-mark"></span>
        <span class="brand-name">FinDebate</span>
      </div>

      <nav class="nav">
        <router-link to="/" class="nav-item" :class="{ active: activeMenu === '/' }">
          新建分析
        </router-link>
        <router-link to="/history" class="nav-item" :class="{ active: activeMenu === '/history' }">
          历史任务
        </router-link>
        <router-link to="/chat" class="nav-item" :class="{ active: activeMenu === '/chat' }">
          报告解读
        </router-link>
      </nav>

      <div v-if="isChat" class="chat-list">
        <button class="chat-new" :disabled="!canStartNew" @click="startNewChat">
          <svg viewBox="0 0 16 16" width="13" height="13" fill="none" stroke="currentColor"
               stroke-width="1.6" stroke-linecap="round" aria-hidden="true">
            <path d="M8 3v10M3 8h10" />
          </svg>
          开启新对话
        </button>

        <div class="chat-items">
          <div v-for="item in chatState.sessions" :key="item.id" class="chat-item"
               :class="{ on: chatState.session && chatState.session.id === item.id }">
            <button class="chat-title" :title="item.title" @click="selectSession(item.id)">
              {{ item.title }}
            </button>
            <button class="chat-icon" title="重命名" @click.stop="renameSession(item)">
              <svg viewBox="0 0 16 16" width="12" height="12" fill="none" stroke="currentColor"
                   stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M11.5 2.5l2 2L5.5 12.5H3.5v-2L11.5 2.5z" />
              </svg>
            </button>
            <button class="chat-icon danger" title="删除" @click.stop="removeSession(item)">×</button>
          </div>
          <p v-if="!chatState.sessions.length" class="chat-empty">还没有对话</p>
        </div>
      </div>

      <div class="side-foot">
        <button class="usage-entry" @click="usageOpen = true">
          <svg viewBox="0 0 16 16" width="14" height="14" fill="none" stroke="currentColor"
               stroke-width="1.4" stroke-linecap="round" aria-hidden="true">
            <path d="M2.5 13.5h11" />
            <path d="M4.5 11V7.5M8 11V4.5M11.5 11V6" />
          </svg>
          Token 用量
        </button>
        <div class="side-meta">
          <span class="mono">102</span> 家标的 · 2022–2024
        </div>
      </div>

      <UsageSummaryDialog v-model="usageOpen" />
    </aside>

    <div class="workspace">
      <header class="topbar">
        <button v-if="showBack" class="back-btn" title="返回历史任务" @click="goBack">
          <svg viewBox="0 0 16 16" width="15" height="15" fill="none" stroke="currentColor"
               stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M10.5 3.5L6 8l4.5 4.5" />
          </svg>
        </button>
        <h1 class="page-title">{{ pageTitle }}</h1>

        <div v-if="isChat" class="topbar-actions">
          <span v-if="chatState.session" class="usage-text mono">
            {{ format(chatState.session.tokenUsed) }} / {{ format(chatState.session.maxTokens) }} tokens
            · {{ chatState.session.messageCount }}/{{ chatState.session.maxMessages }} 条
          </span>
        </div>
      </header>
      <main class="content" :class="{ 'content-chat': isChat }">
        <router-view />
      </main>

    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useChatState } from './composables/chatSession'
import { ElMessage, ElMessageBox } from 'element-plus'
import UsageSummaryDialog from './components/UsageSummaryDialog.vue'
import { deleteChatSession, listChatSessions, renameChatTitle } from './api/chat'

const route = useRoute()
const router = useRouter()
const chatState = useChatState()

const isChat = computed(() => route.path.startsWith('/chat'))

chatState.refreshSessions = loadChatSessions

function format(value) {
  return Number(value || 0).toLocaleString('zh-CN')
}
const usageOpen = ref(false)

const canStartNew = computed(() => {
  const session = chatState.session
  return !session || (session.messageCount || 0) > 0
})

async function loadChatSessions() {
  chatState.sessions = await listChatSessions()
}

function startNewChat() {
  if (!canStartNew.value || !chatState.newSession) {
    return
  }
  chatState.newSession()
}

function selectSession(id) {
  if (chatState.switchTo) {
    chatState.switchTo(id)
  }
}

async function renameSession(item) {
  let title
  try {
    const result = await ElMessageBox.prompt('输入新的标题', '重命名对话', {
      inputValue: item.title,
      inputValidator: (value) => (value && value.trim() ? true : '标题不能为空'),
      confirmButtonText: '确认',
      cancelButtonText: '取消'
    })
    title = result.value.trim()
  } catch (error) {
    return
  }
  await renameChatTitle(item.id, title)
  await loadChatSessions()
  if (chatState.session && chatState.session.id === item.id) {
    chatState.session = { ...chatState.session, title }
  }
  ElMessage.success('标题已修改')
}

async function removeSession(item) {
  try {
    await ElMessageBox.confirm(`删除后不可恢复，确认删除「${item.title}」？`, '删除对话', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch (error) {
    return
  }
  await deleteChatSession(item.id)
  ElMessage.success('对话已删除')
  if (chatState.session && chatState.session.id === item.id && chatState.newSession) {
    chatState.newSession()
  }
  await loadChatSessions()
}

watch(isChat, (value) => {
  if (value) {
    loadChatSessions()
  }
})

const activeMenu = computed(() => {
  if (route.path.startsWith('/history')) {
    return '/history'
  }
  if (route.path.startsWith('/chat')) {
    return '/chat'
  }
  // 从历史列表进入详情时，菜单仍停留在历史任务
  return route.query.from === 'history' ? '/history' : '/'
})

const showBack = computed(() => Boolean(route.params.id) && route.query.from === 'history')

function goBack() {
  router.push('/history')
}

const pageTitle = computed(() => {
  if (route.path.startsWith('/history')) {
    return '历史任务'
  }
  if (route.path.startsWith('/chat')) {
    return '报告解读'
  }
  return route.params.id ? `任务详情 #${route.params.id}` : '分析工作台'
})
</script>

<style scoped>
.shell {
  position: relative;
  display: flex;
  height: 100%;
}

.side {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  width: 232px;
  flex-shrink: 0;
  background: var(--color-bg-soft);
  border-right: 1px solid var(--color-border);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 22px 24px 20px;
  border-bottom: 1px solid var(--color-border);
}

.brand-mark {
  width: 14px;
  height: 14px;
  background: var(--color-accent);
  border-radius: 2px;
  box-shadow: 0 0 0 4px var(--color-accent-soft);
}

.brand-name {
  font-family: var(--font-display);
  font-size: 30px;
  letter-spacing: 0.08em;
  line-height: 1;
  color: var(--color-text);
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--space-4) var(--space-3);
}

.nav-item {
  position: relative;
  padding: 11px 14px;
  border-radius: var(--radius-md);
  color: var(--color-muted);
  font-size: var(--fs-base);
  text-decoration: none;
  transition: background var(--dur-fast) var(--ease-out), color var(--dur-fast) var(--ease-out);
}

.nav-item:hover {
  background: var(--color-surface-2);
  color: var(--color-text);
}

.nav-item.active {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.nav-item.active::before {
  content: '';
  position: absolute;
  left: -12px;
  top: 12px;
  bottom: 12px;
  width: 2px;
  background: var(--color-accent);
}

.side-foot {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: auto;
  padding: 12px;
  border-top: 1px solid var(--color-border);
  box-sizing: border-box;
}

.chat-list {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  padding: 0 12px 8px;
  overflow-y: auto;
}

.chat-new {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  padding: 8px 12px;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-soft);
  font-size: var(--fs-xs);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), border-color var(--dur-fast) var(--ease-out);
}

.chat-new:hover:not(:disabled) {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.chat-new:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.chat-items {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 8px;
}

.chat-item {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 6px 8px;
  border-radius: var(--radius-md);
}

.chat-item:hover {
  background: var(--color-surface-2);
}

.chat-item.on {
  background: var(--color-accent-soft);
}

.chat-title {
  flex: 1;
  min-width: 0;
  padding: 2px 0;
  border: none;
  background: transparent;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  text-align: left;
  font-size: var(--fs-xs);
  color: var(--color-text-soft);
  cursor: pointer;
}

.chat-item.on .chat-title {
  color: var(--color-accent);
  font-weight: 600;
}

.chat-icon {
  flex: none;
  width: 20px;
  height: 20px;
  padding: 0;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-muted);
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
  opacity: 0;
}

.chat-item:hover .chat-icon {
  opacity: 1;
}

.chat-icon:hover {
  color: var(--color-accent);
  background: rgba(220, 38, 38, 0.08);
}

.chat-empty {
  padding: 12px;
  text-align: center;
  font-size: 11px;
  color: var(--color-muted);
}

.usage-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-text-soft);
  font-size: var(--fs-sm);
  text-align: left;
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), border-color var(--dur-fast) var(--ease-out),
    background var(--dur-fast) var(--ease-out);
}

.usage-entry:hover {
  color: var(--color-accent);
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
}

.side-meta {
  padding: 4px 12px 2px;
  font-size: 11px;
  color: var(--color-muted);
  white-space: nowrap;
}

.divider {
  width: 1px;
  height: 10px;
  background: var(--color-border-strong);
}

.workspace {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  height: 64px;
  padding: 0 var(--space-6);
  border-bottom: 1px solid var(--color-border);
  background: rgba(255, 255, 255, 0.8);
  backdrop-filter: blur(8px);
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-left: auto;
}

.usage-text {
  font-size: 12px;
  color: var(--color-muted);
}

.ghost-btn {
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-soft);
  font-size: 12px;
  cursor: pointer;
}

.ghost-btn:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.new-chat {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-accent);
  font-size: var(--fs-sm);
  font-weight: 600;
  cursor: pointer;
}

.new-chat:disabled {
  color: var(--color-muted);
  cursor: not-allowed;
}

.back-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  margin-right: 8px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-soft);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), border-color var(--dur-fast) var(--ease-out);
}

.back-btn:hover {
  color: var(--color-accent);
  border-color: var(--color-accent);
}

.page-title {
  font-size: var(--fs-md);
  font-weight: 700;
}

.content {
  flex: 1;
  padding: var(--space-5) var(--space-6) var(--space-7);
  overflow-y: auto;
}

/* 对话页自己管理滚动与内边距 */
.content-chat {
  padding: 0;
  overflow: hidden;
}
</style>
