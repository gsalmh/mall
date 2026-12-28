<template>
  <div class="page" v-if="order">
    <div class="card section">
      <h3>订单信息</h3>
      <div class="row"><span class="muted">订单号：</span>{{ order.orderNo }}</div>
      <div class="row"><span class="muted">状态：</span><el-tag size="small">{{ statusText(order.status) }}</el-tag></div>
      <div class="row"><span class="muted">下单时间：</span>{{ order.createTime }}</div>
      <div class="row" v-if="order.payTime"><span class="muted">支付时间：</span>{{ order.payTime }}</div>
      <div class="row" v-if="order.shipTime"><span class="muted">发货时间：</span>{{ order.shipTime }}</div>
      <div class="row" v-if="order.completeTime"><span class="muted">完成时间：</span>{{ order.completeTime }}</div>
      <div class="row" v-if="order.cancelTime"><span class="muted">取消时间：</span>{{ order.cancelTime }}</div>
    </div>

    <div class="card section">
      <h3>收货信息</h3>
      <div class="row">{{ order.receiverName }} {{ order.receiverPhone }}</div>
      <div class="row">{{ order.receiverAddress }}</div>
    </div>

    <div class="card section">
      <h3>商品清单</h3>
      <div v-for="item in order.items" :key="item.id" class="item">
        <img :src="item.productImage || ''" class="thumb" />
        <div class="name">{{ item.productName }}</div>
        <div class="muted">¥{{ Number(item.price).toFixed(2) }} × {{ item.quantity }}</div>
        <div class="price">¥{{ Number(item.subtotal).toFixed(2) }}</div>
      </div>
      <div class="total">实付金额：<b class="price">¥{{ Number(order.payAmount).toFixed(2) }}</b></div>
      <div class="actions">
        <template v-if="order.status === 'PENDING_PAY'">
          <el-button @click="cancel">取消订单</el-button>
          <el-button type="danger" @click="$router.push(`/pay/${order.orderNo}`)">去支付</el-button>
        </template>
        <el-button v-if="order.status === 'SHIPPED'" type="primary" @click="confirm">确认收货</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '../api'

const route = useRoute()
const order = ref<any>(null)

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

async function cancel() {
  await ElMessageBox.confirm('确定取消该订单吗？', '提示', { type: 'warning' })
  await orderApi.cancel(order.value.orderNo)
  ElMessage.success('订单已取消')
  load()
}

async function confirm() {
  await ElMessageBox.confirm('确认已收到商品吗？', '提示', { type: 'warning' })
  await orderApi.confirm(order.value.orderNo)
  ElMessage.success('已确认收货')
  load()
}

onMounted(load)
</script>

<style scoped>
.section {
  margin-bottom: 16px;
}
.section h3 {
  margin: 0 0 12px;
}
.row {
  margin-bottom: 8px;
  font-size: 14px;
}
.item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 0;
  border-top: 1px solid #f0f0f0;
}
.thumb {
  width: 56px;
  height: 56px;
  object-fit: cover;
  border-radius: 6px;
}
.name {
  flex: 1;
}
.total {
  text-align: right;
  margin-top: 12px;
}
.total b {
  font-size: 22px;
}
.actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 16px;
}
</style>
