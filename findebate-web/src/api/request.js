import axios from 'axios'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 10000
})

request.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && body.code === 'SUCCESS') {
      return body.data
    }
    const message = body?.message || '请求失败'
    if (!response.config?.silent) {
      ElMessage.error(message)
    }
    return Promise.reject(new Error(message))
  },
  (error) => {
    const body = error.response?.data
    const message = body?.message || error.message || '网络异常'
    if (!error.config?.silent) {
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export default request
