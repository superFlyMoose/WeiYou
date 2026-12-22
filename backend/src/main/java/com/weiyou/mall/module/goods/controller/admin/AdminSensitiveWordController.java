package com.weiyou.mall.module.goods.controller.admin;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.SensitiveWordRule;
import com.weiyou.mall.module.goods.service.SensitiveWordService;
import com.weiyou.mall.audit.Audit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

/**
 * 敏感词规则管理接口（B 端）。
 */
@RestController
@RequestMapping("/api/b/sensitive-word")
@PreAuthorize("hasAuthority('PERM_GOODS_MANAGE')")
public class AdminSensitiveWordController {

    @Autowired
    private SensitiveWordService sensitiveWordService;

    @GetMapping("/list")
    public Result<List<SensitiveWordRule>> list() {
        return Result.success(sensitiveWordService.listRules());
    }

    @PostMapping("/save")
    @Audit(action = "SENSITIVE_WORD_SAVE", targetType = "SENSITIVE_WORD")
    public Result<Void> save(@RequestBody SensitiveWordRule rule) {
        sensitiveWordService.saveRule(rule);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Audit(action = "SENSITIVE_WORD_DELETE", targetType = "SENSITIVE_WORD")
    public Result<Void> delete(@PathVariable Long id) {
        sensitiveWordService.deleteRule(id);
        return Result.success();
    }
}
