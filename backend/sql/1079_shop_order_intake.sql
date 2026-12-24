-- #1079 shop-admin 직원 주문 접수 — 주문 모델 확장
-- 실행 환경: shop DB (dev, prod). 반드시 #1079 배포 "후"에 1회 실행 (새 컬럼은 배포 때 ddl-auto 가 만든다)
-- 재실행 안전: MODIFY 는 같은 정의로 다시 해도 그대로, UPDATE 는 조건이 이미 바뀐 행을 다시 건드리지 않는다
-- 실행 전 확인: 아래 컬럼 타입이 dev 기준(bigint / varchar(100) / datetime(6))과 같은지
--   SELECT table_name, column_name, column_type, is_nullable FROM information_schema.columns
--   WHERE table_schema = DATABASE()
--     AND ((table_name = 'shop_orders' AND column_name = 'expires_at')
--       OR (table_name = 'shop_order_items' AND column_name IN
--           ('sale_setting_id', 'onurim_product_id', 'vendor_company_id', 'vendor_name', 'onurim_price')));

-- 1) NOT NULL 풀기 — ddl-auto update 는 기존 컬럼의 NOT NULL 을 풀지 못한다
--    직접 입력 상품: 판매 설정·온우림 상품·수주사·참고 발주가 없음 / 직원 접수 주문: 결제 기한 없음
ALTER TABLE shop_order_items
    MODIFY sale_setting_id   BIGINT       NULL,
    MODIFY onurim_product_id BIGINT       NULL,
    MODIFY vendor_company_id BIGINT       NULL,
    MODIFY vendor_name       VARCHAR(100) NULL,
    MODIFY onurim_price      BIGINT       NULL;

ALTER TABLE shop_orders
    MODIFY expires_at DATETIME(6) NULL;

-- 2) 기존 주문 백필 (channel = AI_FLOWER, order_status = RECEIVED 는 컬럼 기본값으로 이미 채워짐)
-- 결제 기한이 지나 만료된 주문 → 고객 주문 취소
UPDATE shop_orders SET order_status = 'CANCELLED'
WHERE status = 'EXPIRED' AND order_status = 'RECEIVED';

-- 온우림 배송완료 주문 → 고객 주문 완료
UPDATE shop_orders SET order_status = 'COMPLETED'
WHERE onurim_status = 'DELIVERED' AND order_status = 'RECEIVED';

-- 기존 주문은 이미 운영자가 본 것으로(미확인 목록에 한꺼번에 올라오지 않게)
UPDATE shop_orders SET checked_at = created_at
WHERE checked_at IS NULL AND channel = 'AI_FLOWER';

-- 3) 확인
SELECT channel, status, order_status, COUNT(*) AS cnt, SUM(checked_at IS NULL) AS unchecked
FROM shop_orders GROUP BY channel, status, order_status;
