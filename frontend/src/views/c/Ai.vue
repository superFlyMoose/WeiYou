<template>
  <div class="ai-page">
    <van-tabs v-model:active="tab" sticky>
      <!-- 智能导购（SSE 流式，支持多轮记忆 + 历史记录） -->
      <van-tab title="智能导购">
        <div class="guide">
          <div class="chat" ref="chatRef">
            <div v-if="!messages.length && !streaming" class="placeholder">
              我是唯优智能导购 👋<br />
              告诉我你想买什么、送给谁、预算多少，我来帮你挑～
            </div>

            <div v-for="(m, i) in messages" :key="i" class="row" :class="m.role">
              <div class="bubble">
                <span class="role">{{ m.role === 'user' ? '我' : '导购' }}</span>
                <span class="text">{{ m.content }}<i v-if="m.role === 'ai' && streaming && i === messages.length - 1" class="cursor">▋</i></span>
              </div>
              <div class="rec" v-if="m.role === 'ai' && m.recommend && m.recommend.length">
                <div class="rec-title">为你推荐</div>
                <div class="goods-grid">
                  <GoodsCard v-for="g in m.recommend" :key="g.goodsId" :goods="g" />
                </div>
              </div>
            </div>
          </div>

          <div class="input-bar">
            <van-field
              v-model="question"
              placeholder="例如：送闺蜜的生日礼物，预算 200 以内"
              :border="false"
              @keyup.enter="send"
            />
            <van-button type="primary" :loading="streaming" loading-text="思考中" @click="send">
              发送
            </van-button>
            <van-button v-if="messages.length" size="small" plain @click="clearChat">清空</van-button>
          </div>
        </div>
      </van-tab>

      <!-- 语义搜索（向量召回） -->
      <van-tab title="语义搜索">
        <div class="semantic">
          <van-search
            v-model="kw"
            show-action
            placeholder="用一句话描述你想找的，比如「学生党平价耳机」"
            @search="doSearch"
            @cancel="kw = ''"
          />

          <div class="hot" v-if="!searched">
            <div class="ui-section" style="padding-left: 14px">试试这样问</div>
            <div class="chips">
              <span class="chip tap" v-for="k in hots" :key="k" @click="quick(k)">{{ k }}</span>
            </div>
          </div>

          <template v-else>
            <div class="ui-section" style="padding-left: 14px">
              语义搜索结果
              <span class="more">共 {{ results.length }} 件</span>
            </div>
            <div class="goods-grid">
              <GoodsCard v-for="g in results" :key="g.goodsId" :goods="g" />
            </div>
            <van-empty v-if="!results.length" description="没有匹配的语义结果，换个说法试试" />
          </template>
        </div>
      </van-tab>
    </van-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { showToast } from 'vant'
import GoodsCard from '@/components/GoodsCard.vue'
import { aiSemanticSearch } from '@/api/c'
import { auth } from '@/utils/auth'

const tab = ref(0)

// 智能导购（SSE + 多轮记忆 + 历史持久化）
const question = ref('')
const messages = ref([])          // 对话流：{ role:'user'|'ai', content, recommend:[] }
const streaming = ref(false)
const convId = ref('')            // 会话 ID，前端生成并复用，后端据此关联多轮记忆
const chatRef = ref(null)
let es = null
const STORE_KEY = 'weiyou_ai_conv'

const genId = () => 'c_' + Math.random().toString(36).slice(2) + Date.now().toString(36)
const persist = () => {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify({ convId: convId.value, messages: messages.value }))
  } catch (e) { /* 忽略持久化异常（如隐私模式） */ }
}

// 进入页面时恢复历史会话（刷新后仍能看到之前问过的记录）
onMounted(() => {
  try {
    const raw = localStorage.getItem(STORE_KEY)
    if (raw) {
      const o = JSON.parse(raw)
      convId.value = o.convId || ''
      messages.value = Array.isArray(o.messages) ? o.messages : []
    }
  } catch (e) { /* 忽略损坏的本地数据 */ }
  if (!convId.value) convId.value = genId()
})

const scrollChat = async () => {
  await nextTick()
  if (chatRef.value) chatRef.value.scrollTop = chatRef.value.scrollHeight
}

const send = () => {
  const q = question.value.trim()
  if (!q || streaming.value) return
  if (!auth.getToken()) {
    showToast('请先登录后再使用 AI 导购')
    return
  }
  if (es) es.close()

  // 追加用户消息 + 占位导购消息（流式填充）
  messages.value.push({ role: 'user', content: q })
  const aiMsg = { role: 'ai', content: '', recommend: [] }
  messages.value.push(aiMsg)
  question.value = ''
  streaming.value = true
  scrollChat()
  persist()

  // 并行：语义召回「为你推荐」商品卡片（挂到当前这轮导购消息上）
  aiSemanticSearch(q, 4)
    .then(({ data }) => { aiMsg.recommend = data || []; persist() })
    .catch(() => {})

  // SSE 流式导购：EventSource 不能带 Authorization 头，令牌走 ?token=；convId 走 ?convId= 关联多轮
  const base = import.meta.env.VITE_API_BASE || '/api'
  const token = auth.getToken()
  const url = `${base}/c/ai/guide/stream?q=${encodeURIComponent(q)}&convId=${encodeURIComponent(convId.value)}&token=${encodeURIComponent(token)}`
  es = new EventSource(url)
  es.onmessage = (e) => {
    if (e.data) {
      aiMsg.content += e.data
      scrollChat()
    }
  }
  es.onerror = () => {
    streaming.value = false
    if (es) {
      es.close()
      es = null
    }
    // 正常结束也会触发 onerror（连接关闭），仅当完全无内容时才提示服务不可用
    if (!aiMsg.content) {
      showToast('导购服务暂不可用，请确认后端已启动 AI 依赖（SiliconFlow（云端大模型）+ Redis Stack）')
    }
    persist()
  }
}

// 清空对话：生成新会话 ID，历史记忆与本地记录一并清零
const clearChat = () => {
  if (es) es.close()
  es = null
  convId.value = genId()
  messages.value = []
  streaming.value = false
  persist()
}

// 语义搜索
const kw = ref('')
const results = ref([])
const searched = ref(false)
const hots = [
  '送闺蜜的生日礼物，预算200内',
  '学生党平价蓝牙耳机',
  '送长辈的养生礼品',
  '周末露营装备',
  '办公室解压小物件'
]

const doSearch = async () => {
  const q = kw.value.trim()
  if (!q) return
  try {
    const { data } = await aiSemanticSearch(q, 8)
    results.value = data || []
    searched.value = true
  } catch (e) {
    /* 拦截器已提示 */
  }
}
const quick = (k) => {
  kw.value = k
  doSearch()
}

onBeforeUnmount(() => {
  if (es) es.close()
})
</script>

<style scoped>
.ai-page {
  min-height: 100vh;
  background: var(--bg, #f5f6f8);
}
.guide {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 96px);
}
.chat {
  flex: 1;
  overflow-y: auto;
  padding: 14px;
}
.placeholder {
  margin-top: 30%;
  text-align: center;
  color: var(--text-2, #969799);
  font-size: 14px;
  line-height: 1.8;
}
.row {
  display: flex;
  flex-direction: column;
  margin-bottom: 14px;
}
.row.user {
  align-items: flex-end;
}
.row.ai {
  align-items: flex-start;
}
.bubble {
  max-width: 86%;
  background: var(--card, #fff);
  border-radius: 12px;
  padding: 12px 14px;
  box-shadow: var(--shadow-sm, 0 1px 4px rgba(0, 0, 0, 0.06));
  font-size: 15px;
  line-height: 1.7;
  color: var(--text, #323233);
}
.row.user .bubble {
  background: var(--brand-gradient, linear-gradient(135deg, #4a90ff, #2b6cff));
  color: #fff;
}
.bubble .role {
  display: inline-block;
  background: rgba(0, 0, 0, 0.06);
  color: var(--text-2, #969799);
  font-size: 12px;
  padding: 1px 8px;
  border-radius: 10px;
  margin-right: 8px;
  vertical-align: middle;
}
.row.user .bubble .role {
  background: rgba(255, 255, 255, 0.25);
  color: #fff;
}
.cursor {
  display: inline-block;
  margin-left: 1px;
  animation: blink 1s steps(2, start) infinite;
  color: var(--brand, #2b6cff);
  font-style: normal;
}
@keyframes blink {
  to {
    visibility: hidden;
  }
}
.rec {
  margin-top: 10px;
  width: 100%;
}
.rec-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text, #323233);
  margin-bottom: 10px;
}
.input-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: var(--card, #fff);
  box-shadow: 0 -1px 6px rgba(0, 0, 0, 0.05);
}
.input-bar :deep(.van-field) {
  flex: 1;
  background: var(--bg, #f5f6f8);
  border-radius: 20px;
  padding: 2px 14px;
}
.input-bar :deep(.van-button) {
  flex-shrink: 0;
  border-radius: 20px;
}
.semantic {
  padding-bottom: 14px;
}
.hot {
  margin-top: 8px;
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding: 0 14px 14px;
}
.chip {
  background: var(--card, #fff);
  color: var(--text, #323233);
  font-size: 13px;
  padding: 6px 14px;
  border-radius: 16px;
  box-shadow: var(--shadow-sm, 0 1px 4px rgba(0, 0, 0, 0.06));
}
.goods-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 0 10px 10px;
}
.ui-section {
  font-size: 15px;
  font-weight: 600;
  color: var(--text, #323233);
  margin: 14px 0 10px;
}
.more {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-2, #969799);
  margin-left: 6px;
}
</style>
