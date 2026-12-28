<template>
  <div class="layout">
    <header class="header">
      <div class="header-inner">
        <router-link to="/" class="logo">MALL</router-link>

        <el-dropdown @command="goCategory" trigger="click">
          <span class="nav-item">全部分类</span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-for="c in categories" :key="c.id" :command="c.id">{{ c.name }}</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <div class="search">
          <el-input v-model="keyword" placeholder="搜索商品" clearable @keyup.enter="doSearch">
            <template #append>
              <el-button @click="doSearch">搜索</el-button>
            </template>
          </el-input>
        </div>

        <router-link to="/cart" class="nav-item cart-link">
          购物车
          <el-badge :value="cartStore.totalQuantity" :hidden="cartStore.totalQuantity === 0" class="badge" />
        </router-link>

        <el-dropdown v-if="userStore.isLogin" @command="onUserCommand" trigger="click">
          <span class="nav-item">{{ userStore.user?.nickname || userStore.user?.username || '我的' }}</span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="orders">我的订单</el-dropdown-item>
              <el-dropdown-item command="profile">个人中心</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <router-link v-else to="/login" class="nav-item">登录 / 注册</router-link>
      </div>
    </header>

    <main class="main">
      <router-view />
    </main>

    <footer class="footer">MALL 自营商城 · 本地演示项目</footer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { categoryApi } from '../api'
import { useUserStore } from '../stores/user'
import { useCartStore } from '../stores/cart'

const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const categories = ref<any[]>([])
const keyword = ref('')

function doSearch() {
  router.push({ path: '/products', query: { keyword: keyword.value || undefined } })
}

function goCategory(id: number) {
  router.push({ path: '/products', query: { categoryId: id } })
}

function onUserCommand(cmd: string) {
  if (cmd === 'orders') router.push('/orders')
  else if (cmd === 'profile') router.push('/profile')
  else if (cmd === 'logout') {
    userStore.logout()
    cartStore.clear()
    router.push('/')
  }
}

onMounted(async () => {
  try {
    categories.value = (await categoryApi.list()) as any
  } catch {
    categories.value = []
  }
  cartStore.refresh()
})
</script>

<style scoped>
.header {
  background: #fff;
  border-bottom: 1px solid #eee;
  position: sticky;
  top: 0;
  z-index: 100;
}
.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 64px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  gap: 24px;
}
.logo {
  font-size: 24px;
  font-weight: 800;
  letter-spacing: 2px;
  color: #e4393c;
}
.nav-item {
  cursor: pointer;
  color: #333;
  font-size: 14px;
  white-space: nowrap;
}
.search {
  flex: 1;
  max-width: 480px;
}
.cart-link {
  position: relative;
}
.badge {
  margin-left: 2px;
}
.main {
  min-height: calc(100vh - 140px);
}
.footer {
  text-align: center;
  color: #aaa;
  font-size: 12px;
  padding: 20px 0;
}
</style>
