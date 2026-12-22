-- 秒杀库存原子扣减 + 防重复购买脚本
-- KEYS[1] = 库存 key（值为字符串数字）
-- KEYS[2] = 已参与用户集合 key（Redis Set）
-- ARGV[1] = userId
-- 返回值：
--   1  = 秒杀成功（已原子扣减库存并标记用户）
--   0  = 已售罄
--  -1  = 同一用户已参与过（防重复购买）
--  -2  = 活动未预热（库存 key 不存在）
--
-- 设计要点：整个「判断库存 > 0 → 扣减 → 标记用户」在单线程 Lua 中原子执行，
-- 避免「多请求同时通过库存校验、再各自扣减」造成超卖。这是 Redis 防超卖的黄金方案。
local stock = tonumber(redis.call('get', KEYS[1]))
if stock == nil then
  return -2
end
if redis.call('sismember', KEYS[2], ARGV[1]) == 1 then
  return -1
end
if stock <= 0 then
  return 0
end
redis.call('decr', KEYS[1])
redis.call('sadd', KEYS[2], ARGV[1])
return 1
