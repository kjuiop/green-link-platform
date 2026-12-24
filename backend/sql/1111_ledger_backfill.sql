-- #1111 장부(shop_ledger_entries) 기존 주문 첫 기록 백필
-- 실행 환경: shop DB — dev: 머지·배포 후(테이블이 ddl-auto 로 생긴 뒤), 운영: 배포 후
-- 재실행 안전: 주문·종류별로 이미 장부 줄이 있으면 건너뛴다(NOT EXISTS)
-- 규칙(OrderLedger 와 같음):
--   매출 = 결제 대기·기한 지남·고객 주문 취소가 아니면 판매 합계(total_amount). 일시 = 결제 시각(AI flower) 또는 접수 시각
--   원가 = 발주 완료(ORDERED)이고 온우림 거절·취소가 아니면 줄 발주가 합(onurim_price × 수량). 일시 = 결제 시각 또는 접수 시각
-- 이미 취소·거절된 주문은 지금 금액이 0 이라 줄을 만들지 않는다(과거 매출·원가 이력은 남기지 않음)
-- 백필 뒤 처음 저장되는 주문은 그때 차액만 더해진다(예: 이후 취소하면 그 달에 −매출)

INSERT INTO shop_ledger_entries (brand_id, company_id, order_id, customer_id, kind, amount, reason, occurred_at)
SELECT o.brand_id, o.company_id, o.id, o.customer_id, 'SALE', o.total_amount, 'RECOGNIZED',
       COALESCE(o.paid_at, o.created_at)
FROM shop_orders o
WHERE o.status NOT IN ('PAYMENT_PENDING', 'EXPIRED')
  AND o.order_status <> 'CANCELLED'
  AND o.total_amount <> 0
  AND NOT EXISTS (SELECT 1 FROM shop_ledger_entries e WHERE e.order_id = o.id AND e.kind = 'SALE');

INSERT INTO shop_ledger_entries (brand_id, company_id, order_id, customer_id, kind, amount, reason, occurred_at)
SELECT o.brand_id, o.company_id, o.id, o.customer_id, 'COST', c.cost, 'DISPATCHED', COALESCE(o.paid_at, o.created_at)
FROM shop_orders o
JOIN (SELECT order_id, SUM(COALESCE(onurim_price, 0) * quantity) AS cost
      FROM shop_order_items GROUP BY order_id) c ON c.order_id = o.id
WHERE o.status = 'ORDERED'
  AND (o.onurim_status IS NULL OR o.onurim_status NOT IN ('REJECTED', 'CANCELLED'))
  AND c.cost <> 0
  AND NOT EXISTS (SELECT 1 FROM shop_ledger_entries e WHERE e.order_id = o.id AND e.kind = 'COST');

-- 확인: 주문별 장부 합계
-- SELECT order_id, kind, SUM(amount) FROM shop_ledger_entries GROUP BY order_id, kind ORDER BY order_id;
