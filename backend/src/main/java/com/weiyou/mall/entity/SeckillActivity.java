package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 秒杀活动，库存和时间窗口在这里配置。
 */
@Data
@TableName("weiyou_seckill_activity")
public class SeckillActivity {
    @TableId
    private Long id;
    private Long goodsId;
    /** 秒杀价 */
    private BigDecimal seckillPrice;
    /** 秒杀库存，和商品库存分开扣 */
    private Integer stockCount;
    private Date startTime;
    private Date endTime;
    /** 状态：0 未开始，1 进行中，2 已结束；下单只认 1 */
    private Integer status;
    private Date createTime;
}
