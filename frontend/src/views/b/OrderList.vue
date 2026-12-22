<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">订单管理</div>
        <div class="ph-desc">查看与处理顾客订单，支持按状态筛选</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="panel-toolbar">
        <el-radio-group v-model="statusFilter" @change="onFilterChange">
          <el-radio-button :value="''">全部</el-radio-button>
          <el-radio-button :value="0">待支付</el-radio-button>
          <el-radio-button :value="1">待发货</el-radio-button>
          <el-radio-button :value="2">待收货</el-radio-button>
          <el-radio-button :value="3">已完成</el-radio-button>
        </el-radio-group>
      </div>

      <el-table :data="rows" border stripe v-loading="loading">
        <el-table-column label="#" width="64" align="center">
          <template #default="{ $index }">{{ indexNo($index) }}</template>
        </el-table-column>
        <el-table-column prop="orderNo" label="订单号" min-width="180" show-overflow-tooltip />
        <el-table-column prop="userName" label="收货人" width="120" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }"><span class="price">¥{{ row.totalPrice }}</span></template>
        </el-table-column>
        <el-table-column prop="createTime" label="下单时间" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.orderStatus)">{{ statusText(row.orderStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.orderStatus === 1"
              size="small"
              type="primary"
              @click="onShip(row)"
            >发货</el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !rows.length" description="暂无订单" />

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
import { Refresh } from '@element-plus/icons-vue'
import { getAdminOrderPage, shipOrder } from '@/api/b'
// ElMessage 由 unplugin-auto-import 自动按需引入，无需手动 import

const statusFilter = ref('')
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)

const indexNo = (i) => (pageNum.value - 1) * pageSize.value + i + 1

const statusText = (s) => (['待支付', '待发货', '待收货', '已完成', '已关闭'][s] || '未知')
const statusType = (s) => (['warning', 'info', 'primary', 'success', 'info'][s] || 'info')

const load = async () => {
  loading.value = true
  try {
    const status = statusFilter.value === '' ? null : Number(statusFilter.value)
    const { data } = await getAdminOrderPage(status, pageNum.value, pageSize.value)
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

const onFilterChange = () => {
  pageNum.value = 1
  load()
}

const onPage = (p) => {
  pageNum.value = p
  load()
}

const onShip = async (o) => {
  try {
    await shipOrder(o.orderNo)
    ElMessage.success('已发货')
    load()
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(load)
</script>

<style scoped>
.price {
  color: var(--brand-red);
  font-weight: 600;
}
.muted {
  color: var(--text-2);
}
</style>
