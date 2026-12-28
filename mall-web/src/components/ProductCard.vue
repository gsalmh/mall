<template>
  <div class="product-card" @click="go">
    <img :src="product.mainImage || ''" :alt="product.name" class="cover" />
    <div class="info">
      <div class="name">{{ product.name }}</div>
      <div class="muted subtitle">{{ product.subtitle }}</div>
      <div class="bottom">
        <span class="price">¥{{ Number(product.price).toFixed(2) }}</span>
        <span class="muted">已售 {{ product.sales }}</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'

const props = defineProps<{ product: any }>()
const router = useRouter()

function go() {
  router.push(`/product/${props.product.id}`)
}
</script>

<style scoped>
.product-card {
  background: #fff;
  border-radius: 10px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.15s;
}
.product-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 18px rgba(0, 0, 0, 0.08);
}
.cover {
  width: 100%;
  aspect-ratio: 1 / 1;
  object-fit: cover;
  display: block;
  background: #f2f3f5;
}
.info {
  padding: 10px 12px 14px;
}
.name {
  font-size: 14px;
  line-height: 1.4;
  height: 40px;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.subtitle {
  height: 18px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  margin-top: 4px;
}
.bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}
.price {
  color: #e4393c;
  font-size: 16px;
  font-weight: 700;
}
</style>
