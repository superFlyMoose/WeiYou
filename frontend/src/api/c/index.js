import request from '@/utils/request'

// 首页
export function getCarousels() {
  return request.get('/c/index/carousels')
}
export function getCategories() {
  return request.get('/c/index/categories')
}
export function getRecommend() {
  return request.get('/c/index/recommend')
}

// 商品
export function getGoodsList(categoryId, page = 1, size = 10) {
  return request.get('/c/goods/list', { params: { categoryId, page, size } })
}
export function searchGoods(keyword) {
  return request.get('/c/goods/search', { params: { keyword } })
}
export function getGoodsCategories() {
  return request.get('/c/goods/categories')
}
export function getGoodsDetail(goodsId) {
  return request.get(`/c/goods/detail/${goodsId}`)
}

// 用户
export function register(loginName, password, nickName) {
  return request.post('/c/user/register', null, { params: { loginName, password, nickName } })
}
export function login(loginName, password) {
  return request.post('/c/user/login', null, { params: { loginName, password } })
}
export function logout() {
  return request.post('/c/user/logout')
}
export function getUserInfo() {
  return request.get('/c/user/info')
}
export function updateInfo(nickName, introduceSign) {
  return request.post('/c/user/updateInfo', null, { params: { nickName, introduceSign } })
}
export function updatePassword(oldPassword, newPassword) {
  return request.post('/c/user/updatePassword', null, { params: { oldPassword, newPassword } })
}

// 购物车
export function getCartList() {
  return request.get('/c/cart/list')
}
export function addCart(goodsId, count) {
  return request.post('/c/cart/add', null, { params: { goodsId, count } })
}
export function updateCart(cartItemId, count) {
  return request.post('/c/cart/update', null, { params: { cartItemId, count } })
}
export function deleteCart(cartItemId) {
  return request.post('/c/cart/delete', null, { params: { cartItemId } })
}
export function getCartCount() {
  return request.get('/c/cart/count')
}

// 幂等令牌：进入下单/秒杀页时领取，提交时通过 Idempotent-Token 头回传
export function getIdempotentToken() {
  return request.get('/c/idempotent/token')
}

// 订单
export function createOrder(cartItemIds, addressId, payType, extraInfo, idempotentToken) {
  return request.post('/c/order/create', null, {
    params: { cartItemIds, addressId, payType, extraInfo },
    headers: idempotentToken ? { 'Idempotent-Token': idempotentToken } : {}
  })
}
export function payOrder(orderNo) {
  return request.post('/c/order/pay', null, { params: { orderNo } })
}
export function cancelOrder(orderNo) {
  return request.post('/c/order/cancel', null, { params: { orderNo } })
}
export function confirmOrder(orderNo) {
  return request.post('/c/order/confirm', null, { params: { orderNo } })
}
export function getOrderList(orderStatus) {
  return request.get('/c/order/list', { params: { orderStatus } })
}
export function getOrderStatusCount() {
  return request.get('/c/order/status-count')
}
export function getOrderDetail(orderNo) {
  return request.get(`/c/order/detail/${orderNo}`)
}

// 地址
export function getAddressList() {
  return request.get('/c/address/list')
}
export function getAddressDetail(addressId) {
  return request.get(`/c/address/detail/${addressId}`)
}
export function addAddress(address) {
  return request.post('/c/address/add', address)
}
export function updateAddress(address) {
  return request.post('/c/address/update', address)
}
export function deleteAddress(addressId) {
  return request.post('/c/address/delete', null, { params: { addressId } })
}
export function setDefaultAddress(addressId) {
  return request.post('/c/address/setDefault', null, { params: { addressId } })
}

// AI 导购：语义搜索 + RAG 流式导购（流式走 EventSource，见 views/c/Ai.vue）
export function aiSemanticSearch(q, topK = 5) {
  return request.get('/c/ai/search', { params: { q, topK } })
}

// 商品评价
export function getCommentList(goodsId, pageNum = 1, pageSize = 10) {
  return request.get('/c/comment/list', { params: { goodsId, pageNum, pageSize } })
}
export function addComment(dto) {
  return request.post('/c/comment/add', dto)
}

