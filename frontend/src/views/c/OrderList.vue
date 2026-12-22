<template>
  <div>
    <van-nav-bar title="我的订单" left-arrow @click-left="back" />
    <van-tabs v-model="active" @change="load">
      <van-tab title="全部" />
      <van-tab title="待支付" />
      <van-tab title="待发货" />
      <van-tab title="待收货" />
      <van-tab title="已完成" />
    </van-tabs>
    <div class="order" v-for="o in list" :key="o.orderId" @click="goDetail(o)">
      <div class="o-top">
        <span class="o-no">订单号 {{ o.orderNo }}</span>
        <span class="o-status">{{ statusText(o.orderStatus) }}</span>
      </div>
      <div class="o-mid">收货人 {{ o.userName }} · 实付 ¥{{ o.totalPrice }}</div>
      <div class="o-actions">
        <van-button v-if="o.orderStatus === 0" size="mini" type="danger" @click.stop="onPay(o)">
          支付
        </van-button>
        <van-button v-if="o.orderStatus === 0" size="mini" @click.stop="onCancel(o)">取消</van-button>
        <van-button v-if="o.orderStatus === 1" size="mini" @click.stop="onShipTip">提醒发货</van-button>
        <van-button
          v-if="o.orderStatus === 2"
          size="mini"
          type="danger"
          :loading="confirmingNo === o.orderNo"
          @click.stop="onConfirm(o)"
        >确认收货</van-button>
      </div>
    </div>
    <van-empty v-if="!list.length" description="暂无订单" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast, showConfirmDialog, showSuccessToast } from 'vant'
import { getOrderList, payOrder, cancelOrder, confirmOrder } from '@/api/c'

const router = useRouter()
const route = useRoute()
const active = ref(0)
const statusMap = [null, 0, 1, 2, 3]
const list = ref([])
// 正在确认收货的订单号：锁定按钮防止重复点击（后端也有 CAS 兜底，双保险）
const confirmingNo = ref('')

const back = () => router.back()
const statusText = (s) => ['待支付', '待发货', '待收货', '已完成', '已关闭'][s] || ''
const goDetail = (o) => router.push({ name: 'orderDetail', params: { orderNo: o.orderNo } })

const load = async () => {
  try {
    const { data } = await getOrderList(statusMap[active.value])
    list.value = data || []
  } catch (e) {
    list.value = []
  }
}
const onPay = async (o) => {
  try {
    await payOrder(o.orderNo)
    showToast('支付成功')
    load()
  } catch (e) {}
}
const onCancel = async (o) => {
  try {
    await cancelOrder(o.orderNo)
    showToast('已取消')
    load()
  } catch (e) {}
}
const onShipTip = () => showToast('已提醒商家发货')
const onConfirm = async (o) => {
  // 二次确认，避免误点；用户点取消时 showConfirmDialog 会 reject，静默忽略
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
  if (confirmingNo.value) return
  confirmingNo.value = o.orderNo
  try {
    await confirmOrder(o.orderNo)
    showSuccessToast('已确认收货，订单完成')
    load()
  } catch (e) {
    /* 拦截器已提示业务错误（如订单状态已变更） */
  } finally {
    confirmingNo.value = ''
  }
}

onMounted(() => {
  // 支持从「我的」页带 status 进入，预选对应 Tab（0 待支付 / 1 待发货 / 2 待收货 / 3 已完成）
  const q = route.query.status
  if (q !== undefined && q !== null && q !== '') {
    const idx = statusMap.indexOf(Number(q))
    if (idx >= 0) active.value = idx
  }
  load()
})
</script>

<style scoped>
.order {
  background: #fff;
  margin: 10px;
  border-radius: 8px;
  padding: 12px;
}
.o-top {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
}
.o-no {
  color: #666;
}
.o-status {
  color: #f5455a;
}
.o-mid {
  color: #333;
  margin: 8px 0;
  font-size: 14px;
}
.o-actions {
  text-align: right;
  display: flex;
  gap: 8px;
  justify-content: flex-end;
}
</style>
