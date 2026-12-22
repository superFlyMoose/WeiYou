-- =====================================================
-- weiyou_mall 增量迁移脚本（v1 -> v2）
-- 用途：在不清空现有数据的前提下，补齐本次改造所需的结构
--   1) 给 4 张既有表补充审计列 update_time / is_deleted
--   2) 新建 3 张表：weiyou_order_flow / weiyou_comment / weiyou_sensitive_word_rule
--   3) 写入敏感词规则种子数据
-- 幂等：重复执行安全（列/表不存在才加，种子用 INSERT IGNORE）
-- 使用方式：
--   mysql -u root -p weiyou_mall < upgrade_v2_audit_comment_flow.sql
-- =====================================================

CREATE DATABASE IF NOT EXISTS weiyou_mall
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE weiyou_mall;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- -------------------- 1. 幂等补充审计列 --------------------
DROP PROCEDURE IF EXISTS __add_col;
DELIMITER $$
CREATE PROCEDURE __add_col(IN p_table VARCHAR(64), IN p_col VARCHAR(64), IN p_def VARCHAR(512))
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'weiyou_mall' AND table_name = p_table AND column_name = p_col
  ) THEN
    SET @__sql = CONCAT('ALTER TABLE ', p_table, ' ADD COLUMN ', p_col, ' ', p_def);
    PREPARE __stmt FROM @__sql;
    EXECUTE __stmt;
    DEALLOCATE PREPARE __stmt;
  END IF;
END$$
DELIMITER ;

CALL __add_col('weiyou_goods',        'update_time', "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'");
CALL __add_col('weiyou_goods',        'is_deleted',  "TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)'");
CALL __add_col('weiyou_order',        'update_time', "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'");
CALL __add_col('weiyou_order',        'is_deleted',  "TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)'");
CALL __add_col('weiyou_user_address', 'update_time', "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'");
CALL __add_col('weiyou_user_address', 'is_deleted',  "TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)'");
CALL __add_col('weiyou_carousel',     'update_time', "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'");
CALL __add_col('weiyou_carousel',     'is_deleted',  "TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)'");

DROP PROCEDURE __add_col;

-- -------------------- 2. 新建 3 张表 --------------------
CREATE TABLE IF NOT EXISTS weiyou_order_flow (
  flow_id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '流水id',
  order_no      VARCHAR(20)  NOT NULL COMMENT '订单号',
  node          VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '节点(CREATE/PAY/SHIP/CONFIRM/CANCEL/CLOSE)',
  action        VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '动作描述',
  operator      VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '操作人(用户id/ADMIN/SYSTEM)',
  operator_type VARCHAR(16)  NOT NULL DEFAULT '' COMMENT '操作人类型(USER/ADMIN/SYSTEM)',
  remark        VARCHAR(128) NOT NULL DEFAULT '' COMMENT '备注',
  is_deleted    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (flow_id),
  KEY idx_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单流转轨迹表';

CREATE TABLE IF NOT EXISTS weiyou_comment (
  comment_id   BIGINT        NOT NULL AUTO_INCREMENT COMMENT '评价id',
  goods_id     BIGINT        NOT NULL COMMENT '商品id',
  user_id      BIGINT        NOT NULL COMMENT '用户id',
  user_name    VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '用户昵称',
  order_no     VARCHAR(20)   NOT NULL DEFAULT '' COMMENT '关联订单号',
  content      VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '评价内容(html，已XSS净化)',
  rating       TINYINT       NOT NULL DEFAULT 5 COMMENT '评分(1-5)',
  status       TINYINT       NOT NULL DEFAULT 1 COMMENT '审核状态(0待审核 1通过 2驳回)',
  is_deleted   TINYINT       NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (comment_id),
  KEY idx_goods_id (goods_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品评价表';

CREATE TABLE IF NOT EXISTS weiyou_sensitive_word_rule (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '规则id',
  rule_name    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '规则名称',
  rule_type    VARCHAR(16)  NOT NULL DEFAULT 'KEYWORD' COMMENT '类型(KEYWORD/REGEX/BLACKLIST/REPEAT)',
  rule_value   VARCHAR(500) NOT NULL DEFAULT '' COMMENT '规则值(关键词/正则/天数)',
  match_scope  VARCHAR(16)  NOT NULL DEFAULT 'CONTENT' COMMENT '匹配范围',
  action       VARCHAR(16)  NOT NULL DEFAULT 'BLOCK' COMMENT '处置(BLOCK/REVIEW)',
  hit_count    INT          NOT NULL DEFAULT 0 COMMENT '命中次数',
  enabled      TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用(0否 1是)',
  sort         INT          NOT NULL DEFAULT 0 COMMENT '排序',
  remark       VARCHAR(128) NOT NULL DEFAULT '' COMMENT '备注',
  is_deleted   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='敏感词/内容风控规则表';

-- -------------------- 3. 敏感词规则种子数据 --------------------
INSERT IGNORE INTO weiyou_sensitive_word_rule (rule_name, rule_type, rule_value, action, sort, remark) VALUES
 ('违规词拦截', 'KEYWORD', '代开发票,赌博,色情', 'BLOCK', 1, '命中即拦截评论'),
 ('刷评防护',   'REPEAT', '7', 'REVIEW', 2, '7日内重复内容转人工审核');

SET FOREIGN_KEY_CHECKS = 1;
