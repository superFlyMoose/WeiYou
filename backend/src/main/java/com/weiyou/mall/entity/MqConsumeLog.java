package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 消费者幂等记录，唯一键为 consumer_name + message_key。
 */
@Data
@TableName("weiyou_mq_consume_log")
public class MqConsumeLog {

    @TableId
    private Long id;
    private String consumerName;
    private String messageKey;
    private Date createTime;
}
