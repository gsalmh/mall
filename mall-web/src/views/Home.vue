<template>
  <div class="page">
    <div class="banner">
      <div>
        <h1>MALL 自营商城</h1>
        <p>好物精选 · 极速下单 · 本地演示</p>
      </div>
    </div>

    <div class="section">
      <h3>分类入口</h3>
      <div class="category-grid">
        <div v-for="c in categories" :key="c.id" class="category-item" @click="goCategory(c.id)">
          <div class="category-name">{{ c.name }}</div>
          <div class="muted">{{ c.children?.map((x: any) => x.name).join(' / ') }}</div>
        </div>
      </div>
    </div>

    <div class="section">
      <h3>热销商品</h3>
      <div class="grid">
        <ProductCard v-for="p in hot" :key="p.id" :product="p" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { categoryApi, productApi } from '../api'
import ProductCard from '../components/ProductCard.vue'

const router = useRouter()
const categories = ref<any[]>([])
const hot = ref<any[]>([])

function goCategory(id: number) {
  router.push({ path: '/products', query: { categoryId: id } })
}

onMounted(async () => {
  try {
    const [cats, hotList]: any = await Promise.all([categoryApi.list(), productApi.hot()])
    categories.value = cats
    hot.value = hotList
  } catch {
    // 错误已由拦截器提示
  }
})
</script>

<style scoped>
.banner {
  height: 220px;
  border-radius: 12px;
  background: linear-gradient(120deg, #e4393c, #ff8a65);
  color: #fff;
  display: flex;
  align-items: center;
  padding: 0 48px;
}
.banner h1 {
  margin: 0 0 8px;
  font-size: 32px;
}
.banner p {
  margin: 0;
  opacity: 0.9;
}
.section {
  margin-top: 28px;
}
.section h3 {
  margin: 0 0 14px;
}
.category-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}
.category-item {
  background: #fff;
  border-radius: 10px;
  padding: 18px;
  cursor: pointer;
  transition: box-shadow 0.15s;
}
.category-item:hover {
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.08);
}
.category-name {
  font-weight: 600;
  margin-bottom: 6px;
}
.grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}
@media (max-width: 900px) {
  .grid,
  .category-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
