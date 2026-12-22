package com.weiyou.mall.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.weiyou.mall.entity.AuditLog;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.Date;

/**
 * 审计日志服务，收集操作动作、参数摘要、操作人和请求信息后落库。
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final int SUMMARY_MAX_LENGTH = 2_000;

    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogMapper auditLogMapper, ObjectMapper objectMapper) {
        this.auditLogMapper = auditLogMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 记录一次操作审计。
     *
     * @param audit 方法上的审计注解
     * @param args  方法入参
     * @param error 方法抛出的异常，成功时为 null
     */
    public void record(Audit audit, Object[] args, Throwable error) {
        try {
            AuditLog entry = new AuditLog();
            entry.setAction(audit.action());
            entry.setTargetType(audit.targetType());
            entry.setTargetKey(args.length == 0 ? "" : String.valueOf(args[0]));
            entry.setRequestSummary(summarize(args));
            entry.setSuccess(error == null ? 1 : 0);
            entry.setErrorMessage(error == null ? null : truncate(error.getMessage()));
            entry.setCreateTime(new Date());
            entry.setTraceId(org.slf4j.MDC.get("traceId"));

            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal()
                    instanceof com.weiyou.mall.security.LoginPrincipal principal) {
                entry.setOperatorType(principal.getType());
                entry.setOperatorId(principal.getId());
            }

            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String forwarded = request.getHeader("X-Forwarded-For");
                entry.setRequestIp(forwarded == null
                        ? request.getRemoteAddr() : forwarded.split(",")[0].trim());
            }
            auditLogMapper.insert(entry);
        } catch (Exception auditError) {
            log.error("写入审计日志失败 action={}", audit.action(), auditError);
        }
    }

    private String summarize(Object[] args) {
        try {
            JsonNode tree = objectMapper.valueToTree(Arrays.asList(args));
            maskSecrets(tree);
            return truncate(objectMapper.writeValueAsString(tree));
        } catch (Exception e) {
            return truncate(Arrays.toString(args));
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= SUMMARY_MAX_LENGTH
                ? value : value.substring(0, SUMMARY_MAX_LENGTH);
    }

    private void maskSecrets(JsonNode node) {
        if (node instanceof ObjectNode object) {
            object.properties().forEach(entry -> {
                String name = entry.getKey().toLowerCase();
                if (name.contains("password") || name.contains("token") || name.contains("secret")) {
                    object.put(entry.getKey(), "***");
                } else {
                    maskSecrets(entry.getValue());
                }
            });
        } else if (node instanceof ArrayNode array) {
            array.forEach(this::maskSecrets);
        }
    }
}
