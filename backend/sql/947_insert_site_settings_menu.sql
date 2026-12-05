-- [#947] shop-admin 설정 > '사이트 설정' 메뉴 등록 (사이트 공통 외부 API 키 관리, 슈퍼관리자 전용)
-- 실행 환경: shop DB (dev / prod 각각). prod 는 shop-admin(/settings/site 페이지)·shop-api 배포 후 실행
-- 재실행 안전: url = '/settings/site' 가 없을 때만 넣고, 역할도 없을 때만 넣으므로 두 번 실행해도 결과가 같다
-- 실행 전 확인: SELECT id, name, url, parent_id, sort_order FROM shop_menus WHERE name = '설정' OR url = '/settings/site';
-- 새로 만든 DB 는 ShopDataInitializer 기본 메뉴에 이미 들어 있어 이 SQL 이 필요 없다

INSERT INTO shop_menus (name, url, icon, sort_order, parent_id)
SELECT '사이트 설정', '/settings/site', 'site-settings',
       COALESCE((SELECT MAX(c.sort_order) FROM shop_menus c WHERE c.parent_id = g.id), 0) + 1, g.id
FROM (SELECT MIN(id) AS id FROM shop_menus WHERE name = '설정' AND url IS NULL AND parent_id IS NULL) g
WHERE g.id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM shop_menus WHERE url = '/settings/site');

INSERT INTO shop_menu_roles (menu_id, role)
SELECT m.id, 'SUPER_ADMIN'
FROM shop_menus m
WHERE m.url = '/settings/site'
  AND NOT EXISTS (SELECT 1 FROM shop_menu_roles mr WHERE mr.menu_id = m.id AND mr.role = 'SUPER_ADMIN');

-- 확인: SELECT m.id, m.name, m.url, m.parent_id, m.sort_order, r.role
--        FROM shop_menus m JOIN shop_menu_roles r ON r.menu_id = m.id WHERE m.url = '/settings/site';
