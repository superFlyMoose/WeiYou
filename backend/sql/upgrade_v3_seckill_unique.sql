-- 秒杀订单 (user_id, activity_id) 唯一约束
--
-- 背景：Redis 宕机时降级走 DB 预扣，去重只剩「先查再插」，并发下同一个用户可能落两单。
-- 唯一索引是这条降级路径的最后一道闸。
--
-- 存量库执行前会先删掉同一用户同一活动的重复订单，只保留最早一单（id 最小），
-- 如需人工核对请先备份表再执行。

DELETE o1 FROM weiyou_seckill_order o1
JOIN weiyou_seckill_order o2
  ON o1.user_id = o2.user_id
 AND o1.activity_id = o2.activity_id
 AND o1.id > o2.id;

ALTER TABLE weiyou_seckill_order
  DROP INDEX idx_user_activity,
  ADD UNIQUE KEY uk_user_activity (user_id, activity_id);
