<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.orderNo" placeholder="订单号" clearable style="width: 220px" @keyup.enter="search" />
      <el-select v-model="query.status" placeholder="订单状态" clearable style="width: 150px">
        <el-option v-for="(label, key) in STATUS_TEXT" :key="key" :value="key" :label="label" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <el-table :data="list" border>
      <el-table-column prop="orderNo" label="订单号" min-width="190" />
      <el-table-column prop="userId" label="用户ID" width="80" />
      <el-table-column label="金额" width="110">
        <template #default="{ row }">¥{{ Number(row.payAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small">{{ STATUS_TEXT[row.status] || row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="下单时间" width="170" />
      <el-table-column label="操作" width="170">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row.orderNo)">详情</el-button>
          <el-button v-if="row.status === 'PAID'" link type="success" @click="ship(row)">发货</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="query.size"
        :current-page="query.page"
        @current-change="onPageChange"
      />
    </div>

    <el-drawer v-model="drawerVisible" title="订单详情" size="520px">
      <div v-if="detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ STATUS_TEXT[detail.status] || detail.status }}</el-descriptions-item>
          <el-descriptions-item label="实付金额">¥{{ Number(detail.payAmount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="收货人">{{ detail.receiverName }} {{ detail.receiverPhone }}</el-descriptions-item>
          <el-descriptions-item label="收货地址">{{ detail.receiverAddress }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ detail.createTime }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.payTime" label="支付时间">{{ detail.payTime }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.shipTime" label="发货时间">{{ detail.shipTime }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.completeTime" label="完成时间">{{ detail.completeTime }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.cancelTime" label="取消时间">{{ detail.cancelTime }}</el-descriptions-item>
        </el-descriptions>

        <h4>商品清单</h4>
        <el-table :data="detail.items" border size="small">
          <el-table-column prop="productName" label="商品" />
          <el-table-column prop="price" label="单价" width="90" />
          <el-table-column prop="quantity" label="数量" width="70" />
          <el-table-column prop="subtotal" label="小计" width="90" />
        </el-table>

        <div v-if="detail.status === 'PAID'" style="margin-top: 16px">
          <el-button type="success" @click="ship(detail)">确认发货</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '../api'

const STATUS_TEXT: Record<string, string> = {
  PENDING_PAY: '待支付',
  PAID: '待发货',
  SHIPPED: '待收货',
  COMPLETED: '已完成',
  CANCELLED: '已取消'
}

const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ orderNo: '', status: undefined, page: 1, size: 10 })
const drawerVisible = ref(false)
const detail = ref<any>(null)

async function load() {
  const data: any = await orderApi.page({
    orderNo: query.orderNo || undefined,
    status: query.status || undefined,
    page: query.page,
    size: query.size
  })
  list.value = data.list
  total.value = data.total
}

function search() {
  query.page = 1
  load()
}

function reset() {
  query.orderNo = ''
  query.status = undefined
  query.page = 1
  load()
}

function onPageChange(p: number) {
  query.page = p
  load()
}

async function openDetail(orderNo: string) {
  detail.value = await orderApi.detail(orderNo)
  drawerVisible.value = true
}

async function ship(order: any) {
  await ElMessageBox.confirm(`确定为订单 ${order.orderNo} 发货吗？`, '提示', { type: 'warning' })
  await orderApi.ship(order.orderNo)
  ElMessage.success('发货成功')
  drawerVisible.value = false
  load()
}

onMounted(load)
</script>
