-- #1138 shop 고객 구분·결제조건 정리
-- 실행 환경: dev → prod (shop DB). 각 환경 배포 후 실행.
-- 재실행 안전: 조건에 맞는 행만 바꾸므로 여러 번 실행해도 결과가 같다.
-- 주문(shop_orders.payment_terms)은 과거 기록이라 바꾸지 않는다 — 즉시결제·기타는 화면에 "(이전)" 으로 표시된다.

-- 1) 화원 고객 → 기업
UPDATE shop_customers SET segment = 'BUSINESS' WHERE segment = 'FLORIST';

-- 2) 고객 기본 결제조건 중 이전 값(즉시결제·기타)은 비운다. 계좌이체(TRANSFER)·월말(MONTHLY)은 이름이 같아 그대로 쓴다.
UPDATE shop_customers SET payment_terms = NULL WHERE payment_terms IN ('IMMEDIATE', 'OTHER');

-- 확인: 0 이면 완료
SELECT COUNT(*) AS remaining
FROM shop_customers
WHERE segment = 'FLORIST' OR payment_terms IN ('IMMEDIATE', 'OTHER');
