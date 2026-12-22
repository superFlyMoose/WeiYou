<template>
  <div class="category-page">
    <van-nav-bar title="分类" />
    <div class="body">
      <div class="left">
        <div
          v-for="c in topCats"
          :key="c.categoryId"
          :class="['left-item', activeId === c.categoryId ? 'active' : '']"
          @click="selectTop(c.categoryId)"
        >
          {{ c.categoryName }}
        </div>
      </div>
      <div class="right">
        <div class="sub-cats">
          <span
            v-for="sc in subCats"
            :key="sc.categoryId"
            :class="['sub-cat', activeSub === sc.categoryId ? 'active' : '']"
            @click="selectSub(sc.categoryId)"
          >
            {{ sc.categoryName }}
          </span>
          <van-empty v-if="!subCats.length" description="暂无子分类" />
        </div>
        <div class="goods-grid">
          <GoodsCard v-for="g in goods" :key="g.goodsId" :goods="g" />
        </div>
        <van-empty v-if="!goods.length" description="该分类暂无商品" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import GoodsCard from '@/components/GoodsCard.vue'
import { getGoodsCategories, getGoodsList } from '@/api/c'

const route = useRoute()
const allCats = ref([])
const activeId = ref(0)
const activeSub = ref(0)
const goods = ref([])

const topCats = computed(() => allCats.value.filter((c) => c.categoryLevel === 1))
const subCats = computed(() => allCats.value.filter((c) => c.parentId === activeId.value))

const selectTop = (id) => {
  activeId.value = id
  const first = subCats.value[0]
  activeSub.value = first ? first.categoryId : 0
  if (first) loadGoods(first.categoryId)
  else goods.value = []
}
const selectSub = (id) => {
  activeSub.value = id
  loadGoods(id)
}
const loadGoods = async (categoryId) => {
  try {
    const { data } = await getGoodsList(categoryId, 1, 20)
    goods.value = data.list || []
  } catch (e) {
    goods.value = []
  }
}

onMounted(async () => {
  try {
    const { data } = await getGoodsCategories()
    allCats.value = data || []
    const initId = Number(route.query.id) || (topCats.value[0] && topCats.value[0].categoryId)
    if (initId) selectTop(initId)
  } catch (e) {
    /* 拦截器提示 */
  }
})

watch(
  () => route.query.id,
  (id) => {
    if (id) selectTop(Number(id))
  }
)
</script>

<style scoped>
.body {
  display: flex;
  height: calc(100vh - 46px);
}
.left {
  width: 90px;
  background: var(--bg);
  overflow-y: auto;
}
.left-item {
  padding: 16px 8px;
  text-align: center;
  font-size: 13px;
  border-left: 3px solid transparent;
}
.left-item.active {
  background: #fff;
  color: var(--brand);
  font-weight: 600;
  border-left: 3px solid var(--brand);
}
.right {
  flex: 1;
  margin: 8px;
  padding: 10px;
  overflow-y: auto;
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow-sm);
}
.sub-cats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}
.sub-cat {
  padding: 4px 12px;
  background: #fff;
  border-radius: 999px;
  font-size: 12px;
}
.sub-cat.active {
  background: var(--brand-gradient);
  color: #fff;
}
.goods-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
}
</style>
