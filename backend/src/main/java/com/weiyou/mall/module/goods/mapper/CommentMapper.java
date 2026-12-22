package com.weiyou.mall.module.goods.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.Comment;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品评价 Mapper，对应 weiyou_comment 表。
 */
@Mapper
public interface CommentMapper extends BaseMapper<Comment> {
}
