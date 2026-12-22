import { defineStore } from 'pinia'
import { auth } from '@/utils/auth'
import * as api from '@/api/c'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: auth.getToken() || '',
    userInfo: null
  }),
  actions: {
    async login(loginName, password) {
      const { data } = await api.login(loginName, password)
      this.token = data.accessToken
      auth.setToken(data.accessToken)
      auth.setRefreshToken(data.refreshToken)
    },
    async fetchInfo() {
      const { data } = await api.getUserInfo()
      this.userInfo = data
      return data
    },
    logout() {
      this.token = ''
      this.userInfo = null
      auth.clearToken()
    }
  }
  // token 的唯一真相源是 auth.js（localStorage 的 weiyou_token）。
  // 不要在这里用 pinia persist 再存一份 token：否则 401 强制退出时只清掉 weiyou_token，
  // pinia 持久化的那份会在刷新后「复活」，用户看似退出却仍带着旧令牌，触发 401 死循环。
})
