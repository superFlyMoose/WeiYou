<template>
  <div>
    <van-nav-bar title="确认订单" left-arrow @click-left="back" />
    <div class="addr" @click="goAddress">
      <template v-if="address">
        <div>
          <span class="addr-name">{{ address.userName }}</span>
          <span class="addr-phone">{{ address.userPhone }}</span>
        </div>
        <div class="addr-detail">{{ address.provinceName }} {{ address.cityName }} {{ address.detailAddress }}</div>
      </template>
      <div v-else class="addr-empty">请选择收货地址</div>
      <van-icon name="arrow" />
    </div>

    <div class="goods-list">
      <div class="oi" v-for="item in items" :key="item.cartItemId">
        <img :src="item.goodsCoverImg" class="oi-img" alt="cover" />
        <div class="oi-info">
          <div class="oi-name van-ellipsis">{{ item.goodsName }}</div>
          <div class="oi-price">¥{{ item.sellingPrice }} × {{ item.goodsCount }}</div>
        </div>
      </div>
    </div>

    <van-submit-bar :price="totalPrice" button-text="提交订单" @submit="onSubmit" />
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getCartList, getAddressList, createOrder, getIdempotentToken } from '@/api/c'

const route = useRoute()
const router = useRouter()
const cartItemIds = (route.query.ids || '')
  .split(',')
  .filter(Boolean)
  .map(Number)
const items = ref([])
const address = ref(null)
const idempotentToken = ref('')

const totalPrice = computed(() => {
  let sum = 0
  items.value.forEach((i) => {
    sum += (i.sellingPrice || 0) * (i.goodsCount || 0)
  })
  return Math.round(sum * 100)
})

const back = () => router.back()
const goAddress = () => router.push({ name: 'address', query: { from: 'confirm' } })

const onSubmit = async () => {
  if (!cartItemIds.length) {
    showToast('请选择商品')
    return
  }
  if (!address.value) {
    showToast('请选择收货地址')
    return
  }
  // 兜底：极端情况下未领到令牌则现领一次
  if (!idempotentToken.value) {
    try {
      idempotentToken.value = (await getIdempotentToken()).data?.token || ''
    } catch (e) {
      /* 拦截器提示 */
    }
  }
  try {
    const { data } = await createOrder(cartItemIds, address.value.addressId, 1, '', idempotentToken.value)
    showToast('下单成功')
    router.replace({ name: 'orderDetail', params: { orderNo: data.orderNo } })
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(async () => {
  // 进入下单页即领取幂等令牌（提交订单时通过 Idempotent-Token 头回传）
  try {
    const t = await getIdempotentToken()
    idempotentToken.value = (t.data && t.data.token) || ''
  } catch (e) {
    /* 拦截器提示 */
  }
  try {
    const c = await getCartList()
    items.value = (c.data || []).filter((i) => cartItemIds.includes(i.cartItemId))
    const a = await getAddressList()
    const list = a.data || []
    if (route.query.addressId) {
      address.value = list.find((x) => String(x.addressId) === String(route.query.addressId)) || null
    }
    if (!address.value) {
      address.value = list.find((x) => x.defaultFlag === 1) || list[0] || null
    }
  } catch (e) {
    /* 拦截器提示 */
  }
})
</script>

<style scoped>
.addr {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fff;
  padding: 12px;
  margin: 10px;
  border-radius: 8px;
}
.addr-name {
  font-weight: 600;
  margin-right: 8px;
}
.addr-detail {
  color: #666;
  font-size: 13px;
  margin-top: 4px;
}
.addr-empty {
  color: #999;
}
.goods-list {
  background: #fff;
  margin: 0 10px;
  border-radius: 8px;
  padding: 8px;
}
.oi {
  display: flex;
  align-items: center;
  padding: 8px 0;
}
.oi-img {
  width: 60px;
  height: 60px;
  object-fit: cover;
  border-radius: 6px;
}
.oi-info {
  flex: 1;
  padding-left: 10px;
}
.oi-name {
  font-size: 14px;
}
.oi-price {
  color: var(--brand-red);
  margin-top: 6px;
}
</style>
