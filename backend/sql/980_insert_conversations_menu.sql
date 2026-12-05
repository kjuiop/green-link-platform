-- [#980] shop-admin '상담 기록' 메뉴 등록
-- 실행 환경: shop DB (dev → prod) 직접 실행, shop-api 배포 후
-- 권한: SUPER_ADMIN, PARTNER_ADMIN, BRAND_ADMIN
-- 정렬: '고객 관리' 바로 뒤(없으면 주문 관리 뒤). 같은 순서 값이 겹치면 메뉴 관리 화면에서 조정
-- 재실행 안전: url 이 없을 때만 추가

INSERT INTO shop_menus (name, url, icon, sort_order, parent_id)
SELECT '상담 기록', '/conversations', 'conversations',
       COALESCE((SELECT MIN(p.sort_order) FROM shop_menus p WHERE p.url = '/customers'),
                (SELECT MIN(p.sort_order) FROM shop_menus p WHERE p.url = '/orders'), 2) + 1, NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM shop_menus WHERE url = '/conversations');

INSERT INTO shop_menu_roles (menu_id, role)
SELECT m.id, r.role
FROM shop_menus m
JOIN (SELECT 'SUPER_ADMIN' AS role UNION ALL SELECT 'PARTNER_ADMIN' UNION ALL SELECT 'BRAND_ADMIN') r
WHERE m.url = '/conversations'
  AND NOT EXISTS (
    SELECT 1 FROM shop_menu_roles mr WHERE mr.menu_id = m.id AND mr.role = r.role
  );
