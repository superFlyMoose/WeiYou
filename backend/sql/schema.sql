-- =====================================================
-- weiyou商城 数据库初始化脚本（建库建表）
-- 数据库名 : weiyou_mall
-- 字符集   : utf8mb4
-- 执行顺序 : 先执行本文件，再执行 data.sql
-- 使用方式 :
--     mysql -u root -p < schema.sql
--     mysql -u root -p weiyou_mall < data.sql
-- =====================================================

CREATE DATABASE IF NOT EXISTS weiyou_mall
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE weiyou_mall;

-- 关闭外键检查，允许按任意顺序建表
-- 兼容 MySQL 容器 docker-entrypoint-initdb.d 自动执行（默认 latin1 连接）导致的中文乱码
SET NAMES utf8mb4;

SET FOREIGN_KEY_CHECKS = 0;

-- -------------------- 1. C端用户表 --------------------
DROP TABLE IF EXISTS weiyou_user;
CREATE TABLE weiyou_user (
  user_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户主键id',
  nick_name      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '用户昵称',
  login_name     VARCHAR(64)  NOT NULL COMMENT '登录名(手机号)',
  password_md5   VARCHAR(100) NOT NULL DEFAULT '' COMMENT '密码哈希(BCrypt，历史 MD5 账户登录时透明迁移)',
  introduce_sign VARCHAR(128) NOT NULL DEFAULT '' COMMENT '个性签名',
  is_deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  locked         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否锁定(0否 1是)',
  create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
  PRIMARY KEY (user_id),
  UNIQUE KEY uk_login_name (login_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='C端用户表';

-- -------------------- 2. B端管理员表 --------------------
DROP TABLE IF EXISTS weiyou_admin_user;
CREATE TABLE weiyou_admin_user (
  admin_user_id    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '管理员主键id',
  login_user_name  VARCHAR(64)  NOT NULL COMMENT '登录名',
  login_password   VARCHAR(100) NOT NULL DEFAULT '' COMMENT '密码哈希(BCrypt，历史 MD5 账户登录时透明迁移)',
  nick_name        VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '昵称',
  locked           TINYINT      NOT NULL DEFAULT 0 COMMENT '是否锁定(0否 1是)',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (admin_user_id),
  UNIQUE KEY uk_login_user_name (login_user_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='B端管理员表';

-- -------------------- 3. 商品分类表（支持多级） --------------------
DROP TABLE IF EXISTS weiyou_goods_category;
CREATE TABLE weiyou_goods_category (
  category_id    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '分类id',
  category_level TINYINT      NOT NULL DEFAULT 1 COMMENT '分类层级(1/2/3)',
  parent_id      BIGINT       NOT NULL DEFAULT 0 COMMENT '父分类id(一级为0)',
  category_name  VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '分类名称',
  category_rank  INT          NOT NULL DEFAULT 0 COMMENT '排序值(越小越靠前)',
  create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (category_id),
  KEY idx_parent_id (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

-- -------------------- 4. 商品表 --------------------
DROP TABLE IF EXISTS weiyou_goods;
CREATE TABLE weiyou_goods (
  goods_id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '商品id',
  goods_name           VARCHAR(128) NOT NULL DEFAULT '' COMMENT '商品名称',
  goods_intro          VARCHAR(200) NOT NULL DEFAULT '' COMMENT '商品简介',
  goods_category_id    BIGINT       NOT NULL DEFAULT 0 COMMENT '三级分类id',
  goods_cover_img      VARCHAR(256) NOT NULL DEFAULT '' COMMENT '商品主图',
  goods_carousel       VARCHAR(1000)NOT NULL DEFAULT '' COMMENT '商品轮播图(逗号分隔多张)',
  goods_detail_content LONGTEXT     COMMENT '商品详情(html)',
  original_price       DECIMAL(10,2)NOT NULL DEFAULT 0 COMMENT '原价',
  selling_price        DECIMAL(10,2)NOT NULL DEFAULT 0 COMMENT '售价',
  stock_num            INT          NOT NULL DEFAULT 0 COMMENT '库存',
  tag                  VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '标签',
  goods_sales          INT          NOT NULL DEFAULT 0 COMMENT '销量',
  goods_status         TINYINT      NOT NULL DEFAULT 1 COMMENT '上架状态(0下架 1上架)',
  create_time          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  is_deleted           TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  PRIMARY KEY (goods_id),
  KEY idx_category_id (goods_category_id),
  KEY idx_goods_status (goods_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- -------------------- 5. 首页轮播图表 --------------------
DROP TABLE IF EXISTS weiyou_carousel;
CREATE TABLE weiyou_carousel (
  carousel_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '轮播图id',
  carousel_url  VARCHAR(256) NOT NULL DEFAULT '' COMMENT '轮播图地址',
  redirect_url  VARCHAR(256) NOT NULL DEFAULT '' COMMENT '点击跳转地址',
  carousel_rank INT          NOT NULL DEFAULT 0 COMMENT '排序值(越小越靠前)',
  is_deleted    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (carousel_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='首页轮播图表';

-- -------------------- 6. 购物车表 --------------------
DROP TABLE IF EXISTS weiyou_shopping_cart;
CREATE TABLE weiyou_shopping_cart (
  cart_item_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '购物车项id',
  user_id      BIGINT NOT NULL COMMENT '用户id',
  goods_id     BIGINT NOT NULL COMMENT '商品id',
  goods_count  INT    NOT NULL DEFAULT 1 COMMENT '购买数量',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '添加时间',
  PRIMARY KEY (cart_item_id),
  UNIQUE KEY uk_user_goods (user_id, goods_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表';

-- -------------------- 7. 收货地址表 --------------------
DROP TABLE IF EXISTS weiyou_user_address;
CREATE TABLE weiyou_user_address (
  address_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '地址id',
  user_id        BIGINT       NOT NULL COMMENT '用户id',
  user_name      VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '收货人姓名',
  user_phone     VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '收货人电话',
  province_name  VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '省',
  city_name      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '市',
  detail_address VARCHAR(128) NOT NULL DEFAULT '' COMMENT '详细地址',
  default_flag   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认(0否 1是)',
  create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  is_deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  PRIMARY KEY (address_id),
  KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收货地址表';

-- -------------------- 8. 订单表 --------------------
DROP TABLE IF EXISTS weiyou_order;
CREATE TABLE weiyou_order (
  order_id      BIGINT    NOT NULL AUTO_INCREMENT COMMENT '订单主键id',
  order_no      VARCHAR(20) NOT NULL COMMENT '订单号',
  user_id       BIGINT    NOT NULL COMMENT '用户id',
  total_price   DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '订单总价',
  pay_status    TINYINT   NOT NULL DEFAULT 0 COMMENT '支付状态(0未付 1已付)',
  order_status  TINYINT   NOT NULL DEFAULT 0 COMMENT '订单状态(0待支付 1已支付/待发货 2已发货 3已完成 4已关闭)',
  pay_type      TINYINT   NOT NULL DEFAULT 1 COMMENT '支付方式(1支付宝 2微信)',
  user_name     VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '收货人',
  user_phone    VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '收货电话',
  address       VARCHAR(256) NOT NULL DEFAULT '' COMMENT '收货地址',
  extra_info    VARCHAR(256) NOT NULL DEFAULT '' COMMENT '订单备注',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  is_deleted    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否删除(0否 1是)',
  PRIMARY KEY (order_id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

-- -------------------- 9. 订单项表 --------------------
DROP TABLE IF EXISTS weiyou_order_item;
CREATE TABLE weiyou_order_item (
  order_item_id    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '订单项id',
  order_no         VARCHAR(20)  NOT NULL COMMENT '订单号',
  goods_id         BIGINT       NOT NULL COMMENT '商品id',
  goods_name       VARCHAR(128) NOT NULL DEFAULT '' COMMENT '商品名称(快照)',
  goods_cover_img  VARCHAR(256) NOT NULL DEFAULT '' COMMENT '商品主图(快照)',
  selling_price    DECIMAL(10,2)NOT NULL DEFAULT 0 COMMENT '商品价格(快照)',
  goods_count      INT          NOT NULL DEFAULT 1 COMMENT '购买数量',
  PRIMARY KEY (order_item_id),
  KEY idx_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单项表';

-- -------------------- 10. RBAC：角色 / 权限 / 管理员-角色 / 角色-权限 --------------------
DROP TABLE IF EXISTS weiyou_role_permission;
DROP TABLE IF EXISTS weiyou_admin_user_role;
DROP TABLE IF EXISTS weiyou_permission;
DROP TABLE IF EXISTS weiyou_role;

CREATE TABLE weiyou_role (
  role_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '角色id',
  role_name   VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '角色名称',
  role_key    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '角色标识(如 SUPER_ADMIN / ADMIN)',
  remark      VARCHAR(128) NOT NULL DEFAULT '' COMMENT '备注',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (role_id),
  UNIQUE KEY uk_role_key (role_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

CREATE TABLE weiyou_permission (
  permission_id    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '权限id',
  permission_name  VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '权限名称',
  permission_key   VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '权限标识(如 PERM_GOODS_MANAGE)',
  remark           VARCHAR(128) NOT NULL DEFAULT '' COMMENT '备注',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (permission_id),
  UNIQUE KEY uk_permission_key (permission_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限表';

CREATE TABLE weiyou_admin_user_role (
  admin_user_id BIGINT NOT NULL COMMENT '管理员id',
  role_id       BIGINT NOT NULL COMMENT '角色id',
  PRIMARY KEY (admin_user_id, role_id),
  KEY idx_role_id (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员-角色关联表';

CREATE TABLE weiyou_role_permission (
  role_id       BIGINT NOT NULL COMMENT '角色id',
  permission_id BIGINT NOT NULL COMMENT '权限id',
  PRIMARY KEY (role_id, permission_id),
  KEY idx_permission_id (permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-权限关联表';

-- 种子数据（显式 id，便于关联表引用；INSERT IGNORE 保证幂等）
INSERT IGNORE INTO weiyou_role (role_id, role_name, role_key, remark) VALUES
 (1, '超级管理员', 'SUPER_ADMIN', '拥有系统全部权限'),
 (2, '普通管理员', 'ADMIN', '商品/订单/分类/轮播图管理，不含账号与角色管理');

INSERT IGNORE INTO weiyou_permission (permission_id, permission_name, permission_key, remark) VALUES
 (1, '仪表盘',     'PERM_DASHBOARD', ''),
 (2, '商品管理',   'PERM_GOODS_MANAGE', ''),
 (3, '分类管理',   'PERM_CATEGORY_MANAGE', ''),
 (4, '订单管理',   'PERM_ORDER_MANAGE', ''),
 (5, '轮播图管理', 'PERM_CAROUSEL_MANAGE', ''),
 (6, 'C端用户管理','PERM_USER_MANAGE', ''),
 (7, '管理员账号管理','PERM_ADMIN_USER_MANAGE', ''),
 (8, '角色权限管理','PERM_ROLE_MANAGE', ''),
 (9, '秒杀活动管理','PERM_SECKILL_MANAGE', '');

-- 超级管理员拥有全部权限
INSERT IGNORE INTO weiyou_role_permission (role_id, permission_id) VALUES
 (1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9);
-- 普通管理员：除账号管理与角色管理外
INSERT IGNORE INTO weiyou_role_permission (role_id, permission_id) VALUES
 (2,1),(2,2),(2,3),(2,4),(2,5),(2,6),(2,9);

-- 默认管理员 admin 绑定超级管理员角色
INSERT IGNORE INTO weiyou_admin_user_role (admin_user_id, role_id)
 SELECT admin_user_id, 1 FROM weiyou_admin_user WHERE login_user_name = 'admin';

-- -------------------- 11. 订单流转轨迹表 --------------------
DROP TABLE IF EXISTS weiyou_order_flow;
CREATE TABLE weiyou_order_flow (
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

-- -------------------- 12. 商品评价表 --------------------
DROP TABLE IF EXISTS weiyou_comment;
CREATE TABLE weiyou_comment (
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

-- -------------------- 13. 敏感词/内容风控规则表 --------------------
DROP TABLE IF EXISTS weiyou_sensitive_word_rule;
CREATE TABLE weiyou_sensitive_word_rule (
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

-- 敏感词规则种子数据（评论风控开箱可用）
INSERT IGNORE INTO weiyou_sensitive_word_rule (rule_name, rule_type, rule_value, action, sort, remark) VALUES
 ('违规词拦截', 'KEYWORD', '代开发票,赌博,色情', 'BLOCK', 1, '命中即拦截评论'),
 ('刷评防护',   'REPEAT', '7', 'REVIEW', 2, '7日内重复内容转人工审核');

-- -------------------- 17. 秒杀活动表 --------------------
DROP TABLE IF EXISTS weiyou_seckill_activity;
CREATE TABLE weiyou_seckill_activity (
  id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '活动id',
  goods_id      BIGINT        NOT NULL DEFAULT 0 COMMENT '关联商品id',
  seckill_price DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '秒杀价',
  stock_count   INT           NOT NULL DEFAULT 0 COMMENT '秒杀库存',
  start_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '活动开始时间',
  end_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '活动结束时间',
  status        TINYINT       NOT NULL DEFAULT 0 COMMENT '状态(0未开始 1进行中 2已结束)',
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_goods_id (goods_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动表';

-- -------------------- 18. 秒杀订单表 --------------------
DROP TABLE IF EXISTS weiyou_seckill_order;
CREATE TABLE weiyou_seckill_order (
  id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '秒杀订单id',
  order_no      VARCHAR(32)   NOT NULL DEFAULT '' COMMENT '订单号',
  user_id       BIGINT        NOT NULL DEFAULT 0 COMMENT '用户id',
  activity_id   BIGINT        NOT NULL DEFAULT 0 COMMENT '秒杀活动id',
  goods_id      BIGINT        NOT NULL DEFAULT 0 COMMENT '商品id',
  seckill_price DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '秒杀成交价',
  status        TINYINT       NOT NULL DEFAULT 0 COMMENT '状态(0未支付 1已支付 4已关闭)',
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  UNIQUE KEY uk_user_activity (user_id, activity_id),
  KEY idx_activity_id (activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀订单表';

-- -------------------- 19. 消息消费幂等表 --------------------
DROP TABLE IF EXISTS weiyou_mq_consume_log;
CREATE TABLE weiyou_mq_consume_log (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  consumer_name VARCHAR(64)  NOT NULL,
  message_key   VARCHAR(128) NOT NULL,
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_consumer_message (consumer_name, message_key),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息消费幂等记录';

-- -------------------- 20. 后台敏感操作审计 --------------------
DROP TABLE IF EXISTS weiyou_audit_log;
CREATE TABLE weiyou_audit_log (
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

SET FOREIGN_KEY_CHECKS = 1;
