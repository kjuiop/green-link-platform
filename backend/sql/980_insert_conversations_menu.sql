-- [#980] shop-admin '상담 기록' 메뉴 등록
-- 실행 환경: shop DB (dev → prod) 직접 실행, shop-api 배포 후
-- 권한: SUPER_ADMIN, PARTNER_ADMIN, BRAND_ADMIN
-- 정렬: 주문 관리 → 고객 관리 → 상담 기록. 순서 값이 같으면 먼저 만든 메뉴(id)가 앞이므로 셋을 같은 순서 값으로 맞춘다
-- 재실행 안전: 메뉴는 url 이 없을 때만 추가, 순서 맞추기는 같은 값으로 덮어쓰기

INSERT INTO shop_menus (name, url, icon, sort_order, parent_id)
SELECT '상담 기록', '/conversations', 'conversations',
       COALESCE((SELECT MIN(p.sort_order) FROM shop_menus p WHERE p.url = '/orders'), 2), NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM shop_menus WHERE url = '/conversations');

-- 974 를 먼저(이전 버전으로) 실행해 '고객 관리'가 '주문 관리 + 1' 에 들어간 경우도 맞춘다
UPDATE shop_menus m
JOIN (SELECT MIN(sort_order) AS s FROM shop_menus WHERE url = '/orders') o
SET m.sort_order = o.s
WHERE m.url IN ('/customers', '/conversations') AND m.parent_id IS NULL;

INSERT INTO shop_menu_roles (menu_id, role)
SELECT m.id, r.role
FROM shop_menus m
JOIN (SELECT 'SUPER_ADMIN' AS role UNION ALL SELECT 'PARTNER_ADMIN' UNION ALL SELECT 'BRAND_ADMIN') r
WHERE m.url = '/conversations'
  AND NOT EXISTS (
    SELECT 1 FROM shop_menu_roles mr WHERE mr.menu_id = m.id AND mr.role = r.role
  );
