<template>
  <div>
    <van-nav-bar title="登录" left-arrow @click-left="back" />
    <div class="form">
      <van-cell-group inset>
        <van-field v-model="loginName" label="账号" placeholder="请输入手机号" />
        <van-field v-model="password" type="password" label="密码" placeholder="请输入密码" />
      </van-cell-group>
      <div class="btn-row">
        <van-button type="primary" block round @click="onLogin">登录</van-button>
        <van-button plain block round @click="goRegister">还没有账号？去注册</van-button>
        <van-button plain block round @click="goHome">先去逛逛 ›</van-button>
        <van-button plain block round @click="goAdminLogin">我是管理员？去后台登录 ›</van-button>
      </div>
      <div class="tip">新用户请先注册（手机号 + 密码），注册后即可登录</div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { useUserStore } from '@/store/modules/user'
import { useCartStore } from '@/store/modules/cart'

const loginName = ref('')
const password = ref('')
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const back = () => {
  // 从受保护页面（如"我的"）被踢过来时，router.back() 会回到受保护页再次触发守卫→死循环；
  // 这种情况直接回首页逛逛，而不是往回跳
  if (route.query.redirect) router.replace({ name: 'home' })
  else router.back()
}
const goRegister = () => router.push({ name: 'register' })
const goHome = () => router.push({ name: 'home' })
const goAdminLogin = () => router.push({ name: 'adminLogin' })

const onLogin = async () => {
  if (!loginName.value || !password.value) {
    showToast('请输入账号和密码')
    return
  }
  try {
    await userStore.login(loginName.value, password.value)
    await userStore.fetchInfo()
    cartStore.refresh()
    showToast('登录成功')
    router.replace(route.query.redirect || '/home')
  } catch (e) {
    /* 拦截器已提示 */
  }
}
</script>

<style scoped>
.form {
  padding-top: 20px;
}
.btn-row {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.tip {
  text-align: center;
  color: #999;
  font-size: 12px;
}
</style>
