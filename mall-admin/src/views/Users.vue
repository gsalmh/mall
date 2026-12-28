<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="用户名 / 昵称" clearable style="width: 200px" @keyup.enter="search" />
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <el-table :data="list" border>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" />
      <el-table-column prop="nickname" label="昵称" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column prop="role" label="角色" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">{{ row.status === 1 ? '正常' : '已封禁' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="注册时间" width="170" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <template v-if="row.role !== 'ADMIN'">
            <el-button
              v-if="row.status === 1"
              link
              type="danger"
              @click="changeStatus(row, 0, '封禁')"
            >封禁</el-button>
            <el-button
              v-else
              link
              type="success"
              @click="changeStatus(row, 1, '启用')"
            >启用</el-button>
          </template>
          <span v-else class="muted">-</span>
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '../api'

const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', page: 1, size: 10 })

async function load() {
  const data: any = await userApi.page({
    keyword: query.keyword || undefined,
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
  query.keyword = ''
  query.page = 1
  load()
}

function onPageChange(p: number) {
  query.page = p
  load()
}

async function changeStatus(row: any, status: number, action: string) {
  await ElMessageBox.confirm(`确定${action}用户「${row.username}」吗？`, '提示', { type: 'warning' })
  await userApi.updateStatus(row.id, status)
  ElMessage.success(`${action}成功`)
  load()
}

onMounted(load)
</script>

<style scoped>
.muted {
  color: #999;
}
</style>
