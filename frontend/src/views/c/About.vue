<template>
  <div>
    <van-nav-bar title="关于唯优商城" left-arrow @click-left="back" />
    <div class="about">
      <img class="logo" src="https://picsum.photos/seed/weiyoulogo/120/120" alt="logo" />
      <h2>唯优商城</h2>
      <p class="desc">
        唯优商城是一个前后端分离的 B2C 电商演示项目，C端（用户商城）为主，B端（后台管理）为辅。
      </p>
      <van-cell-group inset>
        <van-cell title="前端技术" :label="'Vue3 + Vite + Vant + Pinia + Vue Router'" />
        <van-cell title="后端技术" :label="'Spring Boot + MyBatis + MySQL + Redis + JWT'" />
        <van-cell title="版本" label="v1.0.0" />
      </van-cell-group>
      <p class="footer">仅供学习与交流使用</p>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
const back = () => router.back()
</script>

<style scoped>
.about {
  padding: 24px 16px;
  text-align: center;
}
.logo {
  width: 96px;
  height: 96px;
  border-radius: 16px;
}
.desc {
  color: #666;
  font-size: 14px;
  line-height: 1.6;
  padding: 16px;
}
.footer {
  color: #999;
  font-size: 12px;
  margin-top: 16px;
}
</style>
