package com.weiyou.mall.module.goods.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.weiyou.mall.entity.Comment;
import com.weiyou.mall.entity.SensitiveWordRule;
import com.weiyou.mall.module.goods.mapper.CommentMapper;
import com.weiyou.mall.module.goods.mapper.SensitiveWordRuleMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 敏感词风控服务，按规则表匹配评论内容。
 *
 * 规则类型 KEYWORD / REGEX / BLACKLIST / REPEAT，动作 BLOCK 拦截、REVIEW 转人工审核。
 */
@Slf4j
@Service
public class SensitiveWordService {

    @Autowired
    private SensitiveWordRuleMapper ruleMapper;

    @Autowired
    private CommentMapper commentMapper;

    /** 风控结果 */
    public static class FilterResult {
        /** PASS 通过 / REVIEW 转人工 / BLOCK 拦截 */
        public String status = "PASS";
        /** 命中的规则名 */
        public String matchedRule;

        public boolean isBlocked() {
            return "BLOCK".equals(status);
        }

        public boolean isNeedReview() {
            return "REVIEW".equals(status);
        }
    }

    public List<SensitiveWordRule> listRules() {
        return ruleMapper.selectList(new LambdaQueryWrapper<SensitiveWordRule>()
                .orderByAsc(SensitiveWordRule::getSort)
                .orderByDesc(SensitiveWordRule::getId));
    }

    /** 新增或更新规则，新增时初始化命中次数和启用状态 */
    public void saveRule(SensitiveWordRule rule) {
        if (rule.getId() == null) {
            rule.setHitCount(0);
            rule.setEnabled(rule.getEnabled() == null ? 1 : rule.getEnabled());
            ruleMapper.insert(rule);
        } else {
            ruleMapper.updateById(rule);
        }
    }

    public void deleteRule(Long id) {
        ruleMapper.deleteById(id);
    }

    /**
     * 对评论内容执行风控匹配，命中 BLOCK 立即返回，其余规则继续匹配。
     */
    public FilterResult check(String content) {
        FilterResult result = new FilterResult();
        List<SensitiveWordRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<SensitiveWordRule>()
                .eq(SensitiveWordRule::getEnabled, 1)
                .orderByAsc(SensitiveWordRule::getSort));

        for (SensitiveWordRule rule : rules) {
            String matched = match(rule, content);
            if (matched != null) {
                result.matchedRule = rule.getRuleName();
                rule.setHitCount(rule.getHitCount() == null ? 1 : rule.getHitCount() + 1);
                ruleMapper.updateById(rule);
                // 优先级：BLOCK > REVIEW
                if ("BLOCK".equals(rule.getAction())) {
                    result.status = "BLOCK";
                    return result;
                } else if ("REVIEW".equals(rule.getAction())) {
                    result.status = "REVIEW";
                }
            }
        }
        return result;
    }

    private String match(SensitiveWordRule rule, String content) {
        if (content == null) {
            content = "";
        }
        String value = rule.getRuleValue();
        if (!StringUtils.hasText(value)) {
            return null;
        }
        switch (rule.getRuleType()) {
            case "KEYWORD":
            case "BLACKLIST":
                for (String kw : value.split("[,，|]")) {
                    if (StringUtils.hasText(kw) && content.contains(kw.trim())) {
                        return "命中关键词：" + kw.trim();
                    }
                }
                return null;
            case "REGEX":
                try {
                    if (Pattern.compile(value).matcher(content).find()) {
                        return "命中正则：" + value;
                    }
                } catch (PatternSyntaxException e) {
                    log.warn("敏感词正则非法 ruleId={} value={}", rule.getId(), value);
                }
                return null;
            case "REPEAT":
                int days = parseInt(value, 7);
                Long count = commentMapper.selectCount(new LambdaQueryWrapper<Comment>()
                        .eq(Comment::getContent, content)
                        .ge(Comment::getCreateTime, LocalDateTime.now().minusDays(days)));
                if (count != null && count > 0) {
                    return days + " 日内存在重复评论";
                }
                return null;
            default:
                return null;
        }
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return def;
        }
    }
}
