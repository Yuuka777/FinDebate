import request from './request'

/**
 * 创建分析任务。
 *
 * @param {{ companyCode: string }} data 创建请求
 * @returns {Promise<Object>} 新建任务
 */
export function createTask(data) {
  return request.post('/analysis/tasks', data)
}

/**
 * 查询任务详情。
 *
 * @param {number|string} id 任务主键
 * @returns {Promise<Object>} 任务详情
 */
export function getTask(id) {
  return request.get(`/analysis/tasks/${id}`)
}

/**
 * 分页查询任务列表。
 *
 * @param {Object} params 查询条件与分页参数
 * @returns {Promise<Object>} 分页结果
 */
export function pageTasks(params) {
  return request.get('/analysis/tasks', { params })
}

/**
 * 触发单个视角分析。
 *
 * @param {number|string} id 任务主键
 * @param {string} perspective 视角代码
 * @returns {Promise<Object>} 视角分析结果
 */
export function runPerspective(id, perspective) {
  return request.post(`/analysis/tasks/${id}/perspectives/${perspective}`)
}

/**
 * 查询任务已保存的视角结果。
 *
 * @param {number|string} id 任务主键
 * @returns {Promise<Array>} 视角结果列表
 */
export function listPerspectives(id) {
  return request.get(`/analysis/tasks/${id}/perspectives`)
}

/**
 * 查询任务已保存的辩论记录。
 *
 * @param {number|string} id 任务主键
 * @returns {Promise<Object>} 辩论结果
 */
export function getDebate(id) {
  return request.get(`/analysis/tasks/${id}/debate`)
}

/**
 * 查询任务报告。
 *
 * @param {number|string} id 任务主键
 * @returns {Promise<Object>} 结构化报告
 */
export function getReport(id) {
  return request.get(`/analysis/tasks/${id}/report`, { silent: true })
}

/**
 * 查询任务用量汇总。
 *
 * @param {number|string} id 任务主键
 * @returns {Promise<Object>} 用量汇总
 */
export function getUsage(id) {
  return request.get(`/analysis/tasks/${id}/usage`)
}

/**
 * 删除任务及其关联结果。
 *
 * @param {number|string} id 任务主键
 * @returns {Promise<void>}
 */
export function deleteTask(id) {
  return request.delete(`/analysis/tasks/${id}`)
}

/**
 * 重命名任务。
 *
 * @param {number|string} id 任务主键
 * @param {string} taskName 新的任务名
 * @returns {Promise<Object>} 更新后的任务
 */
export function renameTask(id, taskName) {
  return request.put(`/analysis/tasks/${id}/name`, { taskName })
}

/**
 * 查询跨任务用量汇总。
 *
 * @param {number} days 统计天数
 * @returns {Promise<Object>} 汇总结果
 */
export function getUsageSummary(days = 7) {
  return request.get('/analysis/usage/summary', { params: { days } })
}
