<template>
  <div>
    <van-nav-bar title="注册" left-arrow @click-left="back" />
    <div class="form">
      <van-cell-group inset>
        <van-field v-model="loginName" label="账号" placeholder="设置手机号" />
        <van-field v-model="nickName" label="昵称" placeholder="设置昵称" />
        <van-field v-model="password" type="password" label="密码" placeholder="设置密码" />
        <van-field v-model="confirm" type="password" label="确认" placeholder="再次输入密码" />
      </van-cell-group>
      <div class="btn-row">
        <van-button type="primary" block round @click="onRegister">注册</van-button>
        <van-button plain block round @click="goLogin">已有账号？去登录</van-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { register } from '@/api/c'

const loginName = ref('')
const nickName = ref('')
const password = ref('')
const confirm = ref('')
const router = useRouter()

const back = () => router.back()
const goLogin = () => router.push({ name: 'login' })

const onRegister = async () => {
  if (!loginName.value || !password.value) {
    showToast('请输入账号和密码')
    return
  }
  if (password.value !== confirm.value) {
    showToast('两次密码不一致')
    return
  }
  try {
    await register(loginName.value, password.value, nickName.value)
    showToast('注册成功，请登录')
    router.replace({ name: 'login' })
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
</style>
