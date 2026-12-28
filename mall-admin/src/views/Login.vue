<template>
  <div class="login-wrap">
    <div class="login-card">
      <h2>MALL 管理后台</h2>
      <el-form :model="form" label-position="top">
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="admin" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="submit">登录</el-button>
      </el-form>
      <p class="tip">默认管理员账号：admin / 123456</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '../api'

const router = useRouter()
const form = reactive({ username: '', password: '' })
const loading = ref(false)

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const data: any = await authApi.login({ ...form })
    if (data.user?.role !== 'ADMIN') {
      ElMessage.error('该账号不是管理员，无权登录后台')
      return
    }
    localStorage.setItem('admin_token', data.token)
    localStorage.setItem('admin_user', JSON.stringify(data.user))
    ElMessage.success('登录成功')
    router.replace('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1f2937, #3b4a5e);
}
.login-card {
  width: 380px;
  background: #fff;
  border-radius: 10px;
  padding: 32px;
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.25);
}
.login-card h2 {
  margin-top: 0;
  text-align: center;
}
.tip {
  text-align: center;
  color: #999;
  font-size: 12px;
  margin-bottom: 0;
}
</style>
