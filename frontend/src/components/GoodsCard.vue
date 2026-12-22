<template>
  <div class="goods-card tap" @click="goDetail">
    <div class="cover-wrap">
      <img :src="goods.goodsCoverImg" class="cover" alt="cover" loading="lazy" />
      <span v-if="goods.tag" class="tag">{{ goods.tag }}</span>
      <span class="sales-tag">已售{{ goods.goodsSales || 0 }}</span>
    </div>
    <div class="name van-multi-ellipsis--l2">{{ goods.goodsName }}</div>
    <div class="bottom">
      <span class="price"><i>¥</i>{{ goods.sellingPrice }}</span>
      <span
        class="origin"
        v-if="goods.originalPrice && goods.originalPrice > goods.sellingPrice"
      >¥{{ goods.originalPrice }}</span>
      <van-icon name="cart-circle-o" class="cart-ic" />
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

const props = defineProps({
  goods: { type: Object, required: true }
})
const router = useRouter()

const goDetail = () => router.push(`/product/${props.goods.goodsId}`)
</script>

<style scoped>
.goods-card {
  width: 48%;
  background: var(--card);
  border-radius: var(--radius);
  overflow: hidden;
  margin-bottom: 12px;
  box-shadow: var(--shadow-sm);
  transition: transform 0.12s ease, box-shadow 0.2s ease;
}
.goods-card:active {
  transform: scale(0.97);
  box-shadow: var(--shadow);
}
.cover-wrap {
  position: relative;
  overflow: hidden;
}
.cover {
  width: 100%;
  height: 172px;
  object-fit: cover;
  display: block;
  transition: transform 0.3s ease;
}
.goods-card:active .cover {
  transform: scale(1.05);
}
.tag {
  position: absolute;
  left: 0;
  top: 0;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 11px;
  padding: 2px 8px;
  border-bottom-right-radius: 10px;
  font-weight: 600;
}
.sales-tag {
  position: absolute;
  right: 8px;
  bottom: 8px;
  background: rgba(0, 0, 0, 0.35);
  color: #fff;
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 10px;
  backdrop-filter: blur(2px);
}
.name {
  padding: 8px 10px 0;
  font-size: 14px;
  line-height: 1.4;
  color: var(--text);
  min-height: 39px;
}
.bottom {
  display: flex;
  justify-content: flex-start;
  align-items: baseline;
  gap: 6px;
  padding: 6px 10px 12px;
}
.price {
  color: var(--brand-red);
  font-weight: 700;
  font-size: 17px;
}
.price i {
  font-style: normal;
  font-size: 12px;
  margin-right: 1px;
}
.origin {
  color: var(--text-2);
  font-size: 12px;
  text-decoration: line-through;
}
.cart-ic {
  color: var(--brand);
  font-size: 20px;
  margin-left: auto;
}
</style>
