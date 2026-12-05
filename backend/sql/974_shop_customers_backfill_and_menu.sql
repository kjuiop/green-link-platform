-- [#974] shop 고객 관리 — 기존 주문으로 비회원 고객 만들기 + 주문 연결 + '고객 관리' 메뉴 등록
-- 실행 환경: shop DB (dev → prod 순서) 직접 실행
-- 실행 시점: shop-api 배포 "후" (shop_customers 테이블·shop_orders.customer_id 컬럼은 ddl-auto 로 생성됨)
-- 재실행 안전: 고객은 (brand_id, phone) 가 없을 때만, 주문은 customer_id IS NULL 만, 메뉴는 url 이 없을 때만 추가

-- 1. 기존 주문의 (브랜드, 보내는 분 휴대폰) 마다 비회원 고객
--    이름 = 가장 최근 주문의 보내는 분 이름, created_at = 첫 주문, last_order_at = 최근 주문
INSERT INTO shop_customers (brand_id, company_id, phone, name, type, created_at, last_order_at)
SELECT g.brand_id,
       (SELECT o2.company_id FROM shop_orders o2
         WHERE o2.brand_id = g.brand_id AND o2.orderer_phone = g.orderer_phone
         ORDER BY o2.created_at DESC, o2.id DESC LIMIT 1),
       g.orderer_phone,
       (SELECT o3.orderer_name FROM shop_orders o3
         WHERE o3.brand_id = g.brand_id AND o3.orderer_phone = g.orderer_phone
         ORDER BY o3.created_at DESC, o3.id DESC LIMIT 1),
       'GUEST', g.first_at, g.last_at
FROM (SELECT brand_id, orderer_phone, MIN(created_at) AS first_at, MAX(created_at) AS last_at
        FROM shop_orders GROUP BY brand_id, orderer_phone) g
WHERE NOT EXISTS (
    SELECT 1 FROM shop_customers c WHERE c.brand_id = g.brand_id AND c.phone = g.orderer_phone
);

-- 2. 주문 ↔ 고객 연결
UPDATE shop_orders o
JOIN shop_customers c ON c.brand_id = o.brand_id AND c.phone = o.orderer_phone
SET o.customer_id = c.id
WHERE o.customer_id IS NULL;

-- 3. '고객 관리' 메뉴 (주문 관리 바로 뒤, 모든 역할)
--    순서 값이 같으면 먼저 만든 메뉴(id)가 앞이므로, 주문 관리와 같은 순서 값으로 넣어 주문 관리 바로 뒤에 오게 한다
INSERT INTO shop_menus (name, url, icon, sort_order, parent_id)
SELECT '고객 관리', '/customers', 'customers',
       COALESCE((SELECT MIN(p.sort_order) FROM shop_menus p WHERE p.url = '/orders'), 2), NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM shop_menus WHERE url = '/customers');

INSERT INTO shop_menu_roles (menu_id, role)
SELECT m.id, r.role
FROM shop_menus m
JOIN (SELECT 'SUPER_ADMIN' AS role UNION ALL SELECT 'PARTNER_ADMIN' UNION ALL SELECT 'BRAND_ADMIN') r
WHERE m.url = '/customers'
  AND NOT EXISTS (
    SELECT 1 FROM shop_menu_roles mr WHERE mr.menu_id = m.id AND mr.role = r.role
  );

-- 확인: 주문은 있는데 고객이 안 붙은 건수 → 0 이어야 함
-- SELECT COUNT(*) FROM shop_orders WHERE customer_id IS NULL;
