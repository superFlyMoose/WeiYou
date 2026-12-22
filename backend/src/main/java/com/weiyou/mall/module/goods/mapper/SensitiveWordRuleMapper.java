package com.weiyou.mall.module.goods.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.SensitiveWordRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 敏感词规则 Mapper，对应 weiyou_sensitive_word_rule 表。
 */
@Mapper
public interface SensitiveWordRuleMapper extends BaseMapper<SensitiveWordRule> {
}
