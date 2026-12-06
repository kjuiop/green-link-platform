-- #1017 관엽 기본상품 크기 분류 초기 지정
--
-- 실행 환경: 운영(prod). dev 에는 관엽 기본상품이 없어 실행할 것이 없다.
-- 실행 시점: #1017 배포 후 (base_products.size_class 컬럼은 ddl-auto 로 배포 때 생긴다)
-- 재실행: 안전. UPDATE 는 size_class 가 비어 있는 행만 바꾸므로 화면에서 지정한 값을 덮지 않는다.
--
-- 규칙: 상품 이름의 규격이 한 분류 안에 "완전히" 들어갈 때만 자동 지정한다.
--   탁상용(이름에 '탁상') → TABLETOP
--   30~50 → TABLETOP, 60~90 → SMALL, 100~130 → MEDIUM, 150~170 → LARGE, 180 이상 → XLARGE
--   예) (150~160CM) → LARGE, (70~100CM)·(170~190CM) 처럼 두 분류에 걸치면 비워 둔다 → 기본상품관리에서 직접 지정
-- MySQL 8 (REGEXP_SUBSTR) 필요.


-- ─────────────────────────────────────────────────────────────
-- 1) 확인: 관엽 기본상품과 자동 지정될 분류 (suggested 가 NULL 이면 수동 지정 대상)
-- ─────────────────────────────────────────────────────────────
SELECT s.id, s.name, s.size_class AS current_size,
       CASE
         WHEN s.name LIKE '%탁상%' THEN 'TABLETOP'
         WHEN s.over_cm >= 180 THEN 'XLARGE'
         WHEN s.lo IS NULL THEN NULL
         WHEN s.lo >= 30  AND s.hi <= 50  THEN 'TABLETOP'
         WHEN s.lo >= 60  AND s.hi <= 90  THEN 'SMALL'
         WHEN s.lo >= 100 AND s.hi <= 130 THEN 'MEDIUM'
         WHEN s.lo >= 150 AND s.hi <= 170 THEN 'LARGE'
         WHEN s.lo >= 180 THEN 'XLARGE'
       END AS suggested,
       (SELECT COUNT(*) FROM products p WHERE p.base_product_id = s.id AND p.is_deleted = 0) AS vendor_copies
FROM (
  SELECT r.id, r.name, r.size_class,
         CAST(SUBSTRING_INDEX(r.rng, '~', 1) AS UNSIGNED)  AS lo,
         CAST(SUBSTRING_INDEX(r.rng, '~', -1) AS UNSIGNED) AS hi,
         CAST(REGEXP_SUBSTR(r.over_txt, '[0-9]+') AS UNSIGNED) AS over_cm
  FROM (
    SELECT b.id, b.name, b.size_class,
           REPLACE(REGEXP_SUBSTR(UPPER(b.name), '[0-9]+ *~ *[0-9]+'), ' ', '') AS rng,
           REGEXP_SUBSTR(UPPER(b.name), '[0-9]+ *CM *이상')                  AS over_txt
    FROM base_products b
    WHERE b.category = 'INDOOR' AND b.is_deleted = 0
  ) r
) s
ORDER BY suggested IS NULL, suggested, s.name;


-- ─────────────────────────────────────────────────────────────
-- 2) 마이그레이션: 규격이 정확히 맞는 관엽만 분류 지정 (비어 있는 행만)
-- ─────────────────────────────────────────────────────────────
UPDATE base_products b
JOIN (
  SELECT s.id,
         CASE
           WHEN s.name LIKE '%탁상%' THEN 'TABLETOP'
           WHEN s.over_cm >= 180 THEN 'XLARGE'
           WHEN s.lo IS NULL THEN NULL
           WHEN s.lo >= 30  AND s.hi <= 50  THEN 'TABLETOP'
           WHEN s.lo >= 60  AND s.hi <= 90  THEN 'SMALL'
           WHEN s.lo >= 100 AND s.hi <= 130 THEN 'MEDIUM'
           WHEN s.lo >= 150 AND s.hi <= 170 THEN 'LARGE'
           WHEN s.lo >= 180 THEN 'XLARGE'
         END AS suggested
  FROM (
    SELECT r.id, r.name,
           CAST(SUBSTRING_INDEX(r.rng, '~', 1) AS UNSIGNED)  AS lo,
           CAST(SUBSTRING_INDEX(r.rng, '~', -1) AS UNSIGNED) AS hi,
           CAST(REGEXP_SUBSTR(r.over_txt, '[0-9]+') AS UNSIGNED) AS over_cm
    FROM (
      SELECT x.id, x.name,
             REPLACE(REGEXP_SUBSTR(UPPER(x.name), '[0-9]+ *~ *[0-9]+'), ' ', '') AS rng,
             REGEXP_SUBSTR(UPPER(x.name), '[0-9]+ *CM *이상')                  AS over_txt
      FROM base_products x
      WHERE x.category = 'INDOOR' AND x.is_deleted = 0 AND x.size_class IS NULL
    ) r
  ) s
) m ON m.id = b.id
SET b.size_class = m.suggested
WHERE m.suggested IS NOT NULL AND b.size_class IS NULL;


-- ─────────────────────────────────────────────────────────────
-- 3) 실행 후 확인: 분류별 건수, 남은 미분류(기본상품관리에서 직접 지정)
-- ─────────────────────────────────────────────────────────────
SELECT COALESCE(size_class, '미분류') AS size_class, COUNT(*) AS cnt
FROM base_products
WHERE category = 'INDOOR' AND is_deleted = 0
GROUP BY size_class
ORDER BY FIELD(size_class, 'TABLETOP', 'SMALL', 'MEDIUM', 'LARGE', 'XLARGE'), size_class;

SELECT id, name
FROM base_products
WHERE category = 'INDOOR' AND is_deleted = 0 AND size_class IS NULL
ORDER BY name;
