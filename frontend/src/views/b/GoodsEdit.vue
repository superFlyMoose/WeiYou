<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">{{ isEdit ? '编辑商品' : '新增商品' }}</div>
        <div class="ph-desc">填写商品资料、价格与库存，支持上传主图</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="ArrowLeft" @click="back">返回</el-button>
        <el-button type="primary" :icon="Check" :loading="saving" @click="onSave">保存</el-button>
      </div>
    </div>

    <div class="panel">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" class="gform">
        <el-form-item label="商品名称" prop="goodsName">
          <el-input v-model="form.goodsName" placeholder="如：iPhone 16 Pro" maxlength="60" show-word-limit />
        </el-form-item>
        <el-form-item label="简介" prop="goodsIntro">
          <el-input v-model="form.goodsIntro" placeholder="一句话卖点" maxlength="120" show-word-limit />
        </el-form-item>
        <el-form-item label="分类ID" prop="goodsCategoryId">
          <el-input-number v-model="form.goodsCategoryId" :min="0" :controls="false" style="width: 200px" />
          <span class="tip">三级分类的 ID</span>
        </el-form-item>
        <el-form-item label="主图">
          <div class="upload-row">
            <el-input v-model="form.goodsCoverImg" placeholder="可手动填写 URL 或上传" style="width: 320px" />
            <el-button :icon="Upload" @click="pickFile">上传主图</el-button>
            <input ref="fileInput" type="file" accept="image/*" hidden @change="onFileChange" />
            <el-image
              v-if="form.goodsCoverImg"
              :src="form.goodsCoverImg"
              fit="cover"
              :preview-src-list="[form.goodsCoverImg]"
              preview-teleported
              style="width: 56px; height: 56px; border-radius: 8px"
            />
          </div>
        </el-form-item>
        <el-form-item label="轮播图">
          <el-input v-model="form.goodsCarousel" placeholder="多个图片地址用逗号分隔" />
        </el-form-item>
        <el-form-item label="原价">
          <el-input-number v-model="form.originalPrice" :min="0" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="售价" prop="sellingPrice">
          <el-input-number v-model="form.sellingPrice" :min="0" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="库存" prop="stockNum">
          <el-input-number v-model="form.stockNum" :min="0" :step="1" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tag" placeholder="如：热销 / 新品" maxlength="30" style="width: 240px" />
        </el-form-item>
        <el-form-item label="详情">
          <el-input v-model="form.goodsDetailContent" type="textarea" :rows="4" placeholder="支持 HTML" />
        </el-form-item>
        <el-form-item label="上架状态">
          <el-switch v-model="onSale" active-text="上架" inactive-text="下架" inline-prompt />
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Check, Upload } from '@element-plus/icons-vue'
import { getAdminGoodsDetail, addGoods, updateGoods, uploadImage } from '@/api/b'
// ElMessage 由 unplugin-auto-import 自动按需引入，无需手动 import

const route = useRoute()
const router = useRouter()
const id = route.query.id
const isEdit = computed(() => !!id)
const onSale = ref(true)
const saving = ref(false)
const formRef = ref(null)
const fileInput = ref(null)

const form = ref({
  goodsName: '',
  goodsIntro: '',
  goodsCategoryId: null,
  goodsCoverImg: '',
  goodsCarousel: '',
  originalPrice: 0,
  sellingPrice: 0,
  stockNum: 0,
  tag: '',
  goodsDetailContent: ''
})

const rules = {
  goodsName: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  goodsCategoryId: [{ required: true, message: '请填写分类ID', trigger: 'blur' }],
  sellingPrice: [{ required: true, message: '请输入售价', trigger: 'blur' }],
  stockNum: [{ required: true, message: '请输入库存', trigger: 'blur' }]
}

const back = () => router.back()

const pickFile = () => fileInput.value && fileInput.value.click()
const onFileChange = async (e) => {
  const file = e.target.files && e.target.files[0]
  if (!file) return
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('图片大小不能超过 10 MB')
    e.target.value = ''
    return
  }
  try {
    const { data } = await uploadImage(file)
    form.value.goodsCoverImg = data.fileUrl
    ElMessage.success('上传成功')
  } catch (err) {
    /* 拦截器提示 */
  } finally {
    e.target.value = ''
  }
}

const onSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (Number(form.value.sellingPrice) < 0 || Number(form.value.stockNum) < 0) {
    ElMessage.warning('售价和库存不能为负数')
    return
  }
  const payload = { ...form.value, goodsStatus: onSale.value ? 1 : 0 }
  saving.value = true
  try {
    if (isEdit.value) {
      payload.goodsId = Number(id)
      await updateGoods(payload)
    } else {
      await addGoods(payload)
    }
    ElMessage.success('保存成功')
    router.back()
  } catch (e) {
    /* 拦截器提示 */
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  if (isEdit.value) {
    try {
      const { data } = await getAdminGoodsDetail(id)
      form.value = {
        goodsName: data.goodsName,
        goodsIntro: data.goodsIntro,
        goodsCategoryId: data.goodsCategoryId,
        goodsCoverImg: data.goodsCoverImg,
        goodsCarousel: data.goodsCarousel,
        originalPrice: data.originalPrice,
        sellingPrice: data.sellingPrice,
        stockNum: data.stockNum,
        tag: data.tag,
        goodsDetailContent: data.goodsDetailContent
      }
      onSale.value = data.goodsStatus === 1
    } catch (e) {
      /* 拦截器提示 */
    }
  }
})
</script>

<style scoped>
.gform {
  max-width: 720px;
}
.upload-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.tip {
  margin-left: 8px;
  font-size: 12px;
  color: var(--text-2);
}
</style>
