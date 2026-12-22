package com.weiyou.mall.security;

import com.weiyou.mall.common.ResultCode;
import org.springframework.security.core.AuthenticationException;

/**
 * 认证异常，携带业务码，让 AuthenticationEntryPoint 能区分令牌过期（4011）和无效（4012）。
 *
 * 由 JwtAuthenticationFilter 在令牌不合法时抛出，ExceptionTranslationFilter 捕获后写出 JSON 401。
 */
public class JwtAuthException extends AuthenticationException {

    private final ResultCode resultCode;

    public JwtAuthException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.resultCode = resultCode;
    }

    public JwtAuthException(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }
}
