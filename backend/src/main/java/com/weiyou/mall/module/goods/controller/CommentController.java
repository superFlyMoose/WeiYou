package com.weiyou.mall.module.goods.controller;

import com.weiyou.mall.common.Result;
import com.weiyou.mall.dto.CommentDTO;
import com.weiyou.mall.module.goods.service.CommentService;
import com.weiyou.mall.vo.CommentVO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商品评论接口（C 端），提供评论分页和提交评论。
 */
@RestController
@RequestMapping("/api/c/comment")
public class CommentController {

    @Autowired
    private CommentService commentService;

    /** 某商品的评论分页，只返回审核通过的评论 */
    @GetMapping("/list")
    public Result<Page<CommentVO>> list(@RequestParam Long goodsId,
                                        @RequestParam(defaultValue = "1") Long pageNum,
                                        @RequestParam(defaultValue = "10") Long pageSize) {
        return Result.success(commentService.listByGoods(goodsId, pageNum, pageSize));
    }

    @PostMapping("/add")
    public Result<Void> add(@RequestAttribute("userId") Long userId,
                            @Valid @RequestBody CommentDTO dto) {
        commentService.add(userId, dto);
        return Result.success();
    }
}
