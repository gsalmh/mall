<template>
  <div class="page" v-if="product">
    <div class="card detail">
      <div class="gallery">
        <img :src="currentImage" class="main-image" :alt="product.name" />
        <div class="thumbs" v-if="product.images?.length > 1">
          <img
            v-for="img in product.images"
            :key="img"
            :src="img"
            class="thumb"
            :class="{ active: img === currentImage }"
            @click="currentImage = img"
          />
        </div>
      </div>
      <div class="info">
        <h1>{{ product.name }}</h1>
        <p class="muted">{{ product.subtitle }}</p>
        <div class="price-box">
          <span class="price big">¥{{ Number(product.price).toFixed(2) }}</span>
          <span v-if="product.originalPrice" class="origin">¥{{ Number(product.originalPrice).toFixed(2) }}</span>
        </div>
        <div class="meta">
          <span>库存：{{ product.stock }}</span>
          <span>销量：{{ product.sales }}</span>
        </div>
        <div class="qty">
          <span>数量：</span>
          <el-input-number v-model="quantity" :min="1" :max="Math.max(product.stock, 1)" />
        </div>
        <div class="actions">
          <el-button size="large" type="warning" :disabled="product.stock <= 0" @click="addToCart">
            {{ product.stock <= 0 ? '已售罄' : '加入购物车' }}
          </el-button>
          <el-button size="large" type="danger" :disabled="product.stock <= 0" @click="buyNow">立即购买</el-button>
        </div>
      </div>
    </div>

    <div class="card desc">
      <h3>商品详情</h3>
      <div class="detail-html" v-html="product.detail"></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { cartApi, productApi } from '../api'
import { useUserStore } from '../stores/user'
import { useCartStore } from '../stores/cart'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const product = ref<any>(null)
const quantity = ref(1)
const currentImage = ref('')

function requireLogin() {
  if (!userStore.isLogin) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return false
  }
  return true
}

async function addToCart() {
  if (!requireLogin()) return
  await cartApi.add({ productId: product.value.id, quantity: quantity.value })
  ElMessage.success('已加入购物车')
  cartStore.refresh()
}

function buyNow() {
  if (!requireLogin()) return
  router.push({ path: '/checkout', query: { productId: product.value.id, quantity: quantity.value } })
}

onMounted(async () => {
  try {
    const data: any = await productApi.detail(route.params.id as string)
    product.value = data
    currentImage.value = data.mainImage || data.images?.[0] || ''
  } catch {
    product.value = null
  }
})
</script>

<style scoped>
.detail {
  display: flex;
  gap: 32px;
}
.gallery {
  width: 420px;
  flex-shrink: 0;
}
.main-image {
  width: 100%;
  aspect-ratio: 1 / 1;
  object-fit: cover;
  border-radius: 8px;
  background: #f2f3f5;
}
.thumbs {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}
.thumb {
  width: 64px;
  height: 64px;
  object-fit: cover;
  border-radius: 6px;
  cursor: pointer;
  border: 2px solid transparent;
}
.thumb.active {
  border-color: #e4393c;
}
.info {
  flex: 1;
}
.info h1 {
  margin: 0 0 8px;
  font-size: 24px;
}
.price-box {
  background: #fff5f5;
  border-radius: 8px;
  padding: 14px 16px;
  margin: 16px 0;
}
.price.big {
  font-size: 28px;
}
.origin {
  margin-left: 12px;
  color: #999;
  text-decoration: line-through;
}
.meta {
  display: flex;
  gap: 24px;
  color: #666;
  font-size: 14px;
  margin-bottom: 16px;
}
.qty {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 20px;
}
.actions {
  display: flex;
  gap: 12px;
}
.desc {
  margin-top: 20px;
}
.detail-html :deep(img) {
  max-width: 100%;
}
</style>
