<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">评论管理</div>
        <div class="ph-desc">审核商品评价内容，命中敏感词规则的评论会自动进入待审核</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="panel-toolbar">
        <el-radio-group v-model="statusFilter" @change="load">
          <el-radio-button :value="''">全部</el-radio-button>
          <el-radio-button :value="0">待审核</el-radio-button>
          <el-radio-button :value="1">通过</el-radio-button>
          <el-radio-button :value="2">驳回</el-radio-button>
        </el-radio-group>
      </div>

      <el-table :data="rows" border stripe v-loading="loading">
        <el-table-column label="#" width="64" align="center">
          <template #default="{ $index }">{{ indexNo($index) }}</template>
        </el-table-column>
        <el-table-column prop="userName" label="用户" width="120" />
        <el-table-column prop="goodsId" label="商品ID" width="90" />
        <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
        <el-table-column prop="rating" label="评分" width="70" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status !== 1"
              type="success"
              size="small"
              @click="onAudit(row.commentId, 1)"
            >通过</el-button>
            <el-button
              v-if="row.status !== 2"
              type="warning"
              size="small"
              @click="onAudit(row.commentId, 2)"
            >驳回</el-button>
            <el-button type="danger" size="small" @click="onDelete(row.commentId)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !rows.length" description="暂无评论" />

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
import { showConfirmDialog, showSuccessToast } from 'vant'
import { getCommentList, auditComment, deleteComment } from '@/api/b'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const statusFilter = ref('')

const indexNo = (i) => (pageNum.value - 1) * pageSize.value + i + 1

const statusText = (s) => ({ 0: '待审核', 1: '通过', 2: '驳回' }[s] ?? '未知')
const statusType = (s) => ({ 0: 'warning', 1: 'success', 2: 'danger' }[s] ?? 'info')

const load = async () => {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (statusFilter.value !== '') params.status = statusFilter.value
    const { data } = await getCommentList(params)
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    /* 拦截器提示 */
  } finally {
    loading.value = false
  }
}

const onPage = (p) => {
  pageNum.value = p
  load()
}

const onAudit = async (id, status) => {
  try {
    await auditComment(id, status)
    showSuccessToast(status === 1 ? '已通过' : '已驳回')
    load()
  } catch (e) {
    /* 拦截器提示 */
  }
}

const onDelete = async (id) => {
  try {
    await showConfirmDialog({ title: '确认删除', message: '删除后用户端将不再展示该评论' })
  } catch {
    return
  }
  try {
    await deleteComment(id)
    showSuccessToast('已删除')
    load()
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(load)
</script>
