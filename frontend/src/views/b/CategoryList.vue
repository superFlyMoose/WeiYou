<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">分类管理</div>
        <div class="ph-desc">维护商品分类层级与排序，支持三级分类</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openAdd">新增分类</el-button>
      </div>
    </div>

    <div class="panel">
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column label="#" width="64" align="center">
          <template #default="{ $index }">{{ indexNo($index) }}</template>
        </el-table-column>
        <el-table-column prop="categoryName" label="分类名称" min-width="200" show-overflow-tooltip />
        <el-table-column label="层级" width="110">
          <template #default="{ row }">
            <el-tag :type="levelType(row.categoryLevel)">
              {{ row.categoryLevel }} 级
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="父级分类" width="140">
          <template #default="{ row }">
            <span v-if="!row.parentId" class="muted">—</span>
            <span v-else>ID {{ row.parentId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="categoryRank" label="排序" width="90" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" description="暂无分类" />

      <el-pagination
        class="pager"
        layout="total, prev, pager, next, jumper"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNum"
        @current-change="onPage"
      />
    </div>

    <el-dialog v-model="show" :title="editing ? '编辑分类' : '新增分类'" width="440px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="form.categoryName" placeholder="如：手机数码" maxlength="30" show-word-limit />
        </el-form-item>
        <el-form-item label="分类层级" prop="categoryLevel">
          <el-radio-group v-model="form.categoryLevel">
            <el-radio-button :value="1">1 级</el-radio-button>
            <el-radio-button :value="2">2 级</el-radio-button>
            <el-radio-button :value="3">3 级</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="父级ID">
          <el-input-number v-model="form.parentId" :min="0" :controls="false" style="width: 100%" />
          <div class="tip">一级分类填 0</div>
        </el-form-item>
        <el-form-item label="排序" prop="categoryRank">
          <el-input-number v-model="form.categoryRank" :min="0" :controls="false" style="width: 100%" />
          <div class="tip">数字越小越靠前</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="show = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { getAdminCategoryPage, addCategory, updateCategory, deleteCategory } from '@/api/b'

const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

const indexNo = (i) => (pageNum.value - 1) * pageSize.value + i + 1

const show = ref(false)
const editing = ref(false)
const saving = ref(false)
const formRef = ref(null)
const form = ref(emptyForm())

function emptyForm() {
  return { categoryId: null, categoryName: '', categoryLevel: 1, parentId: 0, categoryRank: 0 }
}

const rules = {
  categoryName: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
  categoryLevel: [{ required: true, message: '请选择分类层级', trigger: 'change' }]
}

const levelType = (lv) => ({ 1: 'primary', 2: 'success', 3: 'warning' }[lv] || 'info')

const load = async () => {
  loading.value = true
  try {
    const { data } = await getAdminCategoryPage(pageNum.value, pageSize.value)
    list.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

const onPage = (p) => {
  pageNum.value = p
  load()
}

const openAdd = () => {
  editing.value = false
  form.value = emptyForm()
  show.value = true
  formRef.value && formRef.value.clearValidate()
}

const openEdit = (c) => {
  editing.value = true
  form.value = {
    categoryId: c.categoryId,
    categoryName: c.categoryName,
    categoryLevel: c.categoryLevel,
    parentId: c.parentId ?? 0,
    categoryRank: c.categoryRank ?? 0
  }
  show.value = true
  formRef.value && formRef.value.clearValidate()
}

const onSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editing.value) await updateCategory(form.value)
    else await addCategory(form.value)
    ElMessage.success('保存成功')
    show.value = false
    // 新增后跳到最后一页，保证能看到新记录
    if (!editing.value) pageNum.value = Math.max(1, Math.ceil((total.value + 1) / pageSize.value))
    load()
  } catch (e) {
    /* 拦截器统一提示 */
  } finally {
    saving.value = false
  }
}

const onDelete = async (c) => {
  try {
    await ElMessageBox.confirm(`确定删除分类「${c.categoryName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteCategory(c.categoryId)
    ElMessage.success('已删除')
    if (list.value.length === 1 && pageNum.value > 1) pageNum.value--
    load()
  } catch (e) {
    /* 拦截器统一提示 */
  }
}

onMounted(load)
</script>

<style scoped>
.muted {
  color: var(--text-2);
}
.tip {
  font-size: 12px;
  line-height: 18px;
  color: var(--text-2);
}
</style>
