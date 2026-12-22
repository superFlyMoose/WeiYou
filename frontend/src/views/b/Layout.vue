<template>
  <el-container class="admin-layout">
    <el-aside width="200px" class="side">
      <div class="logo">
        <span class="logo-main">唯优商城</span>
        <span class="logo-sub">管理后台</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="#252A27"
        text-color="#cfcfcf"
        active-text-color="#ffffff"
      >
        <el-menu-item index="/admin/dashboard">
          <el-icon><Odometer /></el-icon><span>仪表盘</span>
        </el-menu-item>
        <el-menu-item index="/admin/goods">
          <el-icon><Goods /></el-icon><span>商品管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/categories">
          <el-icon><Grid /></el-icon><span>分类管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/orders">
          <el-icon><Tickets /></el-icon><span>订单管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/users">
          <el-icon><User /></el-icon><span>用户管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/comments">
          <el-icon><Comment /></el-icon><span>评论管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/sensitive">
          <el-icon><Setting /></el-icon><span>敏感词规则</span>
        </el-menu-item>
        <el-menu-item index="/">
          <el-icon><Shop /></el-icon><span>前台首页</span>
        </el-menu-item>
      </el-menu>
      <div class="logout" @click="onLogout">退出登录</div>
    </el-aside>
    <el-container class="main-wrap">
      <el-header class="topbar">
        <div class="tb-title">{{ pageTitle }}</div>
        <div class="tb-user">
          <div class="tb-avatar">{{ nickName.slice(0, 1) }}</div>
          <span class="tb-name">{{ nickName }}</span>
        </div>
      </el-header>
      <el-main class="content">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
  Odometer,
  Goods,
  Grid,
  Tickets,
  User,
  Comment,
  Setting,
  Shop
} from '@element-plus/icons-vue'
import { auth } from '@/utils/auth'

const router = useRouter()
const route = useRoute()
const nickName = ref(localStorage.getItem('weiyou_admin_nick') || '管理员')
const activeMenu = ref(route.path)

// 顶栏显示当前页面名，让用户始终知道自己处在后台哪个模块
const PAGE_TITLES = {
  adminDashboard: '运营看板',
  adminGoods: '商品管理',
  adminGoodsEdit: '商品编辑',
  adminCategory: '分类管理',
  adminOrder: '订单管理',
  adminUser: '用户管理',
  adminComments: '评论管理',
  adminSensitive: '敏感词规则'
}
const pageTitle = computed(() => PAGE_TITLES[route.name] || '管理后台')

const onLogout = () => {
  auth.clearAdminToken()
  localStorage.removeItem('weiyou_admin_nick')
  router.replace({ name: 'adminLogin' })
}

onMounted(() => {
  if (!auth.getAdminToken()) {
    router.replace({ name: 'adminLogin' })
  }
})
</script>

<style scoped>
/* 外壳钉满视口，整体不滚动；只有内容区内部滚动 */
.admin-layout {
  height: 100vh;
  overflow: hidden;
}
.main-wrap {
  height: 100%;
  overflow: hidden;
}
.side {
  background: #252A27;
  height: 100%;
  position: relative;
  display: flex;
  flex-direction: column;
}
.side :deep(.el-menu) {
  border-right: none;
  flex: 1;
  overflow-y: auto;
}
.logo {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 16px 0 14px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  flex-shrink: 0;
}
.logo-main {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: #fff;
}
.logo-sub {
  font-size: 11px;
  letter-spacing: 2px;
  color: rgba(255, 255, 255, 0.45);
}
.logout {
  position: absolute;
  bottom: 16px;
  width: 200px;
  text-align: center;
  color: #ffd;
  cursor: pointer;
}
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid var(--line);
  box-shadow: 0 1px 6px rgba(21, 62, 48, 0.06);
  flex-shrink: 0;
  z-index: 1;
}
.tb-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--text);
}
.tb-user {
  display: flex;
  align-items: center;
  gap: 8px;
}
.tb-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--brand-gradient);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
}
.tb-name {
  font-size: 13px;
  color: var(--text-2);
}
.content {
  background: var(--bg);
  /* el-main 默认 flex:1 + overflow:auto，内容超出时仅此处内部滚动 */
}
</style>
