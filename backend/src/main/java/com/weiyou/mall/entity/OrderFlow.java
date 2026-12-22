package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 订单流转记录，每次状态变更写一条，用于订单轨迹展示和售后追溯。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("weiyou_order_flow")
public class OrderFlow extends BaseEntity {

    @TableId
    private Long flowId;

    /** 订单号 */
    private String orderNo;

    /** 节点：CREATE / PAY / SHIP / CONFIRM / CANCEL / CLOSE */
    private String node;

    /** 动作描述，展示在订单轨迹里 */
    private String action;

    /** 操作人（用户 id / ADMIN / SYSTEM） */
    private String operator;

    /** 操作人类型：USER / ADMIN / SYSTEM */
    private String operatorType;

    private String remark;
}
