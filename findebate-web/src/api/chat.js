import request from './request'

/**
 * 查询可引用的报告。
 *
 * @param {string} keyword 关键词，可为空
 * @returns {Promise<Array>} 报告列表
 */
export function listChatReports(keyword = '') {
  return request.get('/chat/reports', { params: keyword ? { keyword } : {} })
}

/**
 * 新建会话。
 *
 * @returns {Promise<Object>} 会话信息
 */
export function createChatSession() {
  return request.post('/chat/sessions')
}

/**
 * 查询会话信息。
 *
 * @param {number|string} id 会话主键
 * @returns {Promise<Object>} 会话信息
 */
export function getChatSession(id) {
  return request.get(`/chat/sessions/${id}`)
}

/**
 * 查询会话消息。
 *
 * @param {number|string} sessionId 会话主键
 * @returns {Promise<Array>} 消息列表
 */
export function getChatMessages(sessionId) {
  return request.get('/chat/messages', { params: { sessionId } })
}

/**
 * 发送一轮提问，返回原始响应以便逐帧解析。
 *
 * @param {{sessionId:number, content:string, taskIds:number[], thinking?:boolean, level?:string}} payload 请求体
 * @returns {Promise<Response>} fetch 响应
 */
export function sendChatMessage(payload) {
  return fetch('/api/v1/chat/messages', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  })
}

/**
 * 查询最近的会话列表。
 *
 * @returns {Promise<Array>} 会话列表
 */
export function listChatSessions() {
  return request.get('/chat/sessions')
}

/**
 * 删除会话及其消息。
 *
 * @param {number|string} id 会话主键
 * @returns {Promise<void>}
 */
export function deleteChatSession(id) {
  return request.delete(`/chat/sessions/${id}`)
}

/**
 * 修改会话标题。
 *
 * @param {number|string} id 会话主键
 * @param {string} title 新标题
 * @returns {Promise<Object>} 更新后的会话
 */
export function renameChatTitle(id, title) {
  return request.put(`/chat/sessions/${id}/title`, { title })
}
