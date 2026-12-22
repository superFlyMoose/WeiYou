-- 幂等令牌消费：若存在则删除并返回 1（表示首次提交，放行），否则返回 0（已消费/未签发，拒绝）
if redis.call('get', KEYS[1]) then
  redis.call('del', KEYS[1])
  return 1
end
return 0
