-- [#902] shop-admin '온우림 상품 관리' 메뉴 등록
-- 실행 환경: shop DB (dev / prod) 직접 실행
-- 권한: SUPER_ADMIN, PARTNER_ADMIN
-- 정렬: '상품 관리' 바로 뒤. 같은 순서 값이 겹치면 메뉴 관리 화면에서 조정

INSERT INTO shop_menus (name, url, icon, sort_order, parent_id)
SELECT '온우림 상품 관리', '/onurim-products', 'onurim-products',
       COALESCE((SELECT MIN(p.sort_order) FROM shop_menus p WHERE p.url = '/products'), 3) + 1, NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM shop_menus WHERE url = '/onurim-products');

INSERT INTO shop_menu_roles (menu_id, role)
SELECT m.id, r.role
FROM shop_menus m
JOIN (SELECT 'SUPER_ADMIN' AS role UNION ALL SELECT 'PARTNER_ADMIN') r
WHERE m.url = '/onurim-products'
  AND NOT EXISTS (
    SELECT 1 FROM shop_menu_roles mr WHERE mr.menu_id = m.id AND mr.role = r.role
  );
