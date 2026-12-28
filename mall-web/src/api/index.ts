import http from './http'

export const authApi = {
  register: (data: any) => http.post('/api/auth/register', data),
  login: (data: any) => http.post('/api/auth/login', data),
  me: () => http.get('/api/auth/me')
}

export const categoryApi = {
  list: () => http.get('/api/categories')
}

export const productApi = {
  page: (params: any) => http.get('/api/products', { params }),
  detail: (id: number | string) => http.get(`/api/products/${id}`),
  hot: () => http.get('/api/products/hot')
}

export const cartApi = {
  list: () => http.get('/api/cart'),
  add: (data: any) => http.post('/api/cart', data),
  update: (id: number, data: any) => http.put(`/api/cart/${id}`, data),
  remove: (id: number) => http.delete(`/api/cart/${id}`),
  checkAll: (checked: number) => http.put('/api/cart/check-all', { checked })
}

export const addressApi = {
  list: () => http.get('/api/addresses'),
  create: (data: any) => http.post('/api/addresses', data),
  update: (id: number, data: any) => http.put(`/api/addresses/${id}`, data),
  remove: (id: number) => http.delete(`/api/addresses/${id}`)
}

export const orderApi = {
  create: (data: any) => http.post('/api/orders', data),
  list: (params: any) => http.get('/api/orders', { params }),
  detail: (orderNo: string) => http.get(`/api/orders/${orderNo}`),
  pay: (orderNo: string) => http.post(`/api/orders/${orderNo}/pay`),
  cancel: (orderNo: string) => http.post(`/api/orders/${orderNo}/cancel`),
  confirm: (orderNo: string) => http.post(`/api/orders/${orderNo}/confirm`)
}
