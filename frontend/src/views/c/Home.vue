<template>
  <div class="home">
    <van-nav-bar class="home-nav">
      <template #title>
        <div class="nav-search tap" @click="goSearch">
          <van-icon name="search" size="16" />
          <span class="nav-search-ph">搜索商品 / 品牌</span>
        </div>
      </template>
      <template #right>
        <van-icon name="scan" size="20" color="#fff" />
      </template>
    </van-nav-bar>

    <div class="swipe-box">
      <van-swipe :autoplay="3000" class="swipe" indicator-color="#0F7A5C">
        <van-swipe-item v-for="item in carousels" :key="item.carouselId">
          <img :src="item.carouselUrl" class="swipe-img" alt="banner" />
        </van-swipe-item>
      </van-swipe>
    </div>

    <div class="cats card">
      <div
        class="cat tap"
        v-for="(c, idx) in categories"
        :key="c.categoryId"
        @click="goCategory(c.categoryId)"
      >
        <div class="cat-icon" :style="{ background: catBg(idx) }">
          <van-icon :name="catIcon(idx)" size="22" color="#fff" />
        </div>
        <div class="cat-name">{{ c.categoryName }}</div>
      </div>
    </div>

    <div class="ui-section">
      为你推荐
      <span class="more" @click="goSearch">查看更多 ›</span>
    </div>
    <div class="goods-grid">
      <GoodsCard v-for="g in recommend" :key="g.goodsId" :goods="g" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import GoodsCard from '@/components/GoodsCard.vue'
import { getCarousels, getCategories, getRecommend } from '@/api/c'

const router = useRouter()
const carousels = ref([])
const categories = ref([])
const recommend = ref([])

const ICONS = [
  'gold-coin-o', 'gift-o', 'flower-o', 'bag-o', 'shop-o', 'diamond-o',
  'fire-o', 'point-gift-o', 'goods-collect-o', 'balance-o', 'coupon-o',
  'tv-o', 'cluster-o', 'apps-o', 'shop-collect-o', 'cart-o'
]
// 分类磁贴色池：以品牌祖母绿为锚的低饱和同族色板（统一色温，不出现跳脱高饱和色）
const BGS = [
  '#0F7A5C', '#2E9A7D', '#3E8E7E', '#13A8A8',
  '#57B894', '#5B8DEF', '#88B04B', '#6FA96F'
]
const catIcon = (i) => ICONS[i % ICONS.length]
const catBg = (i) =>
  `linear-gradient(135deg, ${BGS[i % BGS.length]}, ${BGS[(i + 4) % BGS.length]})`

const goCategory = (id) => router.push({ name: 'category', query: { id } })
const goSearch = () => router.push({ name: 'search' })

onMounted(async () => {
  try {
    const [c1, c2, c3] = await Promise.all([getCarousels(), getCategories(), getRecommend()])
    carousels.value = c1.data || []
    categories.value = c2.data || []
    recommend.value = c3.data || []
  } catch (e) {
    /* 接口异常由拦截器提示 */
  }
})
</script>

<style scoped>
.home {
  background: var(--bg);
  min-height: 100%;
  padding-bottom: 12px;
}
/* 顶部蓝色渐变导航 + 白色搜索框（参考淘宝App首页） */
.home-nav :deep(.van-nav-bar__content) {
  background: var(--brand-gradient);
}
.home-nav :deep(.van-nav-bar__title) {
  max-width: 74%;
  width: 74%;
}
.home-nav :deep(.van-icon) {
  color: #fff;
}
.nav-search {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 14px;
  background: #fff;
  border-radius: 16px;
  color: var(--text-2);
  font-size: 13px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.12);
}
.nav-search-ph {
  white-space: nowrap;
}
.swipe-box {
  margin: 10px;
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
}
.swipe-img {
  width: 100%;
  height: 170px;
  object-fit: cover;
  display: block;
}
.cats {
  display: flex;
  flex-wrap: wrap;
  padding: 14px 6px 6px;
  margin: 0 10px 10px;
}
.cat {
  width: 25%;
  text-align: center;
  padding: 6px 0 10px;
}
.cat-icon {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  margin: 0 auto 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 14px rgba(21, 62, 48, 0.18);
}
.cat-name {
  font-size: 12px;
  color: var(--text);
}
.goods-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 0 10px;
}
</style>
