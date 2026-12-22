<template>
  <div class="detail">
    <van-nav-bar title="商品详情" left-arrow @click-left="back" />
    <van-swipe :autoplay="3000" class="swipe">
      <van-swipe-item v-for="(img, i) in imgs" :key="i">
        <img :src="img" class="detail-img" alt="img" />
      </van-swipe-item>
    </van-swipe>

    <div class="info card">
      <div class="name">{{ goods.goodsName }}</div>
      <div class="price-row">
        <span class="price-badge">¥{{ goods.sellingPrice }}</span>
        <span class="origin" v-if="goods.originalPrice">¥{{ goods.originalPrice }}</span>
        <span class="discount" v-if="discount">{{ discount }} 折</span>
      </div>
      <div class="tags">
        <span class="tag">库存 {{ goods.stockNum }}</span>
        <span class="tag">销量 {{ goods.goodsSales }}</span>
      </div>
    </div>

    <div class="intro card" v-html="goods.goodsDetailContent"></div>

    <div class="comments card">
      <div class="comments-title">商品评价 ({{ commentTotal }})</div>
      <div v-for="c in comments" :key="c.commentId" class="comment-item">
        <div class="comment-head">
          <span class="comment-user">{{ c.userName }}</span>
          <van-rate :model-value="c.rating" readonly size="12" />
          <span class="comment-time">{{ formatTime(c.createTime) }}</span>
        </div>
        <div class="comment-content">{{ c.content }}</div>
      </div>
      <van-empty v-if="!comments.length" description="暂无评价，快来抢沙发" />

      <div class="comment-form">
        <div class="rate-row">
          <span>我的评分：</span>
          <van-rate v-model="myRating" size="16" />
        </div>
        <van-field
          v-model="myContent"
          type="textarea"
          rows="2"
          maxlength="200"
          show-word-limit
          placeholder="说点什么吧～（文明发言，含违规内容将不予展示）"
        />
        <van-button type="primary" size="small" block round @click="onSubmitComment">提交评价</van-button>
      </div>
    </div>

    <van-action-bar placeholder>
      <van-action-bar-icon icon="cart-o" text="购物车" @click="goCart" />
      <van-action-bar-button type="warning" text="加入购物车" @click="onAddCart" />
      <van-action-bar-button type="danger" text="立即购买" @click="onBuy" />
    </van-action-bar>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getGoodsDetail, addCart, getCommentList, addComment } from '@/api/c'
import { useCartStore } from '@/store/modules/cart'
import { auth } from '@/utils/auth'

const route = useRoute()
const router = useRouter()
const goods = ref({})
const cartStore = useCartStore()

const imgs = computed(() => {
  if (!goods.value.goodsCoverImg) return []
  const c = goods.value.goodsCarousel
  if (c) return c.split(',').filter(Boolean)
  return [goods.value.goodsCoverImg]
})

const discount = computed(() => {
  const o = Number(goods.value.originalPrice)
  const s = Number(goods.value.sellingPrice)
  if (!o || o <= s) return null
  return Math.round((s / o) * 100) / 10
})

// 商品评价
const comments = ref([])
const commentTotal = ref(0)
const myRating = ref(5)
const myContent = ref('')

const formatTime = (t) => (t ? String(t).slice(0, 10) : '')

const loadComments = async () => {
  try {
    const { data } = await getCommentList(route.params.id, 1, 20)
    comments.value = data.records || []
    commentTotal.value = data.total || 0
  } catch (e) {
    /* 拦截器提示 */
  }
}

const onSubmitComment = async () => {
  if (!auth.getToken()) {
    showToast('请先登录后再评价')
    router.push({ name: 'login' })
    return
  }
  if (!myContent.value.trim()) {
    showToast('评价内容不能为空')
    return
  }
  try {
    await addComment({
      goodsId: Number(route.params.id),
      content: myContent.value.trim(),
      rating: myRating.value
    })
    showToast('评价已提交，审核通过后展示')
    myContent.value = ''
    loadComments()
  } catch (e) {
    /* 拦截器提示 */
  }
}

const back = () => router.back()
const goCart = () => router.push({ name: 'cart' })

const onAddCart = async () => {
  if (!auth.getToken()) {
    router.push({ name: 'login' })
    return
  }
  try {
    await addCart(goods.value.goodsId, 1)
    cartStore.refresh()
    showToast('已加入购物车')
  } catch (e) {
    /* 拦截器提示 */
  }
}
const onBuy = async () => {
  if (!auth.getToken()) {
    router.push({ name: 'login' })
    return
  }
  try {
    await addCart(goods.value.goodsId, 1)
    cartStore.refresh()
    router.push({ name: 'cart' })
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(async () => {
  try {
    const { data } = await getGoodsDetail(route.params.id)
    goods.value = data || {}
  } catch (e) {
    /* 拦截器提示 */
  }
  loadComments()
})
</script>

<style scoped>
.detail {
  background: var(--bg);
  min-height: 100%;
}
.detail-img {
  width: 100%;
  height: 300px;
  object-fit: cover;
  display: block;
}
.info {
  margin: -14px 10px 0;
  position: relative;
  border-radius: var(--radius);
  padding: 14px;
  background: #fff;
  box-shadow: var(--shadow);
}
.name {
  font-size: 16px;
  font-weight: 600;
  color: var(--text);
}
.price-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  flex-wrap: wrap;
}
.price-badge {
  display: inline-block;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 8px;
}
.origin {
  color: var(--text-2);
  font-size: 13px;
  text-decoration: line-through;
}
.discount {
  color: var(--brand);
  font-size: 12px;
  font-weight: 600;
}
.tags {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}
.tag {
  font-size: 12px;
  color: var(--text-2);
  background: var(--bg);
  padding: 3px 10px;
  border-radius: 12px;
}
.intro {
  padding: 14px;
  background: #fff;
  margin: 10px;
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  color: var(--text);
}
.intro :deep(img) {
  max-width: 100%;
  border-radius: 8px;
}
.comments {
  padding: 14px;
  background: #fff;
  margin: 10px;
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
}
.comments-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 10px;
}
.comment-item {
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
}
.comment-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.comment-user {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
}
.comment-time {
  font-size: 11px;
  color: var(--text-2);
}
.comment-content {
  margin-top: 4px;
  font-size: 13px;
  color: var(--text);
  line-height: 1.5;
}
.comment-form {
  margin-top: 12px;
}
.rate-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-2);
  margin-bottom: 8px;
}
</style>
