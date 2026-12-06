-- #1023 상품 종류 컬럼 ENUM → VARCHAR (분재 BONSAI 추가)
--
-- 실행 환경: dev, prod 모두
-- 실행 시점: #1023 배포 전 또는 직후(분재 상품·업체 취급 종류를 저장하기 전). 기존 코드와도 호환되므로 배포 전에 미리 실행해도 된다.
-- 이유: ddl-auto 가 만든 MySQL ENUM 컬럼은 enum 에 새 값(BONSAI)이 생겨도 자동으로 바뀌지 않아 저장이 실패한다.
--       엔티티는 이제 VARCHAR 로 선언했지만 ddl-auto(update)는 기존 컬럼 타입을 바꾸지 않으므로 직접 바꾼다.
-- 재실행: 안전(이미 VARCHAR 여도 같은 정의로 다시 바꿀 뿐). 기존 값은 그대로 유지된다.

-- 1) 확인: 지금 컬럼 타입 (enum(...) 이면 아래 2 실행)
SELECT table_name, column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND column_name = 'category'
  AND table_name IN ('base_products', 'products', 'company_capabilities');

-- 2) 변경 (null 허용 여부는 지금과 같게)
ALTER TABLE base_products        MODIFY COLUMN category VARCHAR(20) NULL;
ALTER TABLE products             MODIFY COLUMN category VARCHAR(20) NULL;
ALTER TABLE company_capabilities MODIFY COLUMN category VARCHAR(30) NOT NULL;

-- 3) 실행 후 확인: 세 컬럼 모두 varchar, 종류별 건수가 실행 전과 같은지
SELECT table_name, column_type FROM information_schema.columns
WHERE table_schema = DATABASE() AND column_name = 'category'
  AND table_name IN ('base_products', 'products', 'company_capabilities');
SELECT 'products' AS t, category, COUNT(*) FROM products GROUP BY category
UNION ALL SELECT 'base_products', category, COUNT(*) FROM base_products GROUP BY category
UNION ALL SELECT 'company_capabilities', category, COUNT(*) FROM company_capabilities GROUP BY category;
