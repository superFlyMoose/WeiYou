<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">商品管理</div>
        <div class="ph-desc">维护商品资料、上下架状态与库存</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="goAdd">新增商品</el-button>
      </div>
    </div>

    <div class="panel">
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column label="#" width="64" align="center">
          <template #default="{ $index }">{{ indexNo($index) }}</template>
        </el-table-column>
        <el-table-column label="封面" width="72">
          <template #default="{ row }">
            <el-image
              :src="row.goodsCoverImg"
              :preview-src-list="[row.goodsCoverImg]"
              preview-teleported
              fit="cover"
              style="width: 48px; height: 48px; border-radius: 6px"
            />
          </template>
        </el-table-column>
        <el-table-column prop="goodsName" label="名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="价格" width="96" sortable :sort-method="(a, b) => a.sellingPrice - b.sellingPrice">
          <template #default="{ row }">
            <span class="price">¥{{ row.sellingPrice }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="stockNum" label="库存" width="76" />
        <el-table-column prop="goodsSales" label="销量" width="76" />
        <el-table-column label="状态" width="84">
          <template #default="{ row }">
            <el-tag :type="row.goodsStatus === 1 ? 'success' : 'info'">
              {{ row.goodsStatus === 1 ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="onEdit(row)">编辑</el-button>
            <el-button
              size="small"
              :type="row.goodsStatus === 1 ? 'warning' : 'success'"
              @click="onToggle(row)"
            >
              {{ row.goodsStatus === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" description="暂无商品" />

      <el-pagination
        class="pager"
        layout="total, prev, pager, next, jumper"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNum"
        @current-change="onPage"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { getAdminGoodsPage, updateGoodsStatus, deleteGoods } from '@/api/b'
// ElMessage / ElMessageBox 由 unplugin-auto-import 自动按需引入，无需手动 import

const router = useRouter()
const list = ref([])
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)

const indexNo = (i) => (pageNum.value - 1) * pageSize.value + i + 1

const goAdd = () => router.push({ name: 'adminGoodsEdit' })
const onEdit = (g) => router.push({ name: 'adminGoodsEdit', query: { id: g.goodsId } })

const onToggle = async (g) => {
  try {
    await updateGoodsStatus(g.goodsId, g.goodsStatus === 1 ? 0 : 1)
    ElMessage.success('已更新')
    load()
  } catch (e) {
    /* 拦截器统一提示 */
  }
}

const onDelete = async (g) => {
  try {
    await ElMessageBox.confirm(`确定删除商品「${g.goodsName}」？`, '提示', { type: 'warning' })
    await deleteGoods(g.goodsId)
    ElMessage.success('已删除')
    // 删除后若当前页已空且不是第一页，回退一页
    if (list.value.length === 1 && pageNum.value > 1) pageNum.value--
    load()
  } catch (e) {
    /* 取消或失败 */
  }
}

const load = async () => {
  loading.value = true
  try {
    const { data } = await getAdminGoodsPage(pageNum.value, pageSize.value)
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

onMounted(load)
</script>

<style scoped>
.price {
  color: var(--brand-red);
  font-weight: 600;
}
</style>
