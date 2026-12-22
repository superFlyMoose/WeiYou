import axios from 'axios'
import { showToast } from 'vant'
import { auth } from '@/utils/auth'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 10000,
  // 把数组参数序列化为重复 key（后端 @RequestParam List 可接收）
  paramsSerializer: (params) => {
    const p = new URLSearchParams()
    Object.entries(params || {}).forEach(([k, v]) => {
      if (v === undefined || v === null) return
      if (Array.isArray(v)) v.forEach((item) => p.append(k, item))
      else p.append(k, v)
    })
    return p.toString()
  }
})

request.interceptors.request.use((config) => {
  const isAdmin = config.url && config.url.startsWith('/b/')
  const token = isAdmin ? auth.getAdminToken() : auth.getToken()
  if (token) {
    config.headers.token = token
  }
  return config
})

// 令牌静默续期
// 用刷新令牌换取新的访问令牌。单独建一个不带拦截器的客户端，避免续期请求自身
// 触发 401 → 又去续期 → 死循环；也避免把已过期（甚至错误端）的访问令牌带上去。
const refreshClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 10000,
  // 携带凭证：刷新令牌存于 httpOnly Cookie，需 withCredentials 才能跨域自动携带，
  // 避免把 refreshToken 明文拼在 URL query（防 XSS / 不落入代理与访问日志）
  withCredentials: true
})

// 同一时刻只允许一个续期请求在飞；并发的多个 401 会复用这一个 Promise（刷新队列）。
let refreshingPromise = null

async function doRefresh(isAdmin) {
  try {
    // 刷新令牌存于 httpOnly Cookie，浏览器随请求自动携带（withCredentials），
    // 不再把 refreshToken 拼到 URL query 明文（防 XSS、不落入代理/访问日志/浏览器历史）。
    // 后端 /api/auth/refresh 已 Set-Cookie(httpOnly) 刷新令牌，响应体仍返回新 refreshToken 供本地冗余存储。
    const { data } = await refreshClient.post('/auth/refresh')
    if (data.code !== 200 || !data.data) return null
    const { accessToken, refreshToken: newRt } = data.data
    if (isAdmin) {
      auth.setAdminToken(accessToken)
      auth.setAdminRefreshToken(newRt)
    } else {
      auth.setToken(accessToken)
      auth.setRefreshToken(newRt)
    }
    return accessToken
  } catch (e) {
    return null
  }
}

// 处理 401：尝试静默续期并原样重放一次；续期失败或已重试过则跳登录。
function handleUnauthorized(config, isAdmin) {
  // 已经续期重放过仍 401 → 说明新令牌也无效，放弃，跳登录
  if (config && config.__isRetry) {
    redirectToLogin(isAdmin)
    return Promise.reject(new Error('token refresh failed'))
  }
  if (!refreshingPromise) {
    refreshingPromise = doRefresh(isAdmin).finally(() => {
      refreshingPromise = null
    })
  }
  return refreshingPromise.then((newToken) => {
    if (!newToken) {
      redirectToLogin(isAdmin)
      return Promise.reject(new Error('token refresh failed'))
    }
    // 重放原始请求：请求拦截器会重新从 auth 读取到最新的访问令牌
    const retryConfig = { ...config, __isRetry: true }
    return request(retryConfig)
  })
}

// 标记是否已弹过登录过期提示，避免多个并发请求重复跳转
let redirecting = false
function redirectToLogin(isAdmin = false) {
  if (redirecting) return
  redirecting = true
  if (isAdmin) {
    auth.clearAdminToken()
  } else {
    auth.clearToken()
  }
  showToast('登录已过期，请重新登录')
  // 延迟跳转，让 toast 先显示
  setTimeout(() => {
    redirecting = false
    const router = window.__app_router__
    if (router) {
      const target = isAdmin ? 'adminLogin' : 'login'
      const query = isAdmin ? {} : { redirect: router.currentRoute.value.fullPath }
      router.replace({ name: target, query })
    } else {
      location.href = isAdmin ? '/admin/login' : '/login'
    }
  }, 1200)
}

request.interceptors.response.use(
  (resp) => {
    const res = resp.data
    if (res.code === 200) return res
    // 业务层未登录/登录过期（缺幂等令牌、重复提交等其它业务错误原样提示）
    if (res.code === 401) {
      const isAdmin = resp.config && resp.config.url && resp.config.url.startsWith('/b/')
      return handleUnauthorized(resp.config, isAdmin)
    }
    showToast(res.msg || '请求失败')
    return Promise.reject(new Error(res.msg || 'Error'))
  },
  (error) => {
    const status = error.response && error.response.status
    if (status === 401) {
      // HTTP 层未登录/登录过期
      const isAdmin = error.config && error.config.url && error.config.url.startsWith('/b/')
      return handleUnauthorized(error.config, isAdmin)
    }
    if (status === 403) {
      showToast('无权访问该资源')
    } else {
      // 真正的网络层错误（连接被拒、超时、DNS 等）
      showToast('网络错误，请稍后重试')
    }
    return Promise.reject(error)
  }
)

export default request
