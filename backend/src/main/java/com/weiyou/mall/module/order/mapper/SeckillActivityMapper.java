package com.weiyou.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.SeckillActivity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 秒杀活动 Mapper，对应 weiyou_seckill_activity 表。
 */
@Mapper
public interface SeckillActivityMapper extends BaseMapper<SeckillActivity> {

    /**
     * 查询进行中的活动：status=1 且当前时间在 [start_time, end_time] 内。
     *
     * @param now 当前时间
     * @return 活动列表
     */
    List<SeckillActivity> selectActive(@Param("now") Date now);

    /**
     * 原子预扣活动库存，SQL 中带 stock_count >= count 条件。
     *
     * @param id    活动 id
     * @param count 扣减数量
     * @return 影响行数，0 表示库存不足
     */
    int decrementStock(@Param("id") Long id, @Param("count") Integer count);

    /**
     * 回补活动库存，关单或重复下单补偿时调用。
     *
     * @param id    活动 id
     * @param count 回补数量
     * @return 影响行数
     */
    int incrementStock(@Param("id") Long id, @Param("count") Integer count);
}
