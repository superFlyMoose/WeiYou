<template>
  <div>
    <van-nav-bar :title="isEdit ? '编辑地址' : '新增地址'" left-arrow @click-left="back" />
    <van-cell-group inset>
      <van-field v-model="form.userName" label="收货人" placeholder="请输入收货人" />
      <van-field v-model="form.userPhone" label="手机号" placeholder="请输入手机号" />
      <van-field v-model="form.provinceName" label="省" placeholder="如：广东省" />
      <van-field v-model="form.cityName" label="市" placeholder="如：深圳市" />
      <van-field v-model="form.detailAddress" label="详细地址" placeholder="街道、门牌号" />
      <van-cell title="设为默认">
        <template #right-icon>
          <van-switch v-model="isDefault" />
        </template>
      </van-cell>
    </van-cell-group>
    <div class="btn-row">
      <van-button type="primary" block round @click="onSave">保存</van-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getAddressDetail, addAddress, updateAddress } from '@/api/c'

const route = useRoute()
const router = useRouter()
const id = route.query.id
const isEdit = computed(() => !!id)
const isDefault = ref(false)
const form = ref({
  userName: '',
  userPhone: '',
  provinceName: '',
  cityName: '',
  detailAddress: ''
})

const back = () => router.back()

const onSave = async () => {
  const f = form.value
  if (!f.userName || !f.userPhone || !f.provinceName || !f.cityName || !f.detailAddress) {
    showToast('请填写完整的收货人、手机号和地址')
    return
  }
  const payload = { ...form.value, defaultFlag: isDefault.value ? 1 : 0 }
  try {
    if (isEdit.value) {
      payload.addressId = Number(id)
      await updateAddress(payload)
    } else {
      await addAddress(payload)
    }
    showToast('保存成功')
    router.back()
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(async () => {
  if (isEdit.value) {
    try {
      const { data } = await getAddressDetail(id)
      form.value = {
        userName: data.userName,
        userPhone: data.userPhone,
        provinceName: data.provinceName,
        cityName: data.cityName,
        detailAddress: data.detailAddress
      }
      isDefault.value = data.defaultFlag === 1
    } catch (e) {
      /* 拦截器提示 */
    }
  }
})
</script>

<style scoped>
.btn-row {
  padding: 16px;
}
</style>
