<template>
  <div class="page">
    <div class="card pay-card" v-if="order">
      <h2>订单支付</h2>
      <div class="row"><span class="muted">订单号：</span>{{ order.orderNo }}</div>
      <div class="row"><span class="muted">收货人：</span>{{ order.receiverName }} {{ order.receiverPhone }}</div>
      <div class="row"><span class="muted">地址：</span>{{ order.receiverAddress }}</div>
      <div class="row"><span class="muted">商品：</span>{{ order.items?.map((i: any) => `${i.productName} ×${i.quantity}`).join('、') }}</div>
      <div class="amount">应付金额：<b class="price">¥{{ Number(order.payAmount).toFixed(2) }}</b></div>

      <div v-if="order.status === 'PENDING_PAY'" class="actions">
        <el-button type="danger" size="large" :loading="paying" @click="pay">模拟支付成功</el-button>
        <el-button size="large" @click="cancelPay">取消支付</el-button>
      </div>
      <div v-else class="paid-tip">
        <el-tag type="success">订单状态：{{ statusText(order.status) }}</el-tag>
        <el-button type="primary" @click="$router.push('/orders')">查看我的订单</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { orderApi } from '../api'

const route = useRoute()
const router = useRouter()
const order = ref<any>(null)
const paying = ref(false)

const STATUS_TEXT: Record<string, string> = {
  PENDING_PAY: '待支付',
  PAID: '待发货',
  SHIPPED: '待收货',
  COMPLETED: '已完成',
  CANCELLED: '已取消'
}
function statusText(s: string) {
  return STATUS_TEXT[s] || s
}

async function load() {
  order.value = (await orderApi.detail(route.params.orderNo as string)) as any
}

async function pay() {
  paying.value = true
  try {
    await orderApi.pay(order.value.orderNo)
    ElMessage.success('支付成功')
    router.push('/orders')
  } finally {
    paying.value = false
  }
}

function cancelPay() {
  router.push('/orders')
}

onMounted(load)
</script>

<style scoped>
.pay-card {
  max-width: 640px;
  margin: 30px auto;
}
.pay-card h2 {
  margin-top: 0;
}
.row {
  margin-bottom: 10px;
  font-size: 14px;
}
.amount {
  margin: 20px 0;
  font-size: 16px;
}
.amount b {
  font-size: 26px;
}
.actions {
  display: flex;
  gap: 12px;
}
.paid-tip {
  display: flex;
  gap: 12px;
  align-items: center;
}
</style>
