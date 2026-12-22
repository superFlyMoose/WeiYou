package com.weiyou.mall.common;

import lombok.Getter;

/**
 * 业务异常，携带业务码，由 GlobalExceptionHandler 统一转成 Result 返回。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String msg) {
        super(msg);
        this.code = code;
    }

    public BizException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.code = resultCode.getCode();
    }

    public BizException(ResultCode resultCode, String msg) {
        super(msg);
        this.code = resultCode.getCode();
    }

    public BizException(String msg) {
        super(msg);
        this.code = ResultCode.FAIL.getCode();
    }
}
