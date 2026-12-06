import { reactive } from 'vue'

/**
 * 对话会话的跨组件状态：顶栏展示用量与「新对话」，页面负责维护数据。
 */
const chatState = reactive({
  session: null,
  sending: false,
  newSession: null,
  switchTo: null,
  sessions: [],
  refreshSessions: null
})

/**
 * 获取对话会话状态。
 *
 * @returns {object} 响应式状态
 */
export function useChatState() {
  return chatState
}
