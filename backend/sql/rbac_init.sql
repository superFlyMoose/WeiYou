-- RBAC 模块四：在已存在的 weiyou_mall 库上增量初始化（幂等，可重复执行）
-- 用法：mysql -u root -p weiyou_mall < database/rbac_init.sql

SET FOREIGN_KEY_CHECKS = 0;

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
 (8, '角色权限管理','PERM_ROLE_MANAGE', '');

INSERT IGNORE INTO weiyou_role_permission (role_id, permission_id) VALUES
 (1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8);
INSERT IGNORE INTO weiyou_role_permission (role_id, permission_id) VALUES
 (2,1),(2,2),(2,3),(2,4),(2,5),(2,6);

INSERT IGNORE INTO weiyou_admin_user_role (admin_user_id, role_id)
 SELECT admin_user_id, 1 FROM weiyou_admin_user WHERE login_user_name = 'admin';

SET FOREIGN_KEY_CHECKS = 1;
