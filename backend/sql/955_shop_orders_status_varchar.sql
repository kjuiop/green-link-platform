-- #955 shop 주문 상태 컬럼을 VARCHAR 로 바꾼다 (shop DB, dev → prod 순서, shop-api 배포 "전"에 실행)
--
-- 왜: shop_orders.status 는 ddl-auto 로 만들어져 MySQL ENUM('EXPIRED','PAYMENT_PENDING') 일 수 있다.
--     이번에 PAID·ORDERED·ORDER_FAILED 가 추가되는데 ddl-auto(update)는 기존 컬럼 타입을 바꾸지 않아
--     그대로 배포하면 결제 완료 처리 때 "Data truncated for column 'status'" 오류가 난다.
--     엔티티도 VARCHAR(20) 으로 고정했다(columnDefinition) — 이후 상태 추가 때는 SQL 이 필요 없다.
-- 재실행: 안전 (이미 VARCHAR 여도 같은 결과). 기존 값은 그대로 유지된다.

-- 1) 지금 타입 확인 (enum(...) 이면 2 실행, varchar(20) 이면 건너뛰어도 됨)
SELECT COLUMN_TYPE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_orders' AND COLUMN_NAME = 'status';

-- 2) VARCHAR 로 변경
ALTER TABLE shop_orders MODIFY status VARCHAR(20) NOT NULL;
