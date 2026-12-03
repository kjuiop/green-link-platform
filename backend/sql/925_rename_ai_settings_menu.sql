-- #925 shop 메뉴 "쇼핑몰 설정"(/shop-settings)을 "AI 설정"(/ai-settings)으로 변경
-- 실행 환경: shop DB (dev, prod 각각). 프로덕션은 shop-admin 배포(/ai-settings 페이지) 이후 실행.
-- 재실행 안전: url 이 '/shop-settings' 인 행만 갱신하므로 두 번 실행해도 결과가 같다.
-- 실행 전 확인: SELECT id, name, url FROM shop_menus WHERE url IN ('/shop-settings', '/ai-settings');
-- 참고: 이 SQL 을 실행하기 전에도 /shop-settings 는 /ai-settings 로 리다이렉트된다.

UPDATE shop_menus
   SET name = 'AI 설정',
       url  = '/ai-settings'
 WHERE url = '/shop-settings'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM shop_menus WHERE url = '/ai-settings') t);
