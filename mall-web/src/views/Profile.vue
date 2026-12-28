<template>
  <div class="page">
    <div class="card section">
      <h3>个人信息</h3>
      <div class="row"><span class="muted">用户名：</span>{{ user?.username }}</div>
      <div class="row"><span class="muted">昵称：</span>{{ user?.nickname }}</div>
      <div class="row"><span class="muted">手机号：</span>{{ user?.phone || '-' }}</div>
      <div class="row"><span class="muted">角色：</span>{{ user?.role }}</div>
    </div>

    <div class="card section">
      <div class="addr-head">
        <h3>收货地址管理</h3>
        <el-button type="primary" size="small" @click="openDialog()">新增地址</el-button>
      </div>
      <el-table :data="addresses" style="width: 100%">
        <el-table-column prop="receiverName" label="收货人" width="120" />
        <el-table-column prop="phone" label="手机号" width="140" />
        <el-table-column label="地址">
          <template #default="{ row }">{{ row.province }}{{ row.city }}{{ row.district }}{{ row.detail }}</template>
        </el-table-column>
        <el-table-column label="默认" width="80">
          <template #default="{ row }">
            <el-tag v-if="row.isDefault === 1" type="danger" size="small">默认</el-tag>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑地址' : '新增地址'" width="480px">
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
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { addressApi, authApi } from '../api'
import { useUserStore } from '../stores/user'

const userStore = useUserStore()
const user = ref<any>(userStore.user)
const addresses = ref<any[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<any>({ receiverName: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 0 })

async function load() {
  try {
    user.value = (await authApi.me()) as any
    userStore.setUser(user.value)
  } catch {
    // ignore
  }
  addresses.value = (await addressApi.list()) as any
}

function openDialog(row?: any) {
  if (row) {
    editingId.value = row.id
    Object.assign(form, {
      receiverName: row.receiverName,
      phone: row.phone,
      province: row.province,
      city: row.city,
      district: row.district,
      detail: row.detail,
      isDefault: row.isDefault
    })
  } else {
    editingId.value = null
    Object.assign(form, { receiverName: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 0 })
  }
  dialogVisible.value = true
}

async function save() {
  if (editingId.value) {
    await addressApi.update(editingId.value, { ...form })
  } else {
    await addressApi.create({ ...form })
  }
  dialogVisible.value = false
  ElMessage.success('已保存')
  load()
}

async function remove(row: any) {
  await ElMessageBox.confirm('确定删除该地址吗？', '提示', { type: 'warning' })
  await addressApi.remove(row.id)
  ElMessage.success('已删除')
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
.addr-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}
.addr-head h3 {
  margin: 0;
}
.row {
  margin-bottom: 8px;
  font-size: 14px;
}
</style>
