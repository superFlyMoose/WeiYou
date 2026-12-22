package com.weiyou.mall.mq;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.MqConsumeLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 消息消费幂等记录 Mapper，对应 weiyou_mq_consume_log 表。
 */
@Mapper
public interface MqConsumeLogMapper extends BaseMapper<MqConsumeLog> {
}
