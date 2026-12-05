<template>
  <div class="chat">
    <section class="panel chat-panel">
      <header class="chat-head">
        <span class="section-title">报告对话</span>
        <span v-if="session" class="hint mono">
          {{ format(session.tokenUsed) }} / {{ format(session.maxTokens) }} tokens ·
          {{ session.messageCount }}/{{ session.maxMessages }} 条
        </span>
        <el-button link type="primary" :disabled="sending" @click="newSession">新对话</el-button>
      </header>

      <div ref="listRef" class="messages">
        <div v-if="!messages.length" class="empty">
          <p class="empty-title">选择报告，开始提问</p>
          <p class="hint">可以同时选择多份报告做对比，最多 5 份</p>
          <div class="suggests">
            <button v-for="item in suggests" :key="item" class="suggest" @click="draft = item">
              {{ item }}
            </button>
          </div>
        </div>

        <div v-for="(item, index) in messages" :key="index" class="msg" :class="item.role">
          <div class="bubble">
            <span class="role">{{ item.role === 'user' ? '你' : '助手' }}</span>
            <p class="content">
              {{ item.content }}<span v-if="item.streaming" class="cursor" aria-hidden="true"></span>
            </p>
            <div v-if="item.referTaskIds" class="msg-refs">
              <span v-for="id in parseIds(item.referTaskIds)" :key="id" class="ref-tag">
                {{ reportName(id) }}
              </span>
            </div>
          </div>
        </div>

        <p v-if="error" class="error">{{ error }}</p>
      </div>

      <div class="composer">
        <div v-if="selected.length" class="refs">
          <span v-for="item in selected" :key="item.taskId" class="ref-chip">
            {{ item.companyName || item.taskName }}
            <button :disabled="sending" aria-label="移除" @click="removeRef(item.taskId)">×</button>
          </span>
        </div>

        <el-input v-model="draft" type="textarea" :rows="3" maxlength="500" show-word-limit
                  class="input" :disabled="sending || exhausted"
                  placeholder="输入问题，先从下方选择要引用的报告…"
                  @keydown.enter.exact.prevent="submit" />

        <div class="composer-foot">
          <div class="picker">
            <button class="pick-btn" :disabled="sending || selected.length >= MAX_REPORTS" @click="togglePicker">
              <svg viewBox="0 0 16 16" width="13" height="13" fill="none" stroke="currentColor"
                   stroke-width="1.6" stroke-linecap="round" aria-hidden="true">
                <path d="M8 3v10M3 8h10" />
              </svg>
              报告
              <span class="count mono">{{ selected.length }}/{{ MAX_REPORTS }}</span>
            </button>

            <div v-if="pickerOpen" class="picker-pop">
              <el-input v-model="keyword" size="small" clearable placeholder="搜索任务名、公司或代码"
                        @input="loadReports" />
              <ul class="report-list">
                <li v-for="item in reports" :key="item.taskId" class="report-item"
                    :class="{ chosen: isChosen(item.taskId) }" @click="pick(item)">
                  <span class="r-name">{{ item.taskName }}</span>
                  <span class="r-meta">{{ item.companyCode }} {{ item.companyName }}</span>
                  <span class="r-conclusion">{{ item.conclusionName || '-' }}</span>
                </li>
                <li v-if="!reports.length" class="report-empty">没有匹配的报告</li>
              </ul>
            </div>
          </div>

          <span v-if="exhausted" class="hint">额度已用完，请新建对话</span>
          <el-button type="primary" :loading="sending" :disabled="!canSend" @click="submit">发送</el-button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  createChatSession,
  getChatMessages,
  getChatSession,
  listChatReports,
  sendChatMessage
} from '../api/chat'

const MAX_REPORTS = 5
const SESSION_KEY = 'findebate.chat.session'

const session = ref(null)
const messages = ref([])
const reports = ref([])
const selected = ref([])
const draft = ref('')
const keyword = ref('')
const pickerOpen = ref(false)
const sending = ref(false)
const error = ref('')
const listRef = ref(null)
const route = useRoute()

const suggests = [
  '这两份报告的结论差在哪？',
  '报告里的保守档是怎么算出来的？',
  '报告认为最大的风险是什么？'
]

const exhausted = computed(() => {
  if (!session.value) {
    return false
  }
  return session.value.tokenUsed >= session.value.maxTokens
    || session.value.messageCount + 2 > session.value.maxMessages
})

const canSend = computed(() => Boolean(draft.value.trim()) && selected.value.length > 0
  && !sending.value && !exhausted.value)

onMounted(async () => {
  await loadReports()
  const saved = localStorage.getItem(SESSION_KEY)
  if (saved) {
    try {
      session.value = await getChatSession(saved)
      messages.value = await getChatMessages(saved)
      return
    } catch (e) {
      localStorage.removeItem(SESSION_KEY)
    }
  }
  await newSession()
  //从报告页跳转过来时预选报告，需放在会话初始化之后，避免被清空
  applyPreset()
})

function applyPreset() {
  const preset = Number(route.query.report)
  if (!preset) {
    return
  }
  const found = reports.value.find((item) => Number(item.taskId) === preset)
  if (found) {
    selected.value = [found]
  }
}

async function newSession() {
  session.value = await createChatSession()
  localStorage.setItem(SESSION_KEY, String(session.value.id))
  messages.value = []
  selected.value = []
  draft.value = ''
  error.value = ''
}

async function loadReports() {
  reports.value = await listChatReports(keyword.value.trim())
}

function togglePicker() {
  pickerOpen.value = !pickerOpen.value
  if (pickerOpen.value) {
    loadReports()
  }
}

function isChosen(taskId) {
  return selected.value.some((item) => item.taskId === taskId)
}

function pick(item) {
  if (isChosen(item.taskId)) {
    removeRef(item.taskId)
    return
  }
  if (selected.value.length >= MAX_REPORTS) {
    return
  }
  selected.value.push(item)
  pickerOpen.value = false
}

function removeRef(taskId) {
  selected.value = selected.value.filter((item) => item.taskId !== taskId)
}

function parseIds(text) {
  return String(text || '').split(',').filter(Boolean)
}

function reportName(taskId) {
  const found = reports.value.find((item) => String(item.taskId) === String(taskId))
  if (found) {
    return found.companyName || found.taskName
  }
  return `报告#${taskId}`
}

async function submit() {
  if (!canSend.value) {
    return
  }
  const content = draft.value.trim()
  const taskIds = selected.value.map((item) => item.taskId)
  error.value = ''
  pickerOpen.value = false

  messages.value.push({ role: 'user', content, referTaskIds: taskIds.join(',') })
  const assistant = { role: 'assistant', content: '', streaming: true, referTaskIds: '' }
  messages.value.push(assistant)
  draft.value = ''
  selected.value = []
  sending.value = true
  scrollToBottom()

  try {
    const response = await sendChatMessage({ sessionId: session.value.id, content, taskIds })
    if (!response.ok) {
      throw new Error(`请求失败：${response.status}`)
    }
    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    while (true) {
      const { value, done } = await reader.read()
      if (done) {
        break
      }
      buffer += decoder.decode(value, { stream: true })
      let index
      while ((index = buffer.indexOf('\n\n')) >= 0) {
        const frame = buffer.slice(0, index)
        buffer = buffer.slice(index + 2)
        handleFrame(frame, assistant)
      }
    }
  } catch (e) {
    assistant.streaming = false
    assistant.content = assistant.content || '回答失败，请重试'
    error.value = e.message
  } finally {
    assistant.streaming = false
    sending.value = false
    if (session.value) {
      session.value = await getChatSession(session.value.id)
    }
    scrollToBottom()
  }
}

function handleFrame(frame, assistant) {
  let event = 'message'
  let data = ''
  frame.split('\n').forEach((line) => {
    if (line.startsWith('event:')) {
      event = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      data = line.slice(5).trim()
    }
  })
  if (!data) {
    return
  }
  let body
  try {
    body = JSON.parse(data)
  } catch (e) {
    return
  }
  const payload = body.data || {}
  if (event === 'chat_delta') {
    assistant.content += payload.text || ''
    scrollToBottom()
  } else if (event === 'chat_done') {
    assistant.streaming = false
    if (session.value) {
      session.value.tokenUsed = payload.sessionTokens
      session.value.messageCount = payload.sessionMessages
    }
  } else if (event === 'error') {
    assistant.streaming = false
    error.value = payload.message || '回答失败'
  }
}

function scrollToBottom() {
  nextTick(() => {
    if (listRef.value) {
      listRef.value.scrollTop = listRef.value.scrollHeight
    }
  })
}

function format(value) {
  return Number(value || 0).toLocaleString('zh-CN')
}
</script>

<style scoped>
.chat {
  display: flex;
  height: 100%;
}

.chat-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  padding: 0;
  overflow: hidden;
}

.chat-head {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border);
}

.chat-head .hint {
  margin-left: auto;
  font-size: 11px;
}

.messages {
  flex: 1;
  overflow-y: auto;
  padding: var(--space-5);
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.empty {
  margin: auto;
  text-align: center;
}

.empty-title {
  margin: 0 0 6px;
  font-size: 15px;
  color: var(--color-text);
}

.suggests {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-top: var(--space-4);
}

.suggest {
  padding: 6px 12px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  font-size: 12px;
  color: var(--color-text-soft);
  cursor: pointer;
}

.suggest:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.msg {
  display: flex;
  max-width: 82%;
}

.msg.user {
  align-self: flex-end;
}

.msg.assistant {
  align-self: flex-start;
}

.bubble {
  padding: 12px 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
}

.msg.user .bubble {
  border-color: var(--color-accent-soft);
  background: var(--color-accent-soft);
}

.role {
  display: block;
  margin-bottom: 4px;
  font-size: 11px;
  color: var(--color-muted);
}

.content {
  margin: 0;
  font-size: var(--fs-sm);
  line-height: 1.75;
  color: var(--color-text);
  white-space: pre-wrap;
  word-break: break-word;
}

.cursor {
  display: inline-block;
  width: 6px;
  height: 14px;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--color-accent);
  animation: blink 1s step-end infinite;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

.msg-refs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.ref-tag {
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--color-surface-2);
  font-size: 11px;
  color: var(--color-muted);
}

.error {
  margin: 0;
  font-size: var(--fs-xs);
  color: var(--color-accent-strong);
}

.composer {
  padding: var(--space-3) var(--space-5) var(--space-4);
  border-top: 1px solid var(--color-border);
}

.refs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.ref-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 8px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  font-size: 12px;
  color: var(--color-text-soft);
}

.ref-chip button {
  border: none;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  font-size: 13px;
  line-height: 1;
}

.ref-chip button:hover {
  color: var(--color-accent);
}

.composer-foot {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-top: 10px;
}

.picker {
  position: relative;
}

.pick-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  font-size: 12px;
  color: var(--color-text-soft);
  cursor: pointer;
}

.pick-btn:hover:not(:disabled) {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.pick-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.count {
  color: var(--color-muted);
}

.picker-pop {
  position: absolute;
  bottom: 40px;
  left: 0;
  width: 340px;
  padding: 10px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-surface);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.08);
  z-index: 20;
}

.report-list {
  max-height: 240px;
  margin: 8px 0 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.report-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
}

.report-item:hover {
  background: var(--color-surface-2);
}

.report-item.chosen {
  opacity: 0.45;
}

.r-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.r-meta {
  font-size: 11px;
  color: var(--color-muted);
}

.r-conclusion {
  font-size: 11px;
  color: var(--color-accent-strong);
}

.report-empty {
  padding: 12px 8px;
  font-size: 12px;
  color: var(--color-muted);
}

.composer-foot .el-button {
  margin-left: auto;
}

@media (max-width: 720px) {
  .msg {
    max-width: 100%;
  }
}
</style>
