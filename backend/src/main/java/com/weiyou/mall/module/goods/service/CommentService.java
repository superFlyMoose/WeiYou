package com.weiyou.mall.module.goods.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.HtmlSanitizer;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.dto.CommentDTO;
import com.weiyou.mall.entity.Comment;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.module.goods.mapper.CommentMapper;
import com.weiyou.mall.module.user.mapper.UserMapper;
import com.weiyou.mall.vo.CommentVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 商品评价服务。
 *
 * 提交时先做 XSS 净化再过敏感词：命中 BLOCK 直接拒绝，命中 REVIEW 转人工审核。
 */
@Service
public class CommentService {

    @Autowired
    private CommentMapper commentMapper;

    @Autowired
    private SensitiveWordService sensitiveWordService;

    @Autowired
    private UserMapper userMapper;

    /** C 端：某商品已通过审核的评论分页 */
    public Page<CommentVO> listByGoods(Long goodsId, long pageNum, long pageSize) {
        Page<Comment> page = new Page<>(pageNum, pageSize);
        commentMapper.selectPage(page, new LambdaQueryWrapper<Comment>()
                .eq(Comment::getGoodsId, goodsId)
                .eq(Comment::getStatus, 1)
                .orderByDesc(Comment::getCreateTime));
        Page<CommentVO> vo = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        vo.setRecords(page.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return vo;
    }

    /** C 端：提交评论 */
    public void add(Long userId, CommentDTO dto) {
        User user = userMapper.selectById(userId);
        String content = HtmlSanitizer.sanitize(dto.getContent());
        SensitiveWordService.FilterResult result = sensitiveWordService.check(content);
        if (result.isBlocked()) {
            throw new BizException(ResultCode.CONTENT_BLOCKED);
        }
        Comment comment = new Comment();
        comment.setGoodsId(dto.getGoodsId());
        comment.setUserId(userId);
        comment.setUserName(user != null ? user.getNickName() : "匿名用户");
        comment.setOrderNo(dto.getOrderNo());
        comment.setContent(content);
        comment.setRating(dto.getRating());
        // 命中 REVIEW 规则进入待审核(2)，否则直接通过(1)
        comment.setStatus(result.isNeedReview() ? 2 : 1);
        commentMapper.insert(comment);
    }

    /** B 端：评论分页（可按状态筛选） */
    public Page<Comment> listForAdmin(Integer status, int pageNum, int pageSize) {
        Page<Comment> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Comment> qw = new LambdaQueryWrapper<Comment>().orderByDesc(Comment::getCreateTime);
        if (status != null) {
            qw.eq(Comment::getStatus, status);
        }
        return commentMapper.selectPage(page, qw);
    }

    /** B 端：审核（1 通过 / 2 驳回） */
    public void audit(Long commentId, int status) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "评论不存在");
        }
        comment.setStatus(status);
        commentMapper.updateById(comment);
    }

    /** B 端：删除（逻辑删除） */
    public void delete(Long commentId) {
        commentMapper.deleteById(commentId);
    }

    private CommentVO toVO(Comment comment) {
        CommentVO vo = new CommentVO();
        BeanUtils.copyProperties(comment, vo);
        return vo;
    }
}
