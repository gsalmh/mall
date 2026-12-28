import { defineStore } from 'pinia'
import { cartApi } from '../api'
import { useUserStore } from './user'

export const useCartStore = defineStore('cart', {
  state: () => ({
    totalQuantity: 0
  }),
  actions: {
    async refresh() {
      const userStore = useUserStore()
      if (!userStore.token) {
        this.totalQuantity = 0
        return
      }
      try {
        const data: any = await cartApi.list()
        this.totalQuantity = data.totalQuantity || 0
      } catch {
        this.totalQuantity = 0
      }
    },
    clear() {
      this.totalQuantity = 0
    }
  }
})
