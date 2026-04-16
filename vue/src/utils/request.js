import { ElMessage } from 'element-plus'
import router from '../router'
import axios from 'axios'

const request = axios.create({
  baseURL: import.meta.env.VITE_BASE_URL,
  timeout: 30000
})

// ==================== 请求拦截器 ====================
request.interceptors.request.use(config => {
  // 仅当未手动指定 Content-Type 时才设置默认值（避免覆盖 multipart/form-data）
  if (!config.headers['Content-Type']) {
    config.headers['Content-Type'] = 'application/json;charset=utf-8'
  }
  const token = localStorage.getItem('token')
  if (token) {
    config.headers['Authorization'] = 'Bearer ' + token
  }
  return config
}, error => {
  return Promise.reject(error)
})

// ==================== 响应拦截器 ====================
request.interceptors.response.use(
  response => {
    let res = response.data
    // 文件下载直接返回
    if (response.config.responseType === 'blob') {
      return res
    }
    // 兼容字符串
    if (typeof res === 'string') {
      res = res ? JSON.parse(res) : res
    }
    // 401 未登录 → 跳转登录
    if (res.code === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      ElMessage.error(res.msg || '登录已过期，请重新登录')
      router.push('/login')
      return Promise.reject(res)
    }
    return res
  },
  error => {
    if (error.response) {
      const status = error.response.status
      if (status === 401 || status === 403) {
        localStorage.removeItem('token')
        localStorage.removeItem('user')
        ElMessage.error('登录已过期，请重新登录')
        router.push('/login')
      } else {
        ElMessage.error('网络请求失败，请稍后重试')
      }
    } else {
      ElMessage.error('网络连接失败')
    }
    return Promise.reject(error)
  }
)

export default request
