<template>
  <div class="stats" v-if="data">
    <div class="stat-card">
      <div class="label">商品总数</div>
      <div class="value">{{ data.productCount }}</div>
    </div>
    <div class="stat-card">
      <div class="label">订单总数</div>
      <div class="value">{{ data.orderCount }}</div>
    </div>
    <div class="stat-card">
      <div class="label">销售额</div>
      <div class="value">¥{{ Number(data.salesAmount).toFixed(2) }}</div>
    </div>
    <div class="stat-card">
      <div class="label">待发货订单</div>
      <div class="value">{{ data.pendingShipCount }}</div>
    </div>
    <div class="stat-card">
      <div class="label">用户总数</div>
      <div class="value">{{ data.userCount }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { dashboardApi } from '../api'

const data = ref<any>(null)

onMounted(async () => {
  data.value = await dashboardApi.get()
})
</script>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 16px;
}
.stat-card {
  background: #fff;
  border-radius: 8px;
  padding: 22px;
}
.label {
  color: #888;
  font-size: 13px;
  margin-bottom: 10px;
}
.value {
  font-size: 26px;
  font-weight: 700;
}
</style>
