package com.weiyou.mall.common;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * 日志追踪过滤器，为每个请求准备 traceId 放进 MDC，logback 用 %X{traceId} 输出。
 *
 * 请求头带 X-Trace-Id 时沿用（网关透传），否则本地生成 16 位随机串；
 * 请求结束后清理 MDC，避免线程池复用串号。
 */
@Component
public class TraceIdFilter implements Filter {

    private static final String TRACE_ID = "traceId";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String tid = null;
        if (request instanceof HttpServletRequest httpReq) {
            tid = httpReq.getHeader("X-Trace-Id");
        }
        if (tid == null || tid.isEmpty()) {
            tid = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        MDC.put(TRACE_ID, tid);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(TRACE_ID);
        }
    }
}
