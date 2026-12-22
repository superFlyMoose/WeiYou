import { createApp } from 'vue'
import { createPinia } from 'pinia'
import piniaPluginPersistedstate from 'pinia-plugin-persistedstate'
import App from './App.vue'
import router from './router'
import Vant from 'vant'
import 'vant/lib/index.css'
import './style.css'
import './styles/admin.css'

const app = createApp(App)
const pinia = createPinia()
// 购物车 / 登录态持久化到 localStorage，刷新不丢
pinia.use(piniaPluginPersistedstate)
app.use(pinia)
app.use(router)
app.use(Vant)
app.mount('#app')

// 暴露 router 给 axios 拦截器做登录过期跳转（避免循环依赖）
window.__app_router__ = router
