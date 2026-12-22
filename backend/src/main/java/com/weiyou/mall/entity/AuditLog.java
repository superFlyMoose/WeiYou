package com.weiyou.mall.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 操作审计日志。
 */
@Data
@TableName("weiyou_audit_log")
public class AuditLog {
    @TableId
    private Long id;
    /** 操作人类型，取自登录主体 type，取值为 user 或 admin */
    private String operatorType;
    private Long operatorId;
    /** 操作动作 */
    private String action;
    /** 操作对象类型 */
    private String targetType;
    /** 操作对象主键 */
    private String targetKey;
    /** 请求参数摘要，已对密码、令牌等敏感字段脱敏 */
    private String requestSummary;
    private String requestIp;
    private String traceId;
    /** 是否成功：1 成功，0 失败 */
    private Integer success;
    private String errorMessage;
    private Date createTime;
}
