import { reactive, watch } from 'vue'

/**
 * 输出档位，与后端 OutputLevel 一一对应。
 */
export const OUTPUT_LEVELS = [
  { value: 'LOW', label: '精简', analysis: [800, 500, 1800], chat: 700 },
  { value: 'MID', label: '标准', analysis: [1200, 800, 2800], chat: 1000 },
  { value: 'HIGH', label: '充足', analysis: [2000, 1200, 3600], chat: 1400 }
]

/**
 * 思考模式下输出上限的放大倍数，与后端保持一致。
 */
const THINKING_MULTIPLIER = 2

const DEFAULT_SETTINGS = { thinking: false, level: 'MID' }

/**
 * 读取本地保存的生成参数。
 *
 * @param {string} key 存储键名
 * @returns {{thinking: boolean, level: string}} 生成参数
 */
function load(key) {
  try {
    const raw = localStorage.getItem(`findebate.generation.${key}`)
    if (!raw) {
      return { ...DEFAULT_SETTINGS }
    }
    const parsed = JSON.parse(raw)
    const level = OUTPUT_LEVELS.some((item) => item.value === parsed.level) ? parsed.level : 'MID'
    return { thinking: Boolean(parsed.thinking) && level !== 'LOW', level }
  } catch (e) {
    return { ...DEFAULT_SETTINGS }
  }
}

/**
 * 生成参数状态，按页面记忆并持久化到本地。
 *
 * @param {string} key 存储键名，如 analysis / chat
 * @returns {{state: object, setThinking: Function, setLevel: Function}}
 */
export function useGeneration(key) {
  const state = reactive(load(key))

  function persist() {
    localStorage.setItem(`findebate.generation.${key}`, JSON.stringify({
      thinking: state.thinking,
      level: state.level
    }))
  }

  /**
   * 切换思考模式；关闭思考时保持当前档位。
   *
   * @param {boolean} value 是否开启
   */
  function setThinking(value) {
    state.thinking = Boolean(value)
    //精简档放不下思考内容，开启时自动抬到标准档
    if (state.thinking && state.level === 'LOW') {
      state.level = 'MID'
    }
    persist()
  }

  /**
   * 切换输出档位；选精简档时关闭思考。
   *
   * @param {string} value 档位
   */
  function setLevel(value) {
    state.level = value
    if (value === 'LOW') {
      state.thinking = false
    }
    persist()
  }

  watch(state, persist, { deep: true })

  return { state, setThinking, setLevel }
}

/**
 * 当前档位的简短说明。
 *
 * @param {object} state 生成参数
 * @param {string} scope analysis 或 chat
 * @returns {string} 说明文字
 */
export function levelHint(state, scope) {
  const found = OUTPUT_LEVELS.find((item) => item.value === state.level)
  if (!found) {
    return ''
  }
  const factor = state.thinking ? THINKING_MULTIPLIER : 1
  if (scope === 'chat') {
    return `${found.label} · ${found.chat * factor} tokens`
  }
  return `${found.label} · ${found.analysis.map((value) => value * factor).join(' / ')}`
}
