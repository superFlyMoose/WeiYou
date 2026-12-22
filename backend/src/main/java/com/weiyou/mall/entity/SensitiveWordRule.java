package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.weiyou.mall.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 敏感词/内容风控规则，后台可配置。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("weiyou_sensitive_word_rule")
public class SensitiveWordRule extends BaseEntity {

    @TableId
    private Long id;

    private String ruleName;

    /** 类型：KEYWORD 关键词 / REGEX 正则 / BLACKLIST 黑名单 / REPEAT 重复内容 */
    private String ruleType;

    /** 规则值：关键词、正则或天数 */
    private String ruleValue;

    /** 匹配范围，默认 CONTENT，暂未使用 */
    private String matchScope;

    /** 处置方式：BLOCK 直接拦截 / REVIEW 转人工审核 */
    private String action;

    /** 命中累计，用于评估规则效果 */
    private Integer hitCount;

    /** 是否启用：0 否，1 是 */
    private Integer enabled;

    /** 排序值，越小越先匹配 */
    private Integer sort;

    private String remark;
}
