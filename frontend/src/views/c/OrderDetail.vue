<template>
  <div v-if="order">
    <van-nav-bar title="订单详情" left-arrow @click-left="back" />
    <div class="status">状态：{{ statusText(order.orderStatus) }}</div>
    <div class="addr">
      <div>收货人：{{ order.userName }} {{ order.userPhone }}</div>
      <div class="addr-detail">{{ order.address }}</div>
    </div>
    <div class="items">
      <div class="oi" v-for="it in items" :key="it.orderItemId">
        <img :src="it.goodsCoverImg" class="oi-img" alt="cover" />
        <div class="oi-info">
          <div class="oi-name">{{ it.goodsName }}</div>
          <div class="oi-price">¥{{ it.sellingPrice }} × {{ it.goodsCount }}</div>
        </div>
      </div>
    </div>
    <div class="total">实付款：¥{{ order.totalPrice }}</div>
    <div class="actions" v-if="order.orderStatus === 0">
      <van-button type="danger" @click="onPay">立即支付</van-button>
      <van-button @click="onCancel">取消订单</van-button>
    </div>
    <div class="actions" v-else-if="order.orderStatus === 2">
      <van-button type="danger" :loading="confirming" @click="onConfirm">确认收货</van-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast, showConfirmDialog, showSuccessToast } from 'vant'
import { getOrderDetail, payOrder, cancelOrder, confirmOrder } from '@/api/c'

const route = useRoute()
const router = useRouter()
const order = ref(null)
const items = ref([])
const confirming = ref(false)

const back = () => router.back()
const statusText = (s) => ['待支付', '待发货', '待收货', '已完成', '已关闭'][s] || ''

const load = async () => {
  try {
    const { data } = await getOrderDetail(route.params.orderNo)
    order.value = data.order
    items.value = data.items || []
  } catch (e) {
    /* 拦截器提示 */
  }
}
const onPay = async () => {
  try {
    await payOrder(order.value.orderNo)
    showToast('支付成功')
    load()
  } catch (e) {}
}
const onCancel = async () => {
  try {
    await cancelOrder(order.value.orderNo)
    showToast('已取消')
    load()
  } catch (e) {}
}
const onConfirm = async () => {
  try {
    await showConfirmDialog({
      title: '确认收货',
      message: '请收到货以后再点击确认收货，确认已经收到货了吗？',
      confirmButtonText: '确认已收到',
      cancelButtonText: '再等等'
    })
  } catch (e) {
    return
  }
  confirming.value = true
  try {
    await confirmOrder(order.value.orderNo)
    showSuccessToast('已确认收货，订单完成')
    load()
  } catch (e) {
    /* 拦截器已提示业务错误 */
  } finally {
    confirming.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.status {
  background: #fff;
  padding: 12px;
  margin: 10px;
  border-radius: var(--radius);
  color: var(--brand-red);
  font-weight: 600;
}
.addr {
  background: #fff;
  padding: 12px;
  margin: 0 10px 10px;
  border-radius: var(--radius);
  font-size: 14px;
}
.addr-detail {
  color: #666;
  margin-top: 4px;
}
.items {
  background: #fff;
  margin: 0 10px 10px;
  border-radius: var(--radius);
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
.total {
  background: #fff;
  padding: 12px;
  margin: 0 10px 10px;
  border-radius: var(--radius);
  text-align: right;
  font-size: 15px;
}
.actions {
  display: flex;
  gap: 10px;
  padding: 0 10px 20px;
}
</style>
