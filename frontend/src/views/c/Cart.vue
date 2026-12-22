<template>
  <div>
    <van-nav-bar title="购物车" left-arrow @click-left="onBack" />
    <div class="cart-list">
      <van-checkbox-group v-model="checked">
        <van-cell v-for="item in list" :key="item.cartItemId" class="cart-cell">
          <template #icon>
            <van-checkbox :name="item.cartItemId" class="cb" />
          </template>
          <div class="cart-item">
            <img :src="item.goodsCoverImg" class="ci-img" alt="cover" />
            <div class="ci-info">
              <div class="ci-name van-ellipsis">{{ item.goodsName }}</div>
              <div class="ci-price">¥{{ item.sellingPrice }}</div>
              <van-stepper
                v-model="item.goodsCount"
                min="1"
                :max="item.stockNum || 99"
                @change="() => onChange(item)"
              />
            </div>
            <van-button size="mini" type="danger" @click="onDelete(item)">删除</van-button>
          </div>
        </van-cell>
      </van-checkbox-group>
      <van-empty v-if="!list.length" description="购物车是空的" />
    </div>
    <van-submit-bar :price="totalPrice" button-text="结算" @submit="onSubmit">
      <van-checkbox v-model="allChecked">全选</van-checkbox>
    </van-submit-bar>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getCartList, updateCart, deleteCart } from '@/api/c'

const router = useRouter()
const list = ref([])
const checked = ref([])

const onBack = () => {
  // 购物车属于底部 TabBar 页面，有历史记录时回退上一页，否则回到首页
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push({ name: 'home' })
  }
}

const totalPrice = computed(() => {
  let sum = 0
  list.value.forEach((item) => {
    if (checked.value.includes(item.cartItemId)) {
      sum += (item.sellingPrice || 0) * (item.goodsCount || 0)
    }
  })
  return Math.round(sum * 100)
})
const allChecked = computed({
  get: () => list.value.length > 0 && checked.value.length === list.value.length,
  set: (val) => {
    checked.value = val ? list.value.map((i) => i.cartItemId) : []
  }
})

const onChange = async (item) => {
  try {
    await updateCart(item.cartItemId, item.goodsCount)
  } catch (e) {
    /* 拦截器提示 */
  }
}
const onDelete = async (item) => {
  try {
    await deleteCart(item.cartItemId)
    list.value = list.value.filter((i) => i.cartItemId !== item.cartItemId)
    checked.value = checked.value.filter((id) => id !== item.cartItemId)
    showToast('已删除')
  } catch (e) {
    /* 拦截器提示 */
  }
}
const onSubmit = () => {
  if (!checked.value.length) {
    showToast('请选择商品')
    return
  }
  router.push({ name: 'orderConfirm', query: { ids: checked.value.join(',') } })
}

onMounted(async () => {
  try {
    const { data } = await getCartList()
    list.value = data || []
  } catch (e) {
    /* 拦截器提示 */
  }
})
</script>

<style scoped>
.cart-list {
  margin: 10px;
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
  overflow: hidden;
}
.cart-cell {
  padding-left: 0;
}
.cb {
  margin-right: 8px;
}
.cart-item {
  display: flex;
  align-items: center;
}
.ci-img {
  width: 60px;
  height: 60px;
  object-fit: cover;
  border-radius: 10px;
}
.ci-info {
  flex: 1;
  padding: 0 10px;
}
.ci-name {
  font-size: 14px;
}
.ci-price {
  color: var(--brand-red);
  font-weight: 600;
  margin: 4px 0;
}
</style>
