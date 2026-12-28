<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="商品名称" clearable style="width: 180px" @keyup.enter="search" />
      <el-select v-model="query.categoryId" placeholder="分类" clearable style="width: 160px">
        <el-option v-for="c in flatCategories" :key="c.id" :value="c.id" :label="c.label" />
      </el-select>
      <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
        <el-option :value="1" label="上架" />
        <el-option :value="0" label="下架" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
      <el-button type="success" @click="openDialog()">新增商品</el-button>
    </div>

    <el-table :data="list" border>
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column label="图片" width="80">
        <template #default="{ row }">
          <img :src="row.mainImage" class="thumb" />
        </template>
      </el-table-column>
      <el-table-column prop="name" label="名称" min-width="180" />
      <el-table-column label="价格" width="110">
        <template #default="{ row }">¥{{ Number(row.price).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="stock" label="库存" width="80" />
      <el-table-column prop="sales" label="销量" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status === 1"
            @change="(v: any) => toggleStatus(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑商品' : '新增商品'" width="640px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="副标题"><el-input v-model="form.subtitle" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.categoryId" style="width: 100%">
            <el-option v-for="c in leafCategories" :key="c.id" :value="c.id" :label="c.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="主图">
          <div class="upload-row">
            <img v-if="form.mainImage" :src="form.mainImage" class="preview" />
            <input type="file" accept="image/*" @change="onUploadMain" />
          </div>
        </el-form-item>
        <el-form-item label="图片列表">
          <el-input v-model="form.imagesText" placeholder="多个图片 URL 用英文逗号分隔" />
        </el-form-item>
        <el-form-item label="价格">
          <el-input-number v-model="form.price" :min="0.01" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="原价">
          <el-input-number v-model="form.originalPrice" :min="0" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="库存">
          <el-input-number v-model="form.stock" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="上架" inactive-text="下架" />
        </el-form-item>
        <el-form-item label="详情">
          <el-input v-model="form.detail" type="textarea" :rows="4" />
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
import { categoryApi, fileApi, productApi } from '../api'

const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ keyword: '', categoryId: undefined, status: undefined, page: 1, size: 10 })
const categories = ref<any[]>([])

const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<any>({
  name: '', subtitle: '', categoryId: undefined, mainImage: '', imagesText: '',
  price: 0, originalPrice: undefined, stock: 0, status: 1, detail: ''
})

const flatCategories = computed(() => {
  const result: any[] = []
  for (const c of categories.value) {
    result.push({ id: c.id, label: c.name })
    for (const ch of c.children || []) {
      result.push({ id: ch.id, label: `${c.name} / ${ch.name}` })
    }
  }
  return result
})

const leafCategories = computed(() => {
  const result: any[] = []
  for (const c of categories.value) {
    for (const ch of c.children || []) {
      result.push({ id: ch.id, label: `${c.name} / ${ch.name}` })
    }
  }
  return result
})

async function loadCategories() {
  categories.value = (await categoryApi.tree()) as any
}

async function load() {
  const data: any = await productApi.page({
    keyword: query.keyword || undefined,
    categoryId: query.categoryId || undefined,
    status: query.status,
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
  query.categoryId = undefined
  query.status = undefined
  query.page = 1
  load()
}

function onPageChange(p: number) {
  query.page = p
  load()
}

function openDialog(row?: any) {
  if (row) {
    editingId.value = row.id
    Object.assign(form, {
      name: row.name,
      subtitle: row.subtitle || '',
      categoryId: row.categoryId,
      mainImage: row.mainImage || '',
      imagesText: (row.images || []).join(','),
      price: Number(row.price),
      originalPrice: row.originalPrice != null ? Number(row.originalPrice) : undefined,
      stock: row.stock,
      status: row.status,
      detail: row.detail || ''
    })
  } else {
    editingId.value = null
    Object.assign(form, {
      name: '', subtitle: '', categoryId: leafCategories.value[0]?.id, mainImage: '', imagesText: '',
      price: 0, originalPrice: undefined, stock: 0, status: 1, detail: ''
    })
  }
  dialogVisible.value = true
}

async function onUploadMain(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const res: any = await fileApi.upload(file)
  form.mainImage = res.url
  ElMessage.success('上传成功')
  input.value = ''
}

async function save() {
  if (!form.name || !form.categoryId) {
    ElMessage.warning('请填写商品名称和分类')
    return
  }
  const images = String(form.imagesText || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
  const payload = {
    name: form.name,
    subtitle: form.subtitle || undefined,
    categoryId: form.categoryId,
    mainImage: form.mainImage || undefined,
    images: images.length ? images : (form.mainImage ? [form.mainImage] : []),
    price: form.price,
    originalPrice: form.originalPrice || undefined,
    stock: form.stock,
    detail: form.detail || undefined,
    status: form.status
  }
  if (editingId.value) {
    await productApi.update(editingId.value, payload)
  } else {
    await productApi.create(payload)
  }
  dialogVisible.value = false
  ElMessage.success('已保存')
  load()
}

async function toggleStatus(row: any, value: any) {
  await productApi.updateStatus(row.id, value ? 1 : 0)
  ElMessage.success(value ? '已上架' : '已下架')
  load()
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确定删除商品「${row.name}」吗？`, '提示', { type: 'warning' })
  await productApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  await loadCategories()
  await load()
})
</script>

<style scoped>
.thumb {
  width: 48px;
  height: 48px;
  object-fit: cover;
  border-radius: 4px;
}
.upload-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.preview {
  width: 64px;
  height: 64px;
  object-fit: cover;
  border-radius: 4px;
  border: 1px solid #eee;
}
</style>
