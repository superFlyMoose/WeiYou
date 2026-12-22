-- 自动初始化 B 端超级管理员（演示账号 admin / 123456）
-- 仅由 MySQL 官方镜像在【全新数据卷首次启动】时自动执行（docker-entrypoint-initdb.d 机制）。
-- 密码 e10adc3949ba59abbe56e057f20f883e 为 123456 的 MD5，后端登录时会识别为旧 MD5 账户并透明升级为 BCrypt。
-- weiyou_admin_user_role 的超级管理员绑定由 schema.sql 的关联语句在 admin 存在时完成；此处兜底保证即使顺序差异也关联成功。
SET NAMES utf8mb4;

INSERT INTO weiyou_admin_user (admin_user_id, login_user_name, login_password, nick_name, locked, create_time)
  VALUES (1, 'admin', 'e10adc3949ba59abbe56e057f20f883e', '超级管理员', 0, NOW())
  ON DUPLICATE KEY UPDATE login_user_name = login_user_name;

INSERT IGNORE INTO weiyou_admin_user_role (admin_user_id, role_id) VALUES (1, 1);
