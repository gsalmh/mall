<template>
  <div class="page">
    <div class="card">
      <div class="tabs">
        <el-radio-group v-model="status" @change="onTabChange">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="PENDING_PAY">待支付</el-radio-button>
          <el-radio-button value="PAID">待发货</el-radio-button>
          <el-radio-button value="SHIPPED">待收货</el-radio-button>
          <el-radio-button value="COMPLETED">已完成</el-radio-button>
          <el-radio-button value="CANCELLED">已取消</el-radio-button>
        </el-radio-group>
      </div>

      <div v-if="orders.length">
        <div v-for="o in orders" :key="o.orderNo" class="order-card">
          <div class="order-head">
            <span>订单号：{{ o.orderNo }}</span>
            <span class="muted">{{ o.createTime }}</span>
            <el-tag :type="tagType(o.status)" size="small">{{ statusText(o.status) }}</el-tag>
          </div>
          <div class="order-body" @click="goDetail(o.orderNo)">
            <div class="items">
              <div v-for="item in o.items" :key="item.id" class="item">
                <img :src="item.productImage || ''" class="thumb" />
                <div class="item-name">{{ item.productName }}</div>
                <div class="muted">¥{{ Number(item.price).toFixed(2) }} × {{ item.quantity }}</div>
              </div>
            </div>
            <div class="amount">
              实付：<b class="price">¥{{ Number(o.payAmount).toFixed(2) }}</b>
            </div>
          </div>
          <div class="order-actions">
            <template v-if="o.status === 'PENDING_PAY'">
              <el-button size="small" @click="cancel(o)">取消订单</el-button>
              <el-button size="small" type="danger" @click="goPay(o.orderNo)">去支付</el-button>
            </template>
            <el-button v-if="o.status === 'SHIPPED'" size="small" type="primary" @click="confirm(o)">确认收货</el-button>
            <el-button size="small" @click="goDetail(o.orderNo)">查看详情</el-button>
          </div>
        </div>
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
      <el-empty v-else description="暂无订单" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '../api'

const router = useRouter()
const orders = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref('')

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
function tagType(s: string) {
  if (s === 'PENDING_PAY') return 'warning'
  if (s === 'PAID') return 'primary'
  if (s === 'SHIPPED') return 'success'
  if (s === 'COMPLETED') return 'info'
  return 'danger'
}

async function load() {
  const data: any = await orderApi.list({ status: status.value || undefined, page: page.value, size })
  orders.value = data.list
  total.value = data.total
}

function onTabChange() {
  page.value = 1
  load()
}

function onPageChange(p: number) {
  page.value = p
  load()
}

function goDetail(orderNo: string) {
  router.push(`/order/${orderNo}`)
}
function goPay(orderNo: string) {
  router.push(`/pay/${orderNo}`)
}

async function cancel(o: any) {
  await ElMessageBox.confirm('确定取消该订单吗？', '提示', { type: 'warning' })
  await orderApi.cancel(o.orderNo)
  ElMessage.success('订单已取消')
  load()
}

async function confirm(o: any) {
  await ElMessageBox.confirm('确认已收到商品吗？', '提示', { type: 'warning' })
  await orderApi.confirm(o.orderNo)
  ElMessage.success('已确认收货')
  load()
}

onMounted(load)
</script>

<style scoped>
.tabs {
  margin-bottom: 16px;
}
.order-card {
  border: 1px solid #eee;
  border-radius: 8px;
  margin-bottom: 14px;
  overflow: hidden;
}
.order-head {
  display: flex;
  gap: 16px;
  align-items: center;
  padding: 10px 14px;
  background: #fafafa;
  font-size: 13px;
}
.order-body {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 14px;
  cursor: pointer;
}
.item {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.item:last-child {
  margin-bottom: 0;
}
.thumb {
  width: 48px;
  height: 48px;
  object-fit: cover;
  border-radius: 4px;
}
.item-name {
  font-size: 14px;
}
.order-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 10px 14px;
  border-top: 1px solid #f5f5f5;
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: 18px;
}
</style>
