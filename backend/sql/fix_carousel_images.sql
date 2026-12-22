-- ============================================================
-- 修复首页轮播图图片不显示
-- 用法：
--   mysql --default-character-set=utf8mb4 -u root -p weiyou_mall < sql/fix_carousel_images.sql
-- 说明：
--   原 data.sql 中轮播 1~3 条引用了不存在的 /goods/banner*.jpg；
--   b_mock_data.sql 中轮播 4/5/7/10 又引用了不存在的大编号商品图（153/202/170/148.webp，
--   实际商品图最大编号为 120），导致首页轮播出现破碎图片。
--   本脚本将全部 13 条轮播统一改写为本地确已存在的商品图（幂等，可重复执行）。
--   注意：data.sql / b_mock_data.sql 属受保护种子文件，未改动；
--   重新执行初始化脚本后，请再执行本脚本修复一次。
-- ============================================================
UPDATE weiyou_carousel SET carousel_url = '/goods/101.webp' WHERE carousel_id = 1;
UPDATE weiyou_carousel SET carousel_url = '/goods/107.webp' WHERE carousel_id = 2;
UPDATE weiyou_carousel SET carousel_url = '/goods/19.webp'  WHERE carousel_id = 3;
UPDATE weiyou_carousel SET carousel_url = '/goods/2.webp'   WHERE carousel_id = 4;
UPDATE weiyou_carousel SET carousel_url = '/goods/3.webp'   WHERE carousel_id = 5;
UPDATE weiyou_carousel SET carousel_url = '/goods/18.webp'  WHERE carousel_id = 6;
UPDATE weiyou_carousel SET carousel_url = '/goods/5.webp'   WHERE carousel_id = 7;
UPDATE weiyou_carousel SET carousel_url = '/goods/91.webp'  WHERE carousel_id = 8;
UPDATE weiyou_carousel SET carousel_url = '/goods/28.webp'  WHERE carousel_id = 9;
UPDATE weiyou_carousel SET carousel_url = '/goods/6.webp'   WHERE carousel_id = 10;
UPDATE weiyou_carousel SET carousel_url = '/goods/4.webp'   WHERE carousel_id = 11;
UPDATE weiyou_carousel SET carousel_url = '/goods/62.webp'  WHERE carousel_id = 12;
UPDATE weiyou_carousel SET carousel_url = '/goods/50.webp'  WHERE carousel_id = 13;
