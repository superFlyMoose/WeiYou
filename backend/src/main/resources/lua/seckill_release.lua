-- 回补一次用户占用，并以 DB 当前剩余库存作为 Redis 上限，防止 key 丢失后库存虚增。
local removed = redis.call('srem', KEYS[2], ARGV[2])
local maxStock = tonumber(ARGV[1])
if removed == 0 then
  return tonumber(redis.call('get', KEYS[1]) or maxStock)
end

local current = redis.call('get', KEYS[1])
if not current then
  redis.call('set', KEYS[1], maxStock)
  return maxStock
end

local nextValue = tonumber(current) + 1
if nextValue > maxStock then
  nextValue = maxStock
  redis.call('set', KEYS[1], nextValue)
else
  redis.call('incr', KEYS[1])
end
return nextValue
