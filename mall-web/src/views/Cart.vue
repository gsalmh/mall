<template>
  <div class="page">
    <div class="card">
      <div class="head">
        <h3>购物车</h3>
        <el-button link type="primary" @click="toggleAll">全选 / 取消全选</el-button>
      </div>

      <div v-if="cart.items?.length">
        <div v-for="item in cart.items" :key="item.id" class="cart-item" :class="{ disabled: item.productStatus !== 1 }">
          <el-checkbox
            :model-value="item.checked === 1"
            :disabled="item.productStatus !== 1"
            @change="(v: any) => toggleItem(item, v)"
          />
          <img :src="item.image || ''" class="thumb" />
          <div class="name" @click="goProduct(item.productId)">
            {{ item.name }}
            <el-tag v-if="item.productStatus !== 1" type="info" size="small">已下架</el-tag>
          </div>
          <div class="price">¥{{ Number(item.price).toFixed(2) }}</div>
          <el-input-number
            :model-value="item.quantity"
            :min="1"
            :max="Math.max(item.stock, 1)"
            :disabled="item.productStatus !== 1"
            @change="(v: any) => changeQty(item, v)"
          />
          <div class="subtotal">¥{{ Number(item.subtotal).toFixed(2) }}</div>
          <el-button link type="danger" @click="removeItem(item)">删除</el-button>
        </div>

        <div class="summary">
          <span>已选 {{ cart.checkedCount }} 件</span>
          <span class="total">合计：<b class="price">¥{{ Number(cart.checkedAmount).toFixed(2) }}</b></span>
          <el-button type="danger" size="large" :disabled="cart.checkedCount === 0" @click="checkout">去结算</el-button>
        </div>
      </div>
      <el-empty v-else description="购物车是空的">
        <el-button type="primary" @click="$router.push('/products')">去逛逛</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { cartApi } from '../api'
import { useCartStore } from '../stores/cart'

const router = useRouter()
const cartStore = useCartStore()
const cart = ref<any>({ items: [], totalQuantity: 0, checkedCount: 0, checkedAmount: 0 })

async function load() {
  cart.value = (await cartApi.list()) as any
  cartStore.totalQuantity = cart.value.totalQuantity || 0
}

async function toggleItem(item: any, checked: any) {
  await cartApi.update(item.id, { checked: checked ? 1 : 0 })
  await load()
}

async function changeQty(item: any, qty: number) {
  if (!qty) return
  await cartApi.update(item.id, { quantity: qty })
  await load()
}

async function removeItem(item: any) {
  await ElMessageBox.confirm(`确定删除「${item.name}」吗？`, '提示', { type: 'warning' })
  await cartApi.remove(item.id)
  ElMessage.success('已删除')
  await load()
}

async function toggleAll() {
  const allChecked = cart.value.items.some((i: any) => i.productStatus === 1 && i.checked === 1)
  await cartApi.checkAll(allChecked ? 0 : 1)
  await load()
}

function checkout() {
  const ids = cart.value.items.filter((i: any) => i.checked === 1 && i.productStatus === 1).map((i: any) => i.id)
  if (!ids.length) {
    ElMessage.warning('请选择要结算的商品')
    return
  }
  router.push({ path: '/checkout', query: { cartItemIds: ids.join(',') } })
}

function goProduct(id: number) {
  router.push(`/product/${id}`)
}

onMounted(load)
</script>

<style scoped>
.head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.head h3 {
  margin: 0;
}
.cart-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 0;
  border-top: 1px solid #f0f0f0;
}
.cart-item.disabled {
  opacity: 0.6;
}
.thumb {
  width: 72px;
  height: 72px;
  object-fit: cover;
  border-radius: 6px;
  background: #f2f3f5;
}
.name {
  flex: 1;
  cursor: pointer;
  font-size: 14px;
}
.price {
  width: 100px;
  color: #333;
}
.subtotal {
  width: 110px;
  color: #e4393c;
  font-weight: 600;
}
.summary {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 24px;
  padding-top: 18px;
  border-top: 1px solid #f0f0f0;
  margin-top: 6px;
}
.total b {
  font-size: 22px;
}
</style>
