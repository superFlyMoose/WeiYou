package com.weiyou.mall.common.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 订单消息，下单服务生产，关单和后续处理消费，需要 JSON 序列化。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderMessage implements Serializable {
    private String orderNo;
    private Long userId;
}
