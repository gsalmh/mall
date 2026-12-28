import http from './http'

export const authApi = {
  login: (data: any) => http.post('/api/auth/login', data),
  me: () => http.get('/api/auth/me')
}

export const dashboardApi = {
  get: () => http.get('/api/admin/dashboard')
}

export const categoryApi = {
  tree: () => http.get('/api/admin/categories'),
  create: (data: any) => http.post('/api/admin/categories', data),
  update: (id: number, data: any) => http.put(`/api/admin/categories/${id}`, data),
  remove: (id: number) => http.delete(`/api/admin/categories/${id}`)
}

export const productApi = {
  page: (params: any) => http.get('/api/admin/products', { params }),
  create: (data: any) => http.post('/api/admin/products', data),
  update: (id: number, data: any) => http.put(`/api/admin/products/${id}`, data),
  remove: (id: number) => http.delete(`/api/admin/products/${id}`),
  updateStatus: (id: number, status: number) => http.put(`/api/admin/products/${id}/status`, { status })
}

export const orderApi = {
  page: (params: any) => http.get('/api/admin/orders', { params }),
  detail: (orderNo: string) => http.get(`/api/admin/orders/${orderNo}`),
  ship: (orderNo: string) => http.post(`/api/admin/orders/${orderNo}/ship`)
}

export const userApi = {
  page: (params: any) => http.get('/api/admin/users', { params }),
  updateStatus: (id: number, status: number) => http.put(`/api/admin/users/${id}/status`, { status })
}

export const fileApi = {
  upload: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/api/admin/files/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  }
}
