<template>
  <div>
    <van-nav-bar title="收货地址" left-arrow @click-left="back" />
    <van-cell
      v-for="a in list"
      :key="a.addressId"
      :title="a.userName + ' ' + a.userPhone"
      :label="a.provinceName + a.cityName + a.detailAddress"
      :border="true"
      @click="onPick(a)"
    >
      <template #right-icon>
        <div class="ops">
          <van-tag v-if="a.defaultFlag === 1" type="danger" class="tag">默认</van-tag>
          <van-icon name="edit" class="op" @click.stop="onEdit(a)" />
          <van-icon name="delete-o" class="op" @click.stop="onDelete(a)" />
        </div>
      </template>
    </van-cell>
    <van-empty v-if="!list.length" description="暂无收货地址" />
    <van-button type="primary" block round class="add-btn" @click="onAdd">新增地址</van-button>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast, Dialog } from 'vant'
import { getAddressList, deleteAddress } from '@/api/c'

const route = useRoute()
const router = useRouter()
const list = ref([])

const back = () => router.back()
const onAdd = () => router.push({ name: 'addressEdit' })
const onEdit = (a) => router.push({ name: 'addressEdit', query: { id: a.addressId } })
const onPick = (a) => {
  if (route.query.from === 'confirm') {
    router.replace({ name: 'orderConfirm', query: { addressId: a.addressId } })
  }
}
const onDelete = async (a) => {
  await Dialog.confirm({ title: '提示', message: '确定删除该地址？' })
  try {
    await deleteAddress(a.addressId)
    list.value = list.value.filter((x) => x.addressId !== a.addressId)
    showToast('已删除')
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(async () => {
  try {
    const { data } = await getAddressList()
    list.value = data || []
  } catch (e) {
    /* 拦截器提示 */
  }
})
</script>

<style scoped>
.ops {
  display: flex;
  align-items: center;
  gap: 10px;
}
.op {
  font-size: 18px;
}
.tag {
  margin-right: 4px;
}
.add-btn {
  margin: 16px;
  width: calc(100% - 32px);
}
</style>
