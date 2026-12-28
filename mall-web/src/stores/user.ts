import { defineStore } from 'pinia'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem('mall_user') || 'null')
  } catch {
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('mall_token') || '',
    user: readUser()
  }),
  getters: {
    isLogin: (state) => !!state.token
  },
  actions: {
    setLogin(token: string, user: any) {
      this.token = token
      this.user = user
      localStorage.setItem('mall_token', token)
      localStorage.setItem('mall_user', JSON.stringify(user))
    },
    setUser(user: any) {
      this.user = user
      localStorage.setItem('mall_user', JSON.stringify(user))
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('mall_token')
      localStorage.removeItem('mall_user')
    }
  }
})
