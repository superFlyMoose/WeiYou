<template>
  <div>
    <van-nav-bar title="商品搜索" left-arrow @click-left="back" />
    <van-search
      v-model="keyword"
      show-action
      placeholder="搜索商品"
      @search="onSearch"
    >
      <template #action>
        <span class="search-action" @click="onSearch">搜索</span>
      </template>
    </van-search>

    <div class="hot" v-if="!searched">
      <div class="ui-section" style="padding-left: 14px">热门搜索</div>
      <div class="chips">
        <span
          class="chip tap"
          v-for="k in hots"
          :key="k"
          @click="search(k)"
        >{{ k }}</span>
      </div>
    </div>

    <template v-else>
      <div class="ui-section" style="padding-left: 14px">
        搜索结果
        <span class="more">共 {{ list.length }} 件</span>
      </div>
      <div class="goods-grid">
        <GoodsCard v-for="g in list" :key="g.goodsId" :goods="g" />
      </div>
      <van-empty v-if="!list.length" description="没有找到相关商品" />
    </template>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import GoodsCard from '@/components/GoodsCard.vue'
import { searchGoods } from '@/api/c'

const keyword = ref('')
const list = ref([])
const searched = ref(false)
const router = useRouter()
const hots = ['手机', '耳机', '男装', '零食', '数码', '美妆']

const back = () => router.back()
const search = (k) => {
  keyword.value = k
  onSearch()
}
const onSearch = async () => {
  if (!keyword.value) return
  try {
    const { data } = await searchGoods(keyword.value)
    list.value = data.items || []
    searched.value = true
  } catch (e) {
    /* 拦截器提示 */
  }
}
</script>

<style scoped>
.search-action {
  color: var(--primary, #1989fa);
  font-size: 14px;
  padding: 0 4px;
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
  background: var(--card);
  color: var(--text);
  font-size: 13px;
  padding: 6px 14px;
  border-radius: 16px;
  box-shadow: var(--shadow-sm);
}
.goods-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 0 10px 10px;
}
</style>
