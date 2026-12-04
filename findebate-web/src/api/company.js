import request from './request'

/**
 * 查询数据源收录的公司列表。
 *
 * @returns {Promise<Array>} 公司列表
 */
export function listCompanies() {
  return request.get('/companies')
}
