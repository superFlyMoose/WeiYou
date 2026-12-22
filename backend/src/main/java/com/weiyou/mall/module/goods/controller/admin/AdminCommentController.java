package com.weiyou.mall.module.goods.controller.admin;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.weiyou.mall.common.Result;
import com.weiyou.mall.entity.Comment;
import com.weiyou.mall.module.goods.service.CommentService;
import com.weiyou.mall.audit.Audit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * 评论管理接口（B 端），提供评论分页、审核和删除。
 */
@RestController
@RequestMapping("/api/b/comment")
@PreAuthorize("hasAuthority('PERM_GOODS_MANAGE')")
public class AdminCommentController {

    @Autowired
    private CommentService commentService;

    @GetMapping("/list")
    public Result<Page<Comment>> list(@RequestParam(required = false) Integer status,
                                      @RequestParam(defaultValue = "1") int pageNum,
                                      @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(commentService.listForAdmin(status, pageNum, pageSize));
    }

    /** 审核评论，status 为 1 通过、2 驳回 */
    @PostMapping("/audit")
    @Audit(action = "COMMENT_AUDIT", targetType = "COMMENT")
    public Result<Void> audit(@RequestParam Long commentId, @RequestParam Integer status) {
        commentService.audit(commentId, status);
        return Result.success();
    }

    @PostMapping("/delete")
    @Audit(action = "COMMENT_DELETE", targetType = "COMMENT")
    public Result<Void> delete(@RequestParam Long commentId) {
        commentService.delete(commentId);
        return Result.success();
    }
}
