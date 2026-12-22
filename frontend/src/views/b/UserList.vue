<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">用户管理</div>
        <div class="ph-desc">查看注册用户与角色，超级管理员可在此管理权限</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="panel">
      <el-table :data="rows" border stripe v-loading="loading">
        <el-table-column label="#" width="64" align="center">
          <template #default="{ $index }">{{ indexNo($index) }}</template>
        </el-table-column>
        <el-table-column prop="nickName" label="昵称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="loginName" label="登录名" min-width="140" show-overflow-tooltip />
        <el-table-column prop="introduceSign" label="签名" min-width="180" show-overflow-tooltip />
        <el-table-column label="角色" width="120">
          <template #default="{ row }">
            <el-tag :type="row.isAdmin === 1 ? 'danger' : 'info'">
              {{ row.isAdmin === 1 ? '管理员' : '普通用户' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !rows.length" description="暂无用户" />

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
import { getAdminUserPage } from '@/api/b'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)

const indexNo = (i) => (pageNum.value - 1) * pageSize.value + i + 1

const load = async () => {
  loading.value = true
  try {
    const { data } = await getAdminUserPage(pageNum.value, pageSize.value)
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    rows.value = []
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
