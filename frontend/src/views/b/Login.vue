<template>
  <div class="admin-login">
    <van-nav-bar title="唯优后台登录" />
    <van-cell-group inset>
      <van-field v-model="loginUserName" label="账号" placeholder="管理员账号" />
      <van-field v-model="loginPassword" type="password" label="密码" placeholder="密码" />
    </van-cell-group>
    <div class="btn-row">
      <van-button type="primary" block round @click="onLogin">登录</van-button>
    </div>
    <div class="tip">演示账号：admin / 123456</div>
    <div class="back-row">
      <van-button plain block round @click="goHome">返回商城首页 ›</van-button>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { adminLogin } from '@/api/b'
import { auth } from '@/utils/auth'

const loginUserName = ref('')
const loginPassword = ref('')
const route = useRoute()
const router = useRouter()

const onLogin = async () => {
  try {
    const { data } = await adminLogin(loginUserName.value, loginPassword.value)
    auth.setAdminToken(data.accessToken)
    auth.setAdminRefreshToken(data.refreshToken)
    localStorage.setItem('weiyou_admin_nick', data.nickName || '管理员')
    showToast('登录成功')
    // 登录成功后回到原页面（守卫携带的 redirect），无则进看板首页
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect ? route.query.redirect : ''
    router.replace(redirect || { name: 'adminDashboard' })
  } catch (e) {
    /* 拦截器提示 */
  }
}

const goHome = () => router.push({ name: 'home' })
</script>

<style scoped>
.admin-login {
  padding-top: 20px;
}
.btn-row {
  padding: 16px;
}
.tip {
  text-align: center;
  color: #999;
  font-size: 12px;
}
.back-row {
  padding: 0 16px 16px;
}
</style>
