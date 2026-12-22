package com.weiyou.mall.common;

import lombok.Getter;

/**
 * 接口返回状态码，code 与前端约定，msg 可直接展示。
 */
@Getter
public enum ResultCode {

    /** 成功 */
    SUCCESS(200, "success"),
    /** 未预期的系统异常，兜底 */
    FAIL(500, "系统异常"),
    /** 未登录或登录已过期 */
    UNAUTHORIZED(401, "未登录或登录已过期"),
    /** 参数校验不通过 */
    PARAM_ERROR(400, "参数错误"),
    /** 访问令牌过期，前端用刷新令牌续期 */
    TOKEN_EXPIRED(4011, "登录已过期，请刷新令牌"),
    /** 令牌伪造、已退出或版本不匹配 */
    JWT_INVALID(4012, "令牌无效，请重新登录"),

    /** 注册时账号已存在 */
    USER_EXIST(1001, "该账号已注册"),
    /** 账号或密码错误 */
    LOGIN_FAIL(1002, "账号或密码错误"),
    /** 账号已被运营锁定/禁用 */
    USER_DISABLED(1015, "账号已被禁用，请联系管理员"),
    /** 商品不存在或已下架 */
    GOODS_NOT_EXIST(1003, "商品不存在或已下架"),
    /** 库存不足，下单或扣减库存时返回 */
    STOCK_NOT_ENOUGH(1004, "商品库存不足"),
    /** 订单不存在 */
    ORDER_NOT_EXIST(1005, "订单不存在"),
    /** 鉴权不通过，@PreAuthorize 拦截时返回 */
    PERMISSION_DENIED(1006, "无操作权限"),
    /** 秒杀未到开始时间 */
    SECKILL_NOT_START(1007, "秒杀未开始"),
    /** 秒杀已结束 */
    SECKILL_ENDED(1008, "秒杀已结束"),
    /** 秒杀库存已扣完 */
    SECKILL_SOLD_OUT(1009, "已售罄"),
    /** 同一用户重复参与 */
    SECKILL_REPEAT(1010, "您已参与过该秒杀"),
    /** 秒杀接口触发限流 */
    SECKILL_LIMIT(1011, "请求过于频繁，请稍后再试"),
    /** 限流超限，@RateLimit 触发 */
    RATE_LIMITED(1012, "请求过于频繁，请稍后再试"),
    /** 重复提交，@Idempotent 判定 */
    REPEAT_SUBMIT(1013, "请勿重复提交"),
    /** 幂等令牌缺失或已被消费 */
    TOKEN_INVALID(1014, "幂等令牌无效或已失效"),
    /** 评论内容未通过审核 */
    CONTENT_BLOCKED(1020, "评论包含违规内容，未通过审核"),
    /** AI 服务不可用，一般是 Ollama 或 Redis Stack 没启动 */
    AI_SERVICE_UNAVAILABLE(2001, "AI 服务暂不可用，请确认 Ollama / Redis Stack 已启动");

    private final int code;
    private final String msg;

    ResultCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }
}
