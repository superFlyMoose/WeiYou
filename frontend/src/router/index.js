import { createRouter, createWebHistory } from 'vue-router'
import { auth } from '@/utils/auth'

const routes = [
  { path: '/', redirect: '/home' },
  {
    path: '/home',
    name: 'home',
    component: () => import('@/views/c/Home.vue'),
    meta: { tabbar: true, title: '唯优商城' }
  },
  { path: '/login', name: 'login', component: () => import('@/views/c/Login.vue') },
  { path: '/register', name: 'register', component: () => import('@/views/c/Register.vue') },
  {
    path: '/category',
    name: 'category',
    component: () => import('@/views/c/Category.vue'),
    meta: { tabbar: true, title: '分类' }
  },
  { path: '/search', name: 'search', component: () => import('@/views/c/Search.vue') },
  { path: '/product/:id', name: 'product', component: () => import('@/views/c/ProductDetail.vue') },
  {
    path: '/cart',
    name: 'cart',
    component: () => import('@/views/c/Cart.vue'),
    meta: { tabbar: true, title: '购物车' }
  },
  { path: '/order/confirm', name: 'orderConfirm', component: () => import('@/views/c/OrderConfirm.vue') },
  { path: '/address', name: 'address', component: () => import('@/views/c/AddressList.vue') },
  { path: '/address/edit', name: 'addressEdit', component: () => import('@/views/c/AddressEdit.vue') },
  { path: '/order/list', name: 'orderList', component: () => import('@/views/c/OrderList.vue') },
  { path: '/order/detail/:orderNo', name: 'orderDetail', component: () => import('@/views/c/OrderDetail.vue') },
  {
    path: '/user',
    name: 'user',
    component: () => import('@/views/c/User.vue'),
    meta: { tabbar: true, title: '我的' }
  },
  { path: '/about', name: 'about', component: () => import('@/views/c/About.vue') },
  {
    path: '/ai',
    name: 'ai',
    component: () => import('@/views/c/Ai.vue'),
    meta: { tabbar: true, title: 'AI 导购' }
  },

  // B端后台
  { path: '/admin/login', name: 'adminLogin', component: () => import('@/views/b/Login.vue') },
  {
    path: '/admin',
    component: () => import('@/views/b/Layout.vue'),
    // 管理员路由鉴权：所有 /admin 子路由继承该 meta，未登录统一跳后台登录页
    meta: { requiresAdmin: true },
    children: [
      { path: '', redirect: 'dashboard' },
      { path: 'dashboard', name: 'adminDashboard', component: () => import('@/views/b/Dashboard.vue') },
      { path: 'goods', name: 'adminGoods', component: () => import('@/views/b/GoodsList.vue') },
      { path: 'goods/edit', name: 'adminGoodsEdit', component: () => import('@/views/b/GoodsEdit.vue') },
      { path: 'categories', name: 'adminCategory', component: () => import('@/views/b/CategoryList.vue') },
      { path: 'orders', name: 'adminOrder', component: () => import('@/views/b/OrderList.vue') },
      { path: 'users', name: 'adminUser', component: () => import('@/views/b/UserList.vue') },
      { path: 'comments', name: 'adminComments', component: () => import('@/views/b/CommentList.vue') },
      { path: 'sensitive', name: 'adminSensitive', component: () => import('@/views/b/SensitiveWord.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/home' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// C端业务路由：需用户令牌
const needLogin = [
  'cart',
  'orderConfirm',
  'address',
  'addressEdit',
  'orderList',
  'orderDetail',
  'user',
  'ai'
]

router.beforeEach((to, from, next) => {
  if (to.meta.requiresAdmin) {
    // B端后台：必须持管理员令牌，否则跳后台登录页并携带回跳地址（redirect 用于登录后回到原页面）
    if (!auth.getAdminToken()) {
      next({ name: 'adminLogin', query: { redirect: to.fullPath }, replace: true })
      return
    }
  } else if (needLogin.includes(to.name) && !auth.getToken()) {
    // C端业务：必须持用户令牌（原有逻辑保持不变）
    next({ name: 'login', query: { redirect: to.fullPath }, replace: true })
    return
  }
  next()
})

export default router
