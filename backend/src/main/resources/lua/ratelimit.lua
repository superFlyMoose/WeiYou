-- 固定窗口限流：INCR 自增，首次访问设置窗口过期时间，返回当前窗口内计数
local cnt = redis.call('incr', KEYS[1])
if tonumber(cnt) == 1 then
  redis.call('expire', KEYS[1], ARGV[1])
end
return cnt
