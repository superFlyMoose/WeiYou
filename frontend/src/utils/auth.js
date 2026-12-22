const TOKEN_KEY = 'weiyou_token'
const ADMIN_TOKEN_KEY = 'weiyou_admin_token'
const REFRESH_TOKEN_KEY = 'weiyou_refresh_token'
const ADMIN_REFRESH_TOKEN_KEY = 'weiyou_admin_refresh_token'

export const auth = {
  getToken: () => localStorage.getItem(TOKEN_KEY) || '',
  setToken: (t) => localStorage.setItem(TOKEN_KEY, t),
  // 退出时同时清除访问令牌与刷新令牌（刷新令牌代表"记住我"，登出即作废）
  clearToken: () => {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
  },

  getRefreshToken: () => localStorage.getItem(REFRESH_TOKEN_KEY) || '',
  setRefreshToken: (t) => localStorage.setItem(REFRESH_TOKEN_KEY, t),

  getAdminToken: () => localStorage.getItem(ADMIN_TOKEN_KEY) || '',
  setAdminToken: (t) => localStorage.setItem(ADMIN_TOKEN_KEY, t),
  clearAdminToken: () => {
    localStorage.removeItem(ADMIN_TOKEN_KEY)
    localStorage.removeItem(ADMIN_REFRESH_TOKEN_KEY)
  },

  getAdminRefreshToken: () => localStorage.getItem(ADMIN_REFRESH_TOKEN_KEY) || '',
  setAdminRefreshToken: (t) => localStorage.setItem(ADMIN_REFRESH_TOKEN_KEY, t)
}
