<template>
  <van-tabbar route fixed placeholder>
    <van-tabbar-item to="/home" icon="home-o">首页</van-tabbar-item>
    <van-tabbar-item to="/category" icon="apps-o">分类</van-tabbar-item>
    <van-tabbar-item to="/cart" icon="cart-o" :badge="cartCount ? String(cartCount) : ''">
      购物车
    </van-tabbar-item>
    <van-tabbar-item to="/user" icon="user-o">我的</van-tabbar-item>
    <van-tabbar-item to="/ai" icon="bulb-o">AI 导购</van-tabbar-item>
  </van-tabbar>
</template>

<script setup>
import { onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import { useCartStore } from '@/store/modules/cart'

const cartStore = useCartStore()
const { count: cartCount } = storeToRefs(cartStore)

onMounted(() => {
  cartStore.refresh()
})
</script>
