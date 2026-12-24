-- #1076 수주사 변경으로 발주대기로 돌아간 주문에 남은 이전 수락 시각 정리
-- 실행 환경: dev, prod (온우림 DB) — #1076 배포 후 1회
-- 재실행 안전: accepted_at 이 남아 있는 발주대기·수주거절 주문만 바꾼다 (두 번째 실행은 0건)

-- 1) 대상 건수 확인
SELECT COUNT(*) AS cnt
FROM orders
WHERE status IN ('PENDING', 'REJECTED')
  AND accepted_at IS NOT NULL;

-- 2) 정리
UPDATE orders
SET accepted_at = NULL
WHERE status IN ('PENDING', 'REJECTED')
  AND accepted_at IS NOT NULL;
