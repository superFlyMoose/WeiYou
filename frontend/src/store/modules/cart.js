import { defineStore } from 'pinia'
import { auth } from '@/utils/auth'
import * as api from '@/api/c'

export const useCartStore = defineStore('cart', {
  state: () => ({
    count: 0
  }),
  actions: {
    async refresh() {
      // 未登录时不调后端（购物车接口需登录），避免 401 误弹「登录过期」
      if (!auth.getToken()) {
        this.count = 0
        return
      }
      try {
        const { data } = await api.getCartCount()
        this.count = data || 0
      } catch (e) {
        this.count = 0
      }
    }
  },
  // 购物车数量持久化，刷新页面不丢失
  persist: true
})
