<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">敏感词规则</div>
        <div class="ph-desc">命中 BLOCK 规则直接拦截评论，REVIEW 规则转人工审核</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="onAdd">新增规则</el-button>
      </div>
    </div>

    <div class="panel">
      <el-table :data="rows" border stripe v-loading="loading">
        <el-table-column label="#" width="64" align="center">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column prop="ruleName" label="规则名" width="160" />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag>{{ typeText(row.ruleType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="ruleValue" label="匹配值" min-width="160" show-overflow-tooltip />
        <el-table-column prop="matchScope" label="作用域" width="110" />
        <el-table-column label="处置" width="100">
          <template #default="{ row }">
            <el-tag :type="row.action === 'BLOCK' ? 'danger' : 'warning'">
              {{ row.action === 'BLOCK' ? '拦截' : '转审核' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="hitCount" label="命中数" width="80" />
        <el-table-column label="启用" width="90">
          <template #default="{ row }">
            <el-switch
              :model-value="row.enabled === 1"
              @change="(v) => onToggle(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="70" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="onEdit(row)">编辑</el-button>
            <el-button type="danger" size="small" @click="onDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !rows.length" description="暂无规则" />
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑规则' : '新增规则'" width="480px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="规则名">
          <el-input v-model="form.ruleName" placeholder="如：违规词拦截" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.ruleType" style="width: 100%">
            <el-option label="关键词 KEYWORD" value="KEYWORD" />
            <el-option label="正则 REGEX" value="REGEX" />
            <el-option label="黑名单 BLACKLIST" value="BLACKLIST" />
            <el-option label="重复内容 REPEAT" value="REPEAT" />
          </el-select>
        </el-form-item>
        <el-form-item label="匹配值">
          <el-input
            v-model="form.ruleValue"
            :placeholder="form.ruleType === 'REPEAT' ? '天数，如 7' : '关键词用逗号分隔 / 正则'"
          />
        </el-form-item>
        <el-form-item label="作用域">
          <el-input v-model="form.matchScope" placeholder="留空表示全站" />
        </el-form-item>
        <el-form-item label="处置">
          <el-select v-model="form.action" style="width: 100%">
            <el-option label="拦截 BLOCK" value="BLOCK" />
            <el-option label="转人工审核 REVIEW" value="REVIEW" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { showConfirmDialog, showSuccessToast } from 'vant'
import { getSensitiveWordList, saveSensitiveWord, deleteSensitiveWord } from '@/api/b'

const rows = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const editing = ref(false)
const form = ref(emptyForm())

function emptyForm() {
  return {
    id: null,
    ruleName: '',
    ruleType: 'KEYWORD',
    ruleValue: '',
    matchScope: '',
    action: 'BLOCK',
    enabled: 1,
    sort: 0,
    remark: ''
  }
}

const typeText = (t) =>
  ({ KEYWORD: '关键词', REGEX: '正则', BLACKLIST: '黑名单', REPEAT: '重复内容' }[t] ?? t)

const load = async () => {
  loading.value = true
  try {
    const { data } = await getSensitiveWordList()
    rows.value = data || []
  } catch (e) {
    /* 拦截器提示 */
  } finally {
    loading.value = false
  }
}

const onAdd = () => {
  editing.value = false
  form.value = emptyForm()
  dialogVisible.value = true
}

const onEdit = (row) => {
  editing.value = true
  form.value = { ...row, enabled: row.enabled === 1 ? 1 : 0 }
  dialogVisible.value = true
}

const onSave = async () => {
  try {
    await saveSensitiveWord(form.value)
    showSuccessToast('已保存')
    dialogVisible.value = false
    load()
  } catch (e) {
    /* 拦截器提示 */
  }
}

const onToggle = async (row, val) => {
  try {
    await saveSensitiveWord({ ...row, enabled: val ? 1 : 0 })
  } catch (e) {
    /* 拦截器提示 */
  }
}

const onDelete = async (id) => {
  try {
    await showConfirmDialog({ title: '确认删除', message: '删除后该规则立即失效' })
  } catch {
    return
  }
  try {
    await deleteSensitiveWord(id)
    showSuccessToast('已删除')
    load()
  } catch (e) {
    /* 拦截器提示 */
  }
}

onMounted(load)
</script>
