<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button type="primary" @click="openDialog()">新增一级分类</el-button>
    </div>
    <el-table :data="tree" row-key="id" default-expand-all border>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="分类名称" />
      <el-table-column prop="icon" label="图标" width="120" />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button v-if="row.parentId === 0" link type="primary" @click="openDialog(row)">新增子分类</el-button>
          <el-button link type="primary" @click="openDialog(row, true)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="460px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="上级分类">
          <el-select v-model="form.parentId" style="width: 100%">
            <el-option :value="0" label="无（一级分类）" />
            <el-option v-for="c in flatParents" :key="c.id" :value="c.id" :label="c.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="图标"><el-input v-model="form.icon" placeholder="选填" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { categoryApi } from '../api'

const tree = ref<any[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const dialogTitle = ref('')
const form = reactive<any>({ parentId: 0, name: '', icon: '', sort: 0, status: 1 })

const flatParents = computed(() => tree.value)

async function load() {
  tree.value = (await categoryApi.tree()) as any
}

function openDialog(row?: any, edit = false) {
  if (edit) {
    editingId.value = row.id
    dialogTitle.value = '编辑分类'
    Object.assign(form, { parentId: row.parentId, name: row.name, icon: row.icon || '', sort: row.sort, status: row.status })
  } else if (row) {
    editingId.value = null
    dialogTitle.value = '新增子分类'
    Object.assign(form, { parentId: row.id, name: '', icon: '', sort: 0, status: 1 })
  } else {
    editingId.value = null
    dialogTitle.value = '新增一级分类'
    Object.assign(form, { parentId: 0, name: '', icon: '', sort: 0, status: 1 })
  }
  dialogVisible.value = true
}

async function save() {
  if (!form.name) {
    ElMessage.warning('请输入分类名称')
    return
  }
  const payload = { ...form, icon: form.icon || undefined }
  if (editingId.value) {
    await categoryApi.update(editingId.value, payload)
  } else {
    await categoryApi.create(payload)
  }
  dialogVisible.value = false
  ElMessage.success('已保存')
  load()
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确定删除分类「${row.name}」吗？`, '提示', { type: 'warning' })
  await categoryApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
