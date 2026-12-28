<template>
  <div class="page">
    <div class="card section">
      <h3>收货地址</h3>
      <div class="address-list">
        <div
          v-for="a in addresses"
          :key="a.id"
          class="address-item"
          :class="{ active: selectedId === a.id }"
          @click="selectedId = a.id"
        >
          <div class="addr-head">
            <b>{{ a.receiverName }}</b>
            <span>{{ a.phone }}</span>
            <el-tag v-if="a.isDefault === 1" size="small" type="danger">默认</el-tag>
          </div>
          <div class="muted">{{ a.province }}{{ a.city }}{{ a.district }}{{ a.detail }}</div>
        </div>
        <div class="address-item add" @click="openDialog()">+ 新增地址</div>
      </div>
    </div>

    <div class="card section">
      <h3>商品清单</h3>
      <div v-for="item in items" :key="item.productId" class="item">
        <img :src="item.image" class="thumb" />
        <div class="name">{{ item.name }}</div>
        <div class="muted">¥{{ Number(item.price).toFixed(2) }} × {{ item.quantity }}</div>
        <div class="price">¥{{ (item.price * item.quantity).toFixed(2) }}</div>
      </div>
      <div class="total-row">
        合计：<b class="price">¥{{ totalAmount.toFixed(2) }}</b>
      </div>
      <div class="submit-row">
        <el-button type="danger" size="large" :loading="submitting" @click="submit">提交订单</el-button>
      </div>
    </div>

    <el-dialog v-model="dialogVisible" title="新增地址" width="480px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="收货人"><el-input v-model="form.receiverName" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="省份"><el-input v-model="form.province" /></el-form-item>
        <el-form-item label="城市"><el-input v-model="form.city" /></el-form-item>
        <el-form-item label="区县"><el-input v-model="form.district" /></el-form-item>
        <el-form-item label="详细地址"><el-input v-model="form.detail" /></el-form-item>
        <el-form-item label="默认地址"><el-switch v-model="form.isDefault" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveAddress">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { addressApi, cartApi, orderApi } from '../api'
import { useCartStore } from '../stores/cart'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()

const addresses = ref<any[]>([])
const selectedId = ref<number | null>(null)
const items = ref<any[]>([])
const submitting = ref(false)
const dialogVisible = ref(false)
const form = reactive<any>({ receiverName: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 0 })

const buyNowProductId = computed(() => (route.query.productId ? Number(route.query.productId) : undefined))
const buyNowQuantity = computed(() => (route.query.quantity ? Number(route.query.quantity) : 1))
const cartItemIds = computed(() =>
  route.query.cartItemIds ? String(route.query.cartItemIds).split(',').map((x) => Number(x)) : []
)

const totalAmount = computed(() => items.value.reduce((sum, i) => sum + i.price * i.quantity, 0))

function openDialog() {
  Object.assign(form, { receiverName: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 0 })
  dialogVisible.value = true
}

async function saveAddress() {
  await addressApi.create({ ...form })
  dialogVisible.value = false
  ElMessage.success('地址已保存')
  await loadAddresses()
}

async function loadAddresses() {
  addresses.value = (await addressApi.list()) as any
  if (!selectedId.value && addresses.value.length) {
    const def = addresses.value.find((a: any) => a.isDefault === 1) || addresses.value[0]
    selectedId.value = def.id
  }
}

async function loadItems() {
  if (buyNowProductId.value) {
    const { productApi } = await import('../api')
    const p: any = await productApi.detail(buyNowProductId.value)
    items.value = [{
      productId: p.id,
      name: p.name,
      image: p.mainImage,
      price: Number(p.price),
      quantity: buyNowQuantity.value
    }]
  } else {
    const cart: any = await cartApi.list()
    const ids = cartItemIds.value
    items.value = cart.items
      .filter((i: any) => (ids.length ? ids.includes(i.id) : i.checked === 1))
      .filter((i: any) => i.productStatus === 1)
      .map((i: any) => ({
        cartItemId: i.id,
        productId: i.productId,
        name: i.name,
        image: i.image,
        price: Number(i.price),
        quantity: i.quantity
      }))
  }
}

async function submit() {
  if (!selectedId.value) {
    ElMessage.warning('请选择收货地址')
    return
  }
  if (!items.value.length) {
    ElMessage.warning('没有可结算的商品')
    return
  }
  submitting.value = true
  try {
    const payload: any = { addressId: selectedId.value }
    if (buyNowProductId.value) {
      payload.productId = buyNowProductId.value
      payload.quantity = buyNowQuantity.value
    } else {
      payload.cartItemIds = items.value.map((i: any) => i.cartItemId)
    }
    const order: any = await orderApi.create(payload)
    cartStore.refresh()
    router.replace({ path: `/pay/${order.orderNo}` })
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await loadAddresses()
  await loadItems()
})
</script>

<style scoped>
.section {
  margin-bottom: 18px;
}
.section h3 {
  margin: 0 0 14px;
}
.address-list {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}
.address-item {
  border: 1px solid #e5e6eb;
  border-radius: 8px;
  padding: 12px;
  cursor: pointer;
  transition: border-color 0.15s;
}
.address-item.active {
  border-color: #e4393c;
  background: #fff7f7;
}
.address-item.add {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #e4393c;
  border-style: dashed;
  min-height: 72px;
}
.addr-head {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 6px;
}
.item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
  border-top: 1px solid #f0f0f0;
}
.thumb {
  width: 60px;
  height: 60px;
  object-fit: cover;
  border-radius: 6px;
}
.name {
  flex: 1;
}
.total-row {
  text-align: right;
  padding-top: 14px;
  border-top: 1px solid #f0f0f0;
}
.total-row b {
  font-size: 22px;
}
.submit-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
