<template>
  <div class="page">
    <div class="card filter">
      <div class="row">
        <span class="label">分类：</span>
        <el-radio-group v-model="filters.categoryId" @change="onFilterChange">
          <el-radio-button :value="undefined">全部</el-radio-button>
          <el-radio-button v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</el-radio-button>
        </el-radio-group>
      </div>
      <div class="row">
        <span class="label">排序：</span>
        <el-radio-group v-model="filters.sort" @change="onFilterChange">
          <el-radio-button value="default">默认</el-radio-button>
          <el-radio-button value="sales_desc">销量</el-radio-button>
          <el-radio-button value="price_asc">价格升序</el-radio-button>
          <el-radio-button value="price_desc">价格降序</el-radio-button>
          <el-radio-button value="newest">最新</el-radio-button>
        </el-radio-group>
        <el-input v-model="filters.keyword" placeholder="搜索商品" clearable class="kw" @keyup.enter="onFilterChange" />
        <el-button type="primary" @click="onFilterChange">搜索</el-button>
      </div>
    </div>

    <div v-if="list.length" class="grid">
      <ProductCard v-for="p in list" :key="p.id" :product="p" />
    </div>
    <el-empty v-else description="暂无商品" />

    <div class="pager">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { categoryApi, productApi } from '../api'
import ProductCard from '../components/ProductCard.vue'

const route = useRoute()
const router = useRouter()

const categories = ref<any[]>([])
const list = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = 12
const filters = reactive<any>({ categoryId: undefined, keyword: '', sort: 'default' })

async function load() {
  const data: any = await productApi.page({
    categoryId: filters.categoryId,
    keyword: filters.keyword || undefined,
    sort: filters.sort,
    page: page.value,
    size
  })
  list.value = data.list
  total.value = data.total
}

function syncFromRoute() {
  const q = route.query
  filters.categoryId = q.categoryId ? Number(q.categoryId) : undefined
  filters.keyword = (q.keyword as string) || ''
  filters.sort = (q.sort as string) || 'default'
  page.value = q.page ? Number(q.page) : 1
}

function onFilterChange() {
  router.push({
    path: '/products',
    query: {
      categoryId: filters.categoryId || undefined,
      keyword: filters.keyword || undefined,
      sort: filters.sort !== 'default' ? filters.sort : undefined
    }
  })
}

function onPageChange(p: number) {
  router.push({ path: '/products', query: { ...route.query, page: p } })
}

watch(() => route.query, () => {
  syncFromRoute()
  load()
})

onMounted(async () => {
  try {
    categories.value = (await categoryApi.list()) as any
  } catch {
    categories.value = []
  }
  syncFromRoute()
  load()
})
</script>

<style scoped>
.filter {
  margin-bottom: 18px;
}
.row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.row:last-child {
  margin-bottom: 0;
}
.label {
  color: #666;
  font-size: 14px;
}
.kw {
  width: 200px;
}
.grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}
.pager {
  margin-top: 24px;
  display: flex;
  justify-content: center;
}
@media (max-width: 900px) {
  .grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
