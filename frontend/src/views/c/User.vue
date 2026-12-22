<template>
  <div>
    <van-nav-bar title="我的" />
    <div class="profile" @click="goProfile">
      <img class="avatar" :src="avatar" alt="avatar" />
      <div>
        <div class="nick">{{ user ? user.nickName : '未登录' }}</div>
        <div class="sub">{{ user ? user.introduceSign || '这个人很懒' : '点击登录 / 注册' }}</div>
      </div>
    </div>

    <div class="orders card">
      <div class="orders-head" @click="goOrder">
        <span>我的订单</span>
        <span class="arrow">查看全部 ›</span>
      </div>
      <div class="orders-row">
        <div class="o-item" v-for="o in orderEntries" :key="o.label" @click="goOrder(o)">
          <div class="o-icon-wrap">
            <van-icon :name="o.icon" size="22" :color="brand" />
            <span v-if="counts[o.key]" class="badge">{{ counts[o.key] }}</span>
          </div>
          <span>{{ o.label }}</span>
        </div>
      </div>
    </div>

    <van-cell-group inset>
      <van-cell title="我的订单" is-link @click="goOrder" />
      <van-cell title="收货地址" is-link @click="goAddress" />
      <van-cell title="关于唯优商城" is-link @click="goAbout" />
    </van-cell-group>

    <div class="admin-entry" v-if="user">
      <van-button block round plain type="primary" @click="goAdmin">进入后台管理 (B端)</van-button>
    </div>

    <div class="logout" v-if="user">
      <van-button block round type="danger" @click="onLogout">退出登录</van-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { useUserStore } from '@/store/modules/user'
import { useCartStore } from '@/store/modules/cart'
import { getOrderStatusCount } from '@/api/c'

const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()
const user = ref(null)
const brand = '#0F7A5C'
// 订单待办角标：待付款 / 待发货 / 待收货 / 待评价 各自数量
const counts = ref({ pendingPayment: 0, pendingShip: 0, pendingReceive: 0, pendingReview: 0 })
// 内联 SVG 默认头像：无需外链、风格统一
const avatar =
  "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='112' height='112' viewBox='0 0 112 112'%3E%3Cdefs%3E%3ClinearGradient id='g' x1='0' y1='0' x2='1' y2='1'%3E%3Cstop offset='0' stop-color='%230F7A5C'/%3E%3Cstop offset='1' stop-color='%233BA485'/%3E%3C/linearGradient%3E%3C/defs%3E%3Crect width='112' height='112' fill='url(%23g)'/%3E%3Ccircle cx='56' cy='44' r='20' fill='%23ffffff' opacity='0.95'/%3E%3Cpath d='M22 96c0-19 15-32 34-32s34 13 34 32z' fill='%23ffffff' opacity='0.95'/%3E%3C/svg%3E"

const orderEntries = [
  { icon: 'pending-payment', label: '待付款', status: 0, key: 'pendingPayment' },
  { icon: 'tosend', label: '待发货', status: 1, key: 'pendingShip' },
  { icon: 'logistics', label: '待收货', status: 2, key: 'pendingReceive' },
  { icon: 'comment-o', label: '待评价', status: 3, key: 'pendingReview' }
]

const goProfile = () => {
  if (!user.value) router.push({ name: 'login' })
}
const goOrder = (o) => {
  // 点击具体入口时带上 status，让订单列表预选对应 Tab（待评价映射到「已完成」Tab）
  router.push(o ? { name: 'orderList', query: { status: o.status } } : { name: 'orderList' })
}
const goAddress = () => router.push({ name: 'address' })
const goAbout = () => router.push({ name: 'about' })
const goAdmin = () => router.push({ name: 'adminLogin' })

const onLogout = () => {
  userStore.logout()
  cartStore.refresh()
  user.value = null
  showToast('已退出登录')
}

onMounted(async () => {
  if (userStore.token) {
    try {
      user.value = await userStore.fetchInfo()
    } catch (e) {
      user.value = null
    }
    // 拉取订单待办角标（与登录态绑定，未登录时无需请求）
    try {
      const { data } = await getOrderStatusCount()
      if (data) counts.value = data
    } catch (e) {
      /* 拦截器统一提示 */
    }
  }
})
</script>

<style scoped>
.profile {
  display: flex;
  align-items: center;
  padding: 24px 16px;
  background: var(--brand-gradient);
  color: #fff;
}
.avatar {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  margin-right: 12px;
  border: 2px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.18);
  object-fit: cover;
}
.nick {
  font-size: 18px;
  font-weight: 600;
}
.sub {
  font-size: 13px;
  opacity: 0.9;
  margin-top: 4px;
}
.orders {
  margin: 12px;
  padding: 4px 0 12px;
}
.orders-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 14px;
  font-size: 15px;
  font-weight: 600;
}
.orders-head .arrow {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-2);
}
.orders-row {
  display: flex;
}
.o-item {
  flex: 1;
  text-align: center;
  font-size: 12px;
  color: var(--text);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}
.o-icon-wrap {
  position: relative;
  display: inline-flex;
}
.badge {
  position: absolute;
  top: -8px;
  right: -12px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: #de4b3b;
  color: #fff;
  font-size: 11px;
  line-height: 16px;
  text-align: center;
  box-shadow: 0 0 0 2px #fff;
}
.admin-entry {
  margin: 16px;
}
.logout {
  margin: 0 16px 16px;
}
</style>
