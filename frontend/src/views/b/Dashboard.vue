<template>
  <div class="admin-page">
    <div class="page-head">
      <div class="ph-main">
        <div class="ph-title">运营看板</div>
        <div class="ph-desc">商城经营数据总览 · 销售额与订单数仅统计已支付订单</div>
      </div>
      <div class="ph-actions">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新数据</el-button>
      </div>
    </div>

    <!-- 核心指标 -->
    <el-row :gutter="14">
      <el-col v-for="k in kpis" :key="k.label" :span="6">
        <div class="kpi" :style="{ '--kpi': k.color, '--kpi-bg': k.bg }">
          <div class="kpi-icon">
            <el-icon :size="20"><component :is="k.icon" /></el-icon>
          </div>
          <div class="kpi-main">
            <div class="kpi-label">{{ k.label }}</div>
            <div class="kpi-value">
              <span v-if="k.prefix" class="kpi-prefix">{{ k.prefix }}</span>{{ k.value }}
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 趋势 + 订单状态 -->
    <el-row :gutter="14" class="row-gap">
      <el-col :span="16">
        <div class="panel chart-panel">
          <div class="panel-title">
            近 7 日销售趋势
            <span class="panel-hint">柱=订单数（右轴），线=销售额（左轴）</span>
          </div>
          <div ref="trendRef" class="chart chart-lg"></div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="panel chart-panel">
          <div class="panel-title">订单状态分布</div>
          <div ref="statusRef" class="chart chart-lg"></div>
        </div>
      </el-col>
    </el-row>

    <!-- 分类占比 + 库存最低 -->
    <el-row :gutter="14" class="row-gap">
      <el-col :span="12">
        <div class="panel chart-panel">
          <div class="panel-title">
            分类销量占比
            <span class="panel-hint">按销量汇总，取前 6</span>
          </div>
          <div ref="shareRef" class="chart chart-lg"></div>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="panel chart-panel">
          <div class="panel-title">
            库存最低 Top 10
            <span class="panel-hint">按库存升序，优先补货</span>
          </div>
          <div class="low-list">
            <div class="low-head">
              <span class="c-rank">#</span>
              <span class="c-name">商品</span>
              <span class="c-bar">库存水位</span>
              <span class="c-num">库存</span>
            </div>
            <div v-for="(r, i) in lowRows" :key="r.goodsId" class="low-row">
              <span class="c-rank" :class="{ top: i < 3 }">{{ i + 1 }}</span>
              <span class="c-name" :title="r.goodsName">{{ r.goodsName }}</span>
              <span class="c-bar"><i :style="{ width: barWidth(r.stockNum) }"></i></span>
              <span class="c-num">{{ r.stockNum }}</span>
            </div>
            <el-empty v-if="!lowRows.length" description="暂无商品数据" :image-size="60" />
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick, markRaw } from 'vue'
import * as echarts from 'echarts'
import {
  User,
  Goods,
  Tickets,
  ShoppingCart,
  Timer,
  Money,
  TrendCharts,
  Box,
  Refresh
} from '@element-plus/icons-vue'
import {
  getDashboardOverview,
  getSalesTrend,
  getCategoryShare,
  getOrderStatusStat,
  getSeckillStat,
  getLowStock
} from '@/api/b'

const loading = ref(false)
const stats = ref({
  userCount: 0,
  goodsCount: 0,
  orderCount: 0,
  todayOrderCount: 0,
  totalSales: 0,
  todaySales: 0,
  seckill: 0,
  pendingShipCount: 0
})
const lowRows = ref([])

const trendRef = ref(null)
const statusRef = ref(null)
const shareRef = ref(null)
let trendChart = null
let statusChart = null
let shareChart = null

const money = (v) =>
  Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

const kpis = computed(() => {
  const s = stats.value
  return [
    { label: '用户总数', value: s.userCount, color: '#0F7A5C', bg: '#E5F1EC', icon: markRaw(User) },
    { label: '商品总数', value: s.goodsCount, color: '#52c41a', bg: '#eefbe8', icon: markRaw(Goods) },
    { label: '订单总数', value: s.orderCount, color: '#722ed1', bg: '#f4ecfe', icon: markRaw(Tickets) },
    { label: '今日订单', value: s.todayOrderCount, color: '#fa8c16', bg: '#fff3e6', icon: markRaw(ShoppingCart) },
    { label: '累计销售额', value: money(s.totalSales), prefix: '¥', color: '#f5222d', bg: '#feeceb', icon: markRaw(Money) },
    { label: '今日销售额', value: money(s.todaySales), prefix: '¥', color: '#13c2c2', bg: '#e7fafa', icon: markRaw(TrendCharts) },
    { label: '秒杀参与人次', value: s.seckill, color: '#eb2f96', bg: '#fdeaf4', icon: markRaw(Timer) },
    { label: '待发货订单', value: s.pendingShipCount, color: '#faad14', bg: '#fff7e0', icon: markRaw(Box) }
  ]
})

/* 通用图表基线样式 */
const AXIS_LABEL = { color: '#7E837B', fontSize: 12 }
const SPLIT_LINE = { lineStyle: { color: '#EFEDE7' } }

const pad2 = (n) => String(n).padStart(2, '0')

/** 后端返回的 date 可能是 "2026-09-14"、ISO 串或时间戳，统一归一成 "MM-DD" */
function dayKey(v) {
  const s = String(v ?? '')
  const m = s.match(/(\d{4})-(\d{2})-(\d{2})/)
  if (m) return `${m[2]}-${m[3]}`
  if (/^\d+$/.test(s)) {
    const d = new Date(Number(s))
    return `${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
  }
  return s
}

/** 近 n 个自然日（含今天），用于补齐没有订单的日期 */
function lastDays(n) {
  const out = []
  const now = new Date()
  for (let i = n - 1; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i)
    out.push({
      key: `${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`,
      label: `${d.getMonth() + 1}/${d.getDate()}`
    })
  }
  return out
}

function renderTrend(rows = [], days = 7) {
  if (!trendChart) return
  const map = new Map(rows.map((r) => [dayKey(r.date), r]))
  const axis = lastDays(days)
  trendChart.setOption({
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' }
    },
    legend: {
      right: 0,
      top: 0,
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      textStyle: { color: '#7E837B' }
    },
    grid: { left: 4, right: 4, top: 40, bottom: 0, containLabel: true },
    xAxis: {
      type: 'category',
      data: axis.map((d) => d.label),
      axisLine: { lineStyle: { color: '#EBE9E2' } },
      axisTick: { show: false },
      axisLabel: AXIS_LABEL
    },
    yAxis: [
      {
        type: 'value',
        name: '销售额',
        nameTextStyle: AXIS_LABEL,
        splitLine: SPLIT_LINE,
        axisLabel: AXIS_LABEL
      },
      {
        type: 'value',
        name: '订单数',
        minInterval: 1,
        nameTextStyle: AXIS_LABEL,
        splitLine: { show: false },
        axisLabel: AXIS_LABEL
      }
    ],
    series: [
      {
        name: '销售额',
        type: 'line',
        smooth: true,
        symbolSize: 7,
        data: axis.map((d) => Number(map.get(d.key)?.sales) || 0),
        itemStyle: { color: '#0F7A5C' },
        lineStyle: { width: 3, color: '#0F7A5C' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(15,122,92,0.26)' },
            { offset: 1, color: 'rgba(15,122,92,0.02)' }
          ])
        }
      },
      {
        name: '订单数',
        type: 'bar',
        yAxisIndex: 1,
        barWidth: 16,
        data: axis.map((d) => Number(map.get(d.key)?.orderCount) || 0),
        itemStyle: { color: 'rgba(59,164,133,0.4)', borderRadius: [4, 4, 0, 0] }
      }
    ]
  })
}

const ORDER_STATUS = {
  0: { name: '待支付', color: '#faad14' },
  1: { name: '待发货', color: '#0F7A5C' },
  2: { name: '待收货', color: '#5B8DEF' },
  3: { name: '已完成', color: '#52c41a' },
  4: { name: '已关闭', color: '#bfbfbf' }
}

function renderOrderStatus(rows = []) {
  if (!statusChart) return
  const data = rows.map((r) => {
    const meta = ORDER_STATUS[r.orderStatus] || { name: '其他', color: '#d9d9d9' }
    return {
      name: meta.name,
      value: Number(r.cnt) || 0,
      itemStyle: { color: meta.color }
    }
  })
  const total = data.reduce((sum, d) => sum + d.value, 0)
  statusChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}：{c} 单（{d}%）' },
    legend: {
      bottom: 0,
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      textStyle: { color: '#7E837B' }
    },
    graphic: [
      {
        type: 'text',
        left: 'center',
        top: '36%',
        style: { text: String(total), fontSize: 24, fontWeight: 600, fill: '#1F221E' }
      },
      {
        type: 'text',
        left: 'center',
        top: '50%',
        style: { text: '订单总数', fontSize: 12, fill: '#7E837B' }
      }
    ],
    series: [
      {
        type: 'pie',
        radius: ['54%', '74%'],
        center: ['50%', '44%'],
        itemStyle: { borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        labelLine: { show: false },
        emphasis: { scale: true, scaleSize: 6 },
        data
      }
    ]
  })
}

const SHARE_PALETTE = [
  '#0F7A5C',
  '#2E9A7D',
  '#8BBDAD',
  '#95de64',
  '#ffc53d',
  '#ff7875'
]

function renderShare(rows = []) {
  if (!shareChart) return
  const sorted = [...rows].sort((a, b) => (Number(b.sales) || 0) - (Number(a.sales) || 0))
  shareChart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 4, right: 56, top: 8, bottom: 0, containLabel: true },
    xAxis: {
      type: 'value',
      splitLine: SPLIT_LINE,
      axisLabel: AXIS_LABEL
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: sorted.map((r) => r.categoryName),
      axisLine: { lineStyle: { color: '#EBE9E2' } },
      axisTick: { show: false },
      axisLabel: AXIS_LABEL
    },
    series: [
      {
        name: '销量',
        type: 'bar',
        barWidth: 14,
        data: sorted.map((r, i) => ({
          value: Number(r.sales) || 0,
          itemStyle: { color: SHARE_PALETTE[i % SHARE_PALETTE.length], borderRadius: [0, 6, 6, 0] }
        })),
        label: {
          show: true,
          position: 'right',
          color: '#7E837B',
          fontSize: 12,
          formatter: '{c}'
        }
      }
    ]
  })
}

function barWidth(stock) {
  const max = Math.max(...lowRows.value.map((r) => Number(r.stockNum) || 0), 1)
  return `${Math.min(100, ((Number(stock) || 0) / max) * 100).toFixed(1)}%`
}

const onResize = () => {
  trendChart && trendChart.resize()
  statusChart && statusChart.resize()
  shareChart && shareChart.resize()
}

async function load() {
  loading.value = true
  try {
    const [ov, trend, share, status, seckill, low] = await Promise.all([
      getDashboardOverview(),
      getSalesTrend(7),
      getCategoryShare(),
      getOrderStatusStat(),
      getSeckillStat(),
      getLowStock(10)
    ])
    lowRows.value = Array.isArray(low.data) ? low.data : []
    stats.value = {
      userCount: ov.data.userCount || 0,
      goodsCount: ov.data.goodsCount || 0,
      orderCount: ov.data.orderCount || 0,
      todayOrderCount: ov.data.todayOrderCount || 0,
      totalSales: Number(ov.data.totalSales) || 0,
      todaySales: Number(ov.data.todaySales) || 0,
      seckill: seckill.data || 0,
      pendingShipCount: ov.data.pendingShipCount || 0
    }
    await nextTick()
    renderTrend(trend.data || [], 7)
    renderOrderStatus(status.data || [])
    renderShare(share.data || [])
  } catch (e) {
    /* 拦截器统一提示 */
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  trendChart = echarts.init(trendRef.value)
  statusChart = echarts.init(statusRef.value)
  shareChart = echarts.init(shareRef.value)
  window.addEventListener('resize', onResize)
  await load()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  trendChart && trendChart.dispose()
  statusChart && statusChart.dispose()
  shareChart && shareChart.dispose()
})
</script>

<style scoped>
.row-gap {
  margin-top: 14px;
}

/* KPI 卡片 */
.kpi {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  margin-bottom: 14px;
  border-radius: 12px;
  background: var(--card);
  box-shadow: 0 2px 10px rgba(21, 62, 48, 0.06);
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}
.kpi:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 18px rgba(21, 62, 48, 0.12);
}
.kpi-icon {
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--kpi);
  background: var(--kpi-bg);
}
.kpi-main {
  min-width: 0;
}
.kpi-label {
  font-size: 13px;
  color: var(--text-2);
}
.kpi-value {
  margin-top: 2px;
  font-size: 22px;
  font-weight: 600;
  line-height: 1.2;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.kpi-prefix {
  font-size: 14px;
  margin-right: 2px;
  color: var(--text-2);
}

/* 图表面板 */
.chart-panel {
  height: 100%;
}
.panel-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
  color: var(--text);
  margin-bottom: 6px;
}
.panel-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-2);
}
.chart {
  width: 100%;
}
.chart-lg {
  height: 300px;
}

/* 库存最低 Top 10 列表 */
.low-list {
  height: 300px;
  overflow-y: auto;
}
.low-head,
.low-row {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 27px;
  font-size: 13px;
}
.low-head {
  height: 26px;
  font-size: 12px;
  color: var(--text-2);
}
.low-row + .low-row {
  border-top: 1px solid var(--line);
}
.c-rank {
  flex: 0 0 22px;
  text-align: center;
  font-weight: 600;
  color: var(--text-2);
}
.c-rank.top {
  color: var(--brand);
}
.low-head .c-rank {
  font-weight: 400;
}
.c-name {
  flex: 0 0 150px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  color: var(--text);
}
.low-head .c-name {
  color: var(--text-2);
}
.c-bar {
  flex: 1;
  height: 8px;
  border-radius: 4px;
  background: #F6F5F1;
  overflow: hidden;
}
.low-head .c-bar {
  background: transparent;
  height: auto;
}
.c-bar i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: var(--brand-gradient-soft);
  transition: width 0.4s ease;
}
.c-num {
  flex: 0 0 46px;
  text-align: right;
  font-weight: 600;
  color: var(--text);
}
.low-head .c-num {
  font-weight: 400;
  color: var(--text-2);
}
</style>
