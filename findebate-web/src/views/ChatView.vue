<template>
  <div class="chat">
    <div ref="listRef" class="messages-scroll">
      <div class="thread-messages">
      <div v-if="!messages.length" class="empty">
        <p class="empty-title">选择报告，开始提问</p>
        <p class="empty-desc">可以同时选择多份报告做对比，最多 5 份</p>
        <div class="suggests">
          <button v-for="item in suggests" :key="item" class="suggest" @click="draft = item">
            {{ item }}
          </button>
        </div>
      </div>

      <div v-for="(item, index) in messages" :key="index" class="msg" :class="item.role">
        <div class="bubble">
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

      <p v-if="compressed" class="compress-note">较早的对话已压缩为摘要，历史消息仍可在上方回看</p>
          <p v-if="error" class="error">{{ error }}</p>
        </div>
      </div>

      <div class="composer-wrap">
        <div class="composer">
      <div v-if="selected.length" class="refs">
        <span v-for="item in selected" :key="item.taskId" class="ref-chip">
          {{ item.companyName || item.taskName }}
          <button aria-label="移除" @click="removeRef(item.taskId)">×</button>
        </span>
      </div>

      <div class="box">
        <textarea ref="inputRef" v-model="draft" class="input" rows="1" maxlength="500"
                  :disabled="exhausted"
                  placeholder="选择报告后，输入你的问题…"
                  @input="autoGrow"
                  @keydown.enter.exact="onEnter"></textarea>

        <div class="box-foot">
          <div class="picker">
            <button class="icon-btn" :class="{ on: selected.length }"
                    :disabled="selected.length >= MAX_REPORTS"
                    :title="`选择报告（${selected.length}/${MAX_REPORTS}）`" @click="togglePicker">
              <svg viewBox="0 0 16 16" width="15" height="15" fill="none" stroke="currentColor"
                   stroke-width="1.6" stroke-linecap="round" aria-hidden="true">
                <path d="M8 3v10M3 8h10" />
              </svg>
            </button>
            <span class="pick-hint">报告 {{ selected.length }}/{{ MAX_REPORTS }}</span>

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

          <el-popover placement="top-start" :width="300" trigger="click">
            <template #reference>
              <button class="gen-btn" :class="{ on: gen.state.thinking }" type="button">
                {{ genLabel }}
              </button>
            </template>
            <div class="gen-panel">
              <div class="gen-row">
                <span class="gen-label">思考模式</span>
                <el-switch :model-value="gen.state.thinking" @update:model-value="gen.setThinking" />
              </div>
              <div class="gen-row">
                <span class="gen-label">输出上限</span>
                <el-radio-group :model-value="gen.state.level" size="small"
                                @update:model-value="gen.setLevel">
                  <el-radio-button v-for="item in OUTPUT_LEVELS" :key="item.value" :label="item.value">
                    {{ item.label }}
                  </el-radio-button>
                </el-radio-group>
              </div>
              <p class="gen-tip">解读回答：{{ levelHint(gen.state, 'chat') }}</p>
              <p class="gen-tip">设置从下一条回答起生效；开启思考后首字会更慢，思考内容不展示。</p>
            </div>
          </el-popover>

          <span v-if="exhausted" class="hint">额度已用完，请新建对话</span>
          <button class="send" :disabled="!canSend" title="发送" @click="submit">
            <svg v-if="!sending" viewBox="0 0 16 16" width="15" height="15" fill="none"
                 stroke="currentColor" stroke-width="1.6" stroke-linecap="round"
                 stroke-linejoin="round" aria-hidden="true">
              <path d="M2.5 8h11M9 3.5L13.5 8 9 12.5" />
            </svg>
            <span v-else class="sending-dot"></span>
          </button>
        </div>
        </div>
        </div>
      </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  createChatSession,
  getChatMessages,
  getChatSession,
  listChatReports,
  sendChatMessage
} from '../api/chat'
import { useChatState } from '../composables/chatSession'
import { OUTPUT_LEVELS, levelHint, useGeneration } from '../composables/useGeneration'

const MAX_REPORTS = 5
const SESSION_KEY = 'findebate.chat.session'
const MAX_INPUT_HEIGHT = 176

const session = ref(null)
const messages = ref([])
const reports = ref([])
const selected = ref([])
const draft = ref('')
const keyword = ref('')
const pickerOpen = ref(false)
const sending = ref(false)
const compressed = ref(false)
const error = ref('')
const listRef = ref(null)
const inputRef = ref(null)
const route = useRoute()
const chatState = useChatState()
const gen = useGeneration('chat')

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

//本会话曾带报告提问过，后续追问可以不再选择
const reportProvided = computed(() => messages.value.some(
  (item) => item.role === 'user' && item.referTaskIds
))

const genLabel = computed(() => {
  const label = levelHint(gen.state, 'chat').split(' · ')[0]
  return gen.state.thinking ? `${label} · 思考` : label
})

const canSend = computed(() => Boolean(draft.value.trim())
  && (selected.value.length > 0 || reportProvided.value)
  && !sending.value && !exhausted.value)

watch(session, (value) => {
  chatState.session = value
  compressed.value = Boolean(value && value.compressed)
}, { immediate: true })

watch(sending, (value) => {
  chatState.sending = value
})

watch(draft, () => {
  nextTick(autoGrow)
})

onMounted(async () => {
  chatState.newSession = newSession
  chatState.switchTo = switchSession
  await loadReports()
  const saved = localStorage.getItem(SESSION_KEY)
  if (saved) {
    try {
      session.value = await getChatSession(saved)
      messages.value = await getChatMessages(saved)
      await nextTick()
      autoGrow()
      return
    } catch (e) {
      localStorage.removeItem(SESSION_KEY)
    }
  }
  await newSession()
  //从报告页跳转过来时预选报告，需放在会话初始化之后，避免被清空
  applyPreset()
  await nextTick()
  autoGrow()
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

async function switchSession(id) {
  if (!id) {
    return
  }
  session.value = await getChatSession(id)
  localStorage.setItem(SESSION_KEY, String(id))
  messages.value = await getChatMessages(id)
  selected.value = []
  draft.value = ''
  error.value = ''
  await nextTick()
  autoGrow()
  scrollToBottom()
}

async function newSession() {
  session.value = await createChatSession()
  localStorage.setItem(SESSION_KEY, String(session.value.id))
  messages.value = []
  selected.value = []
  draft.value = ''
  error.value = ''
  await nextTick()
  autoGrow()
  if (chatState.refreshSessions) {
    chatState.refreshSessions()
  }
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

/**
 * 输入框随内容行数增高，达到上限后内部滚动。
 */
function autoGrow() {
  const element = inputRef.value
  if (!element) {
    return
  }
  element.style.height = 'auto'
  element.style.height = `${Math.min(element.scrollHeight, MAX_INPUT_HEIGHT)}px`
  element.style.overflowY = element.scrollHeight > MAX_INPUT_HEIGHT ? 'auto' : 'hidden'
}

/**
 * 回车发送；回答中或不可发送时保留换行。
 *
 * @param {KeyboardEvent} event 键盘事件
 */
function onEnter(event) {
  if (!canSend.value) {
    return
  }
  event.preventDefault()
  submit()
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
    const response = await sendChatMessage({
      sessionId: session.value.id,
      content,
      taskIds,
      thinking: gen.state.thinking,
      level: gen.state.level
    })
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
    if (payload.compressed) {
      compressed.value = true
    }
    if (session.value) {
      session.value.tokenUsed = payload.sessionTokens
      session.value.messageCount = payload.sessionMessages
    }
    //标题在首轮生成，刷新侧栏列表
    if (chatState.refreshSessions) {
      chatState.refreshSessions()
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
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.messages-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  scrollbar-width: thin;
  scrollbar-color: rgba(28, 25, 23, 0.25) transparent;
}

/* 细滑块贴右侧，轨道与页面同色 */
.messages-scroll::-webkit-scrollbar {
  width: 8px;
}

.messages-scroll::-webkit-scrollbar-track {
  background: transparent;
}

.messages-scroll::-webkit-scrollbar-thumb {
  border-radius: 999px;
  background: rgba(28, 25, 23, 0.22);
}

.messages-scroll::-webkit-scrollbar-thumb:hover {
  background: rgba(28, 25, 23, 0.38);
}

.thread-messages {
  display: flex;
  flex-direction: column;
  gap: 30px;
  width: 100%;
  max-width: 820px;
  /* 撑满滚动区，空态才能垂直居中 */
  min-height: 100%;
  margin: 0 auto;
  padding: var(--space-5) 8px var(--space-5);
  box-sizing: border-box;
}

.empty {
  margin: auto;
  text-align: center;
}

.empty-title {
  margin: 0 0 6px;
  font-size: 15px;
  color: var(--color-text-soft);
}

.empty-desc {
  margin: 0;
  font-size: 12px;
  color: var(--color-muted);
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
  background: rgba(255, 255, 255, 0.6);
  font-size: 12px;
  color: var(--color-text-soft);
  cursor: pointer;
  transition: border-color var(--dur-fast) var(--ease-out), color var(--dur-fast) var(--ease-out);
}

.suggest:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.msg {
  display: flex;
}

.msg.user {
  justify-content: flex-end;
}

.msg.user .bubble {
  max-width: 82%;
}

/* 助手直接写在背景上，占满列宽，右边界与用户气泡一致 */
.msg.assistant {
  width: 100%;
}

.bubble {
  padding: 11px 15px;
  border-radius: 16px;
  background: var(--color-accent-soft);
}

.msg.user .bubble {
  border-radius: 16px;
}

.msg.assistant .bubble {
  width: 100%;
  padding: 0;
  border-radius: 0;
  background: transparent;
}

.content {
  margin: 0;
  font-size: 15px;
  line-height: 1.85;
  color: var(--color-text);
  white-space: pre-wrap;
  word-break: break-word;
}

.cursor {
  display: inline-block;
  width: 6px;
  height: 15px;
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
  background: rgba(28, 25, 23, 0.05);
  font-size: 11px;
  color: var(--color-muted);
}

.error {
  margin: 0;
  font-size: var(--fs-xs);
  color: var(--color-accent-strong);
}

.gen-btn {
  padding: 3px 10px;
  border: 1px solid var(--color-border-strong);
  border-radius: 999px;
  background: transparent;
  font-size: 12px;
  color: var(--color-text-soft);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), border-color var(--dur-fast) var(--ease-out);
}

.gen-btn:hover,
.gen-btn.on {
  color: var(--color-accent);
  border-color: var(--color-accent);
}

.gen-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.gen-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.gen-label {
  font-size: 13px;
  color: var(--color-text-soft);
}

.gen-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-muted);
}

.compress-note {
  margin: 0;
  font-size: 12px;
  color: var(--color-muted);
  text-align: center;
}

.composer-wrap {
  flex: none;
}

.composer {
  width: 100%;
  max-width: 820px;
  margin: 0 auto;
  padding: 0 8px var(--space-4);
}

.refs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
  padding: 0 4px;
}

.ref-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 9px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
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

.box {
  padding: 12px 14px 10px;
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: var(--color-surface);
  box-shadow: 0 6px 20px rgba(28, 25, 23, 0.05);
}

.input {
  display: block;
  width: 100%;
  min-height: 24px;
  max-height: 176px;
  padding: 0;
  border: none;
  outline: none;
  background: transparent;
  font-family: var(--font-body);
  font-size: var(--fs-base);
  line-height: 24px;
  color: var(--color-text);
  resize: none;
  overflow: hidden;
  scrollbar-width: thin;
}

.input::placeholder {
  color: var(--color-muted);
}

.box-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.picker {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
}

.icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid var(--color-border-strong);
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-soft);
  cursor: pointer;
  transition: color var(--dur-fast) var(--ease-out), border-color var(--dur-fast) var(--ease-out);
}

.icon-btn:hover:not(:disabled) {
  color: var(--color-accent);
  border-color: var(--color-accent);
}

.icon-btn.on {
  color: var(--color-accent);
  border-color: var(--color-accent);
}

.icon-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.pick-hint {
  font-size: 12px;
  color: var(--color-muted);
}

.picker-pop {
  position: absolute;
  bottom: 40px;
  left: 0;
  width: 340px;
  padding: 10px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
  box-shadow: 0 10px 28px rgba(28, 25, 23, 0.12);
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

.hint {
  font-size: 12px;
  color: var(--color-muted);
}

.send {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  margin-left: auto;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: var(--color-accent);
  color: var(--color-on-accent);
  cursor: pointer;
  transition: background var(--dur-fast) var(--ease-out), opacity var(--dur-fast) var(--ease-out);
}

.send:hover:not(:disabled) {
  background: var(--color-accent-strong);
}

.send:disabled {
  background: var(--color-surface-3);
  color: var(--color-muted);
  cursor: not-allowed;
}

.sending-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  animation: pulse 1s ease-in-out infinite;
}

@keyframes pulse {
  50% {
    opacity: 0.3;
  }
}

@media (max-width: 720px) {
  .msg {
    max-width: 92%;
  }
}
</style>
