import { ref } from 'vue'

/**
 * SSE 流解析，负责分帧、事件分发与中断控制。
 *
 * @returns {{ streaming: import('vue').Ref<boolean>, start: Function, stop: Function }}
 */
export function useAnalysisStream() {
  const streaming = ref(false)
  let controller = null

  async function start(taskId, handlers = {}) {
    stop()
    controller = new AbortController()
    streaming.value = true
    const options = handlers.options || {}
    try {
      const response = await fetch(`/api/v1/analysis/tasks/${taskId}/run`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
        body: JSON.stringify({
          thinking: Boolean(options.thinking),
          level: options.level || 'MID'
        }),
        signal: controller.signal
      })
      if (!response.ok || !response.body) {
        const body = await response.json().catch(() => null)
        throw new Error(body?.message || `启动失败：${response.status}`)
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
          dispatch(frame, handlers)
        }
      }
    } catch (error) {
      if (error.name !== 'AbortError') {
        handlers.onError?.(error)
      }
    } finally {
      streaming.value = false
      controller = null
    }
  }

  function stop() {
    if (controller) {
      controller.abort()
    }
    controller = null
    streaming.value = false
  }

  function dispatch(frame, handlers) {
    let eventName = 'message'
    const dataLines = []
    frame.split('\n').forEach((line) => {
      if (line.startsWith('event:')) {
        eventName = line.slice(6).trim()
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trim())
      }
    })
    if (dataLines.length === 0) {
      return
    }
    let payload
    try {
      payload = JSON.parse(dataLines.join('\n'))
    } catch (error) {
      return
    }
    handlers.onEvent?.(eventName, payload)
  }

  return { streaming, start, stop }
}
