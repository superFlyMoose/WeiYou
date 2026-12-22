INSERT IGNORE INTO weiyou_permission
    (permission_id, permission_name, permission_key, remark)
VALUES
    (9, '秒杀活动管理', 'PERM_SECKILL_MANAGE', '');

INSERT IGNORE INTO weiyou_role_permission (role_id, permission_id) VALUES
    (1, 9), (2, 9);

CREATE TABLE IF NOT EXISTS weiyou_mq_consume_log (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  consumer_name VARCHAR(64) NOT NULL,
  message_key   VARCHAR(128) NOT NULL,
  create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_consumer_message (consumer_name, message_key),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息消费幂等记录';

CREATE TABLE IF NOT EXISTS weiyou_audit_log (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  operator_type   VARCHAR(16)   DEFAULT NULL,
  operator_id     BIGINT        DEFAULT NULL,
  action          VARCHAR(64)   NOT NULL,
  target_type     VARCHAR(64)   NOT NULL,
  target_key      VARCHAR(128)  DEFAULT NULL,
  request_summary VARCHAR(2000) DEFAULT NULL,
  request_ip      VARCHAR(64)   DEFAULT NULL,
  trace_id        VARCHAR(64)   DEFAULT NULL,
  success         TINYINT       NOT NULL DEFAULT 1,
  error_message   VARCHAR(500)  DEFAULT NULL,
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_operator_time (operator_id, create_time),
  KEY idx_target (target_type, target_key),
  KEY idx_trace (trace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台敏感操作审计日志';
