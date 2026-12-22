package com.weiyou.mall.audit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.weiyou.mall.entity.AuditLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审计日志 Mapper，对应 weiyou_audit_log 表。
 */
@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLog> {
}
