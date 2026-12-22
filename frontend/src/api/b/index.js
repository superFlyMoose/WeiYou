import request from '@/utils/request'

// 管理员
export function adminLogin(loginUserName, loginPassword) {
  return request.post('/b/admin/login', null, { params: { loginUserName, loginPassword } })
}
export function getDashboard() {
  return request.get('/b/admin/dashboard')
}

// 商品管理
export function getAdminGoodsList() {
  return request.get('/b/goods/list')
}
export function getAdminGoodsPage(pageNum = 1, pageSize = 10) {
  return request.get('/b/goods/page', { params: { pageNum, pageSize } })
}
export function getAdminGoodsDetail(goodsId) {
  return request.get(`/b/goods/detail/${goodsId}`)
}
export function addGoods(goods) {
  return request.post('/b/goods/add', goods)
}
export function updateGoods(goods) {
  return request.post('/b/goods/update', goods)
}
export function updateGoodsStatus(goodsId, status) {
  return request.post('/b/goods/status', null, { params: { goodsId, status } })
}
export function deleteGoods(goodsId) {
  return request.post('/b/goods/delete', null, { params: { goodsId } })
}

// 分类管理
export function getAdminCategoryList() {
  return request.get('/b/categories/list')
}
export function getAdminCategoryPage(pageNum = 1, pageSize = 10) {
  return request.get('/b/categories/page', { params: { pageNum, pageSize } })
}
export function addCategory(category) {
  return request.post('/b/categories/add', category)
}
export function updateCategory(category) {
  return request.post('/b/categories/update', category)
}
export function deleteCategory(categoryId) {
  return request.post('/b/categories/delete', null, { params: { categoryId } })
}

// 订单管理
export function getAdminOrderList(orderStatus) {
  return request.get('/b/orders/list', { params: { orderStatus } })
}
export function getAdminOrderPage(orderStatus, pageNum = 1, pageSize = 10) {
  const params = { pageNum, pageSize }
  if (orderStatus !== null && orderStatus !== undefined) params.orderStatus = orderStatus
  return request.get('/b/orders/page', { params })
}
export function getAdminOrderDetail(orderNo) {
  return request.get(`/b/orders/detail/${orderNo}`)
}
export function shipOrder(orderNo) {
  return request.post('/b/orders/ship', null, { params: { orderNo } })
}

// 用户管理
export function getAdminUserList() {
  return request.get('/b/users/list')
}
export function getAdminUserPage(pageNum = 1, pageSize = 10) {
  return request.get('/b/users/page', { params: { pageNum, pageSize } })
}

// 运营看板
export function getDashboardOverview() {
  return request.get('/b/dashboard/overview')
}
export function getSalesTrend(days = 7) {
  return request.get('/b/dashboard/sales-trend', { params: { days } })
}
export function getCategoryShare() {
  return request.get('/b/dashboard/category-share')
}
export function getOrderStatusStat() {
  return request.get('/b/dashboard/order-status')
}
export function getSeckillStat() {
  return request.get('/b/dashboard/seckill')
}
export function getLowStock(topN = 10) {
  return request.get('/b/dashboard/low-stock', { params: { topN } })
}

// 商品评价管理
export function getCommentList(params) {
  // params: { status?, pageNum?, pageSize? }
  return request.get('/b/comment/list', { params })
}
export function auditComment(commentId, status) {
  return request.post('/b/comment/audit', null, { params: { commentId, status } })
}
export function deleteComment(commentId) {
  return request.post('/b/comment/delete', null, { params: { commentId } })
}

// 内容风控：敏感词规则
export function getSensitiveWordList() {
  return request.get('/b/sensitive-word/list')
}
export function saveSensitiveWord(rule) {
  return request.post('/b/sensitive-word/save', rule)
}
export function deleteSensitiveWord(id) {
  return request.delete(`/b/sensitive-word/${id}`)
}

// 图片上传：本地磁盘存储，返回 /files/** 可访问 URL
export function uploadImage(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/b/upload/image', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

