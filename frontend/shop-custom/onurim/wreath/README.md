# onurim-wreath

온우림 경조사 화환 주문 앱 (고객용, 모바일 우선). 온우림 전용 커스텀 앱이라 다른 앱과 코드를 공유하지 않는다.

현재는 **Mock 데이터만** 사용한다. 백엔드·결제·Vercel 연결은 아직 없다.

## 실행

```bash
npm install
npm run dev   # http://localhost:3003
npm run lint && npx tsc --noEmit && npm run build
```

## 화면 흐름

```
/ (링크·문자 붙여넣기) ─ 파싱 ─▶ /confirm (행사 확인·수정) ─▶ /vendors (꽃집·상품 선택) ─▶ /order ─▶ /done/[orderNo]
        ├─ 직접 입력 ───────────▶ /confirm
        └─ 지역으로 찾기 ─▶ /region ─────────────────────────▶ /vendors
/lookup  주문번호 + 휴대폰으로 비회원 주문 조회
```

## Mock 동작 (데모)

붙여넣은 텍스트의 키워드로 결과가 정해진다.

| 입력에 포함된 단어 | 결과 |
|---|---|
| `일부` | 일부 항목만 읽힘 (빈 항목은 노란색으로 표시) |
| `부고` `장례` `빈소` `발인` | 근조 행사 |
| `청첩` `결혼` `예식` `웨딩` | 결혼 행사 |
| 그 외 | 파싱 실패 → 직접 입력·지역 선택으로 안내 |

주문은 브라우저 `sessionStorage`에만 저장되므로 같은 탭에서만 조회된다.

## 실제 API로 바꾸기

화면은 `src/lib/api/wreathApi.ts`의 함수만 호출한다. 함수 본문을 `fetch`로 교체하면 화면 수정 없이 연동된다.
타입은 `src/types/wreath.ts` 한 곳에 있다. Mock 데이터는 `src/mocks/`.

| 함수 | 용도 |
|---|---|
| `parseEventText` | 링크·문자 → 행사 정보 |
| `listVendors` | 지역별 수주 꽃집·상품 |
| `createOrder` | 비회원 주문 접수 |
| `lookupOrder` | 주문번호 + 휴대폰 조회 |
| `getRegionOptions` | 시도·시군구 목록 |
