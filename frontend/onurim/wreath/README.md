# onurim-wreath

온우림 경조사 화환 주문 앱 (고객용, 모바일 우선). 온우림 전용 커스텀 앱이라 다른 앱과 코드를 공유하지 않는다.

부고·청첩 읽기, 지역 목록, 꽃집·상품, 주문 저장·조회는 **shop-api에 연결**되어 있고, 결제·로그인·포인트는 아직 Mock이다. 결제·Vercel 연결은 아직 없다.

## 환경 변수 (`.env.local`)

| 이름 | 설명 |
|---|---|
| `API_URL` | shop-api 주소 (기본 `http://localhost:8082`). 브라우저는 같은 오리진 `/api/shop/...`만 부르고 `src/app/api/[...proxy]/route.ts`가 넘긴다. 허용 목록(`ALLOWED_ROUTES`)에 있는 경로만 통과하므로 새 API를 쓰면 거기에 추가한다 |
| `SHOP_PROXY_SECRET` | shop-api `shop.proxy.secret`과 같은 값. 실제 사용자 IP를 읽기 한도에 쓰게 한다. 비면 모든 사용자가 서버 IP 하나의 한도(시간당 60회)를 나눠 쓴다 |
| `SITE_ENV` | `production`/`development`. 비면 Vercel 빌드 브랜치로 정한다(`develop` → development, 그 외 → production) |
| `SITE_URL` | canonical·sitemap·OG 절대 주소. 비면 운영 `https://ai-flower.onurim.com`, dev `https://dev-ai-flower.onurim.com` |

읽기는 shop 브랜드 `ai-flower`(`src/lib/brand.ts`)의 회사에 AI 키가 설정되어 있어야 문구를 읽는다. 지원 사이트의 링크는 키 없이도 읽힌다.

## 검색 노출 (`src/lib/site.ts`)

- 루트는 기본 `noindex`. 색인할 페이지만 `pageMetadata(path, title, description)` 로 연다(title·description·canonical·OG). 새 화면은 자동으로 검색 제외
- 색인 페이지 목록 `INDEXABLE_PAGES` 가 sitemap 이 된다. 페이지를 열 때 둘 다 맞춘다
- dev 는 `robots.txt` 전체 차단 + 모든 페이지 noindex, sitemap 은 비어 있다
- 지역×행사 페이지: `/seoul`(구 목록), `/seoul/{구}/geunjo`·`/chukha` (`src/lib/seo/regionPages.ts` 표, 1단계 서울 25개 구).
  서버가 shop-api `vendors` 를 바로 읽어(`src/lib/server/catalog.ts`) 실제 상품·최저가를 보여 주고 1시간마다 다시 만든다(ISR).
  상품이 없는 지역은 noindex·sitemap 제외. [꽃집 보기]는 `/region?kind=&sido=&sigungu=` 로 미리 채워 연다.
  구조화 데이터: BreadcrumbList·FAQPage·ItemList(Product+Offer). FAQ 는 화면에 보이는 내용과 같아야 한다. 근거 없는 약속(당일배송·마감 시각)은 쓰지 않는다
- OG 이미지 `src/app/opengraph-image.tsx`(1200×630). 기본 글꼴에 한글이 없어 로고·영문 이름만 그린다
- 구조화 데이터: 루트 레이아웃의 Organization·WebSite(JSON-LD). 사업자 명의·연락처는 결정 전이라 넣지 않았다

## 실행

```bash
npm install
npm run dev   # http://localhost:3003
npm run lint && npx tsc --noEmit && npm run build
```

## 화면 흐름

```
/ (링크·문자·캡처 이미지) ─ 읽기 ─▶ /chat (못 읽은 항목만 대화로 확인) ─▶ /vendors (꽃집·상품 선택) ─▶ /order ─▶ /done/[orderNo]
        ├─ 직접 입력 ─────────────▶ /confirm (한 번에 입력하는 폼) ─▶ /vendors
        └─ 지역으로 찾기 ─▶ /region ─────────────────────────────▶ /vendors
/chat → "한 번에 직접 입력할래요" → /confirm
/lookup  주문번호 + 휴대폰으로 비회원 주문 조회
/ask     홈 입력창의 주문 문의·[주문한 화환 확인] 버튼("화환 언제 와요?", 주문번호) → 대화로 진행 상태 답변
```

대화 흐름: 읽은 값마다 원문(근거)을 보여 주고, 못 읽은 항목(장소 → 지역 → 일시 → 성함 순)만 질문한다.
**근조는 발인·조문 일시를 묻지 않는다**(`slotsFor`). 주문서 배송 일시를 가장 빠른 시간(지금+3시간, 10분 올림)으로 채우고, 부고에서 읽은 일정은 안내 문구에만 쓴다.
일정 후보가 둘 이상이면 확정하지 않고 고르게 하며(버튼 `발인 12/30(수) 08:00`, 후보가 하나뿐이면 shop-api 가 읽은 일정으로 채운다), 마지막에 요약 카드에서 항목별로 수정한 뒤 꽃집으로 넘어간다.
질문 순서는 `src/lib/conversation.ts`의 규칙이 정하고, 서버(나중에 LLM)는 읽기와 문장 답변 해석만 맡는다.

## 읽기 (`readEvent` → shop-api `POST /api/shop/brands/ai-flower/ai/read-event`)

| 입력 | 처리 |
|---|---|
| 부고·청첩 문구 | AI가 읽는다 |
| 지원 사이트 링크 (e-baro 부고, salondeletter·bojagicard 청첩) | 서버가 페이지를 받아 사이트 전용 규칙으로 읽는다 (AI 호출 없음) |
| 그 외 사이트 링크 | 서버가 페이지 글을 추려 AI가 읽는다. JS로만 그리는 페이지는 일부만 읽힐 수 있다 |
| 링크를 못 읽음 (`failureReason=LINK_UNREADABLE`) | 홈에서 "문구를 붙여넣거나 직접 입력" 안내 |
| 부고·청첩과 무관한 글 (`failureReason=NOT_EVENT`, AI 미호출) | 홈에서 "문구·링크를 붙여넣거나 직접 입력" 안내 |
| 캡처 이미지 (+문구) | 브라우저에서 긴 변 1568px JPEG 로 줄여 `read-event-image` 로 보낸다. AI가 글자를 옮겨 적고 읽는다(`source=IMAGE`). 같은 캡처는 재사용, 이미지는 저장 안 함. 행사가 아니면 `NOT_EVENT`, HEIC 등 못 여는 형식은 홈에서 안내 |
| 한도 초과(429)·AI 미설정·오류(503) | 홈에서 다시 시도·직접 입력 안내 |

응답 → 화면 데이터 변환은 `src/lib/api/readEventMapper.ts`. 주소의 첫 두 토큰이 지역 목록에 있으면 시도·시군구를 채우고, 없으면 대화에서 지역을 묻는다.

## 장소 검색 (`searchPlaces` → shop-api `POST /api/shop/brands/ai-flower/places/search`)

장소 이름만 있고 주소가 없으면(예: `신도림 라마다호텔 예식장`) 지역 질문에서 카카오 로컬 검색 후보를 최대 3곳 보여 준다.
고르면 주소·시도·시군구가 채워지고, 목록에 없으면 함께 보이는 지역 선택으로 고른다. 주소를 추측하지 않고 검색 결과 + 고객 선택으로만 채운다.

- 카카오 REST API 키는 shop-admin **설정 > 사이트 설정**(슈퍼관리자)에서 넣는다(shop DB 에 암호화 보관, 1분 안에 반영). 비어 있거나 카카오 장애·한도 초과면 후보 없이 지역 선택만 보인다
- 같은 검색어는 shop-api가 24시간 재사용, IP당 시간당 300회
- 행사 종류를 못 읽었으면 shop-api가 장소 이름으로 추정한다: 예식장·웨딩·컨벤션·채플 → 결혼식, 장례식장·장례문화원·추모관 → 장례

## 문장 답변 해석 (`interpretAnswer`·`interpretPreference` → 규칙 실패 시만 shop-api `POST /api/shop/brands/ai-flower/ai/interpret`)

| 답변 | 먼저 (AI 호출 없음) | 규칙이 못 읽으면 |
|---|---|---|
| 일시 | `src/lib/naturalDate.ts` 예) `내일 오후 3시`, `12월 6일 낮 12시 30분`, `다음주 토요일 낮 12시` | AI(`SCHEDULE`)에 행사 종류·알려진 일정(입관·발인)과 함께 보낸다. 시각이 불분명하면 비워 되묻는다 |
| 업체 고르기 | `src/lib/preferenceParser.ts` 예) `더 싼 곳`, `쌀화환으로`, `5만원 이하` | AI(`PREFERENCE`)가 우선순위·예산·종류·다른 업체·선택·처음부터로 바꾼다. 지역 바꾸기는 규칙으로만 |

대화 기록은 보내지 않고 한 문장(300자 이내)만 보낸다. AI 키 없음·장애·한도·네트워크 오류는 규칙 결과 그대로 → 지금처럼 되묻기·안내.
응답 → 화면 값 변환은 `src/lib/api/interpretMapper.ts` (응답 `budget: null` 은 "언급 없음"이라 기존 예산을 지우지 않는다).

## AI 호출 한도

| 한도 | 세는 것 | 값 |
|---|---|---|
| 사용자별 (비로그인은 브라우저 쿠키 `wf_sid`) | AI 를 실제로 부른 경우만 (읽기 + 해석 합산). 사이트 파서·양식 문구 규칙·무관한 글 거르기·결과 재사용은 세지 않음 | 시간당 100회, 주문 접수 성공 시 초기화 |
| IP별 | 모든 요청 | 읽기 300회 · 해석 600회 / 시간 |

- `wf_sid` 는 프록시(`src/app/api/[...proxy]/route.ts`)가 발급한다. 무작위 uuid + `SHOP_PROXY_SECRET` 서명, httpOnly, 30일. 개인정보 없음
- 프록시는 검증한 uuid 만 `X-Shop-Client-Session` 으로 넘긴다(브라우저가 보낸 같은 헤더는 지움). `SHOP_PROXY_SECRET` 이 없으면 쿠키를 발급하지 않고 IP 한도만 적용
- 한도를 넘으면 읽기는 규칙·파서로 읽은 일부를, 그것도 없으면 429(홈의 다시 시도 안내). 채팅 해석은 되묻기
- 고객 로그인이 생기면 회원 기준(`member:{id}`)으로 센다(shop-api `ClientIpResolver.userKey`)

## 홈 '자주 쓰는 말'·데모 예시

- 버튼(근조·결혼·개업 축하)은 문장을 읽지 않고 행사 종류를 정한 빈 행사(`kindPreset`)로 `/chat` 을 연다 — 종류를 다시 묻지 않고 장소부터
- [주문한 화환 확인] → `/ask`. 버튼 선택은 대화 기록 HOME 에 `[버튼] …` 으로 남긴다
- 데모 예시(가짜 부고·청첩)는 `localhost`·`dev-`·`dev.` 호스트에서만 보인다(`lib/demo.ts`, 서버 렌더는 숨김)

## 주문 문의 (`/ask`, AI 호출 없음)

- 홈 입력창: 링크 없는 120자 이하 문장에 주문번호가 있거나, 문의 말(주문한·배송·도착·언제 와·어떻게 됐 등)이 있고
  행사 말(부고·발인·결혼·예식 등)이 없으면 읽기 없이 `/ask`. 애매하면 읽기 결과가 `NOT_EVENT` 일 때만 넘긴다(`lib/orderInquiry.ts`)
- 이 기기 주문(보내는 분 휴대폰이 저장된 S- 주문) 1건이면 바로, 여러 건이면 최근 3건 중 고르기, 없으면 주문번호 → 휴대폰을 묻는다
- 조회는 `lib/orderProgress.ts`(주문 조회 API, IP당 시간당 30회라 결과를 10분간 sessionStorage 에 저장 — 내 주문 목록과 공유)
- 대화 기록 단계는 `HOME`

## 대화 기록 (shop-api `shop_conversation_logs`, 기한 없이 보관)

고객 대응·규칙 개선용. 관리 화면은 아직 없고 DB 로 본다.

| 기록 | 누가 남기나 | 내용 |
|---|---|---|
| 붙여넣기 읽기(`READ_EVENT`), 문장 해석(`INTERPRET`) | shop-api 가 직접 | 고객 원문 + 응답 JSON 또는 실패 코드 |
| 행사 확인·꽃집 추천 화면 메시지(`MESSAGE`) | wreath `src/lib/conversationLog.ts` | 질문·답변·되묻기·추천 문구(근거·다른 선택지 포함) |
| 개인정보 안내 확인(`NOTICE_ACK`) | wreath | 채팅의 [확인했어요] 또는 안내를 보지 않고 주문서에서 주문하기를 누른 시각(= 확인 일시), 내용은 `[버전] 안내 문구` (`src/lib/privacyNotice.ts`) |

- 대화 ID 는 탭마다 하나(`sessionStorage` `wreath.conversation.v1`), 모든 요청에 `X-Wreath-Conversation` 헤더로 보낸다. "새 주문"에서 새로 만든다
- 휴대폰 번호는 원본 그대로 저장(주문에도 원본 저장). IP 는 저장하지 않는다. 프록시를 거친 요청(`wf_sid` 쿠키)만 저장
- 채팅은 로그인 질문 다음, 보내는 분 성함 전에 개인정보 안내 + [확인했어요]를 한 번 보여 준다(같은 주문에서는 다시 묻지 않고, 새 주문이면 다시)
- 저장 실패는 화면에 영향 없음(응답을 기다리지 않음)
- 조회 예: `SELECT stage, role, kind, content, detail FROM shop_conversation_logs WHERE conversation_id = ? ORDER BY id;`

주문은 브라우저 `sessionStorage`에만 저장되므로 같은 탭에서만 조회된다.

## 실제 API로 바꾸기

화면은 `src/lib/api/wreathApi.ts`의 함수만 호출한다. 함수 본문을 `fetch`로 교체하면 화면 수정 없이 연동된다(`readEvent`가 첫 사례).
타입은 `src/types/wreath.ts` 한 곳에 있다. Mock 데이터는 `src/mocks/`.

### 주문 (shop-api, 결제 연동 전)
- `POST /api/shop/brands/{slug}/orders`: 결제 대기로 저장되고 30분 뒤 만료된다. 토스 결제·온우림 발주는 후속 작업이라 **꽃집에는 아직 전달되지 않는다**
- 주문서: 배송(장소 이름, 주소 필수, 상세, 일시 필수 — 행사 일시 기본) → 받는 분(이름 필수, 휴대폰 선택) → 리본 → 보내는 분(이름·휴대폰 필수)
- 받는 분 기본값: 근조 상주(없으면 `유족`), 결혼 혼주(없으면 신랑·신부)
- 배송 완료 사진은 보내는 분(주문자) 휴대폰으로, 받는 분 휴대폰을 적으면 받는 분에게도
- 주문이 저장되면 서버가 대화 기록에 `ORDER` 한 줄을 남기고 `order_no` 로 대화와 주문을 잇는다
- 완료 화면·"내 주문"은 브라우저 사본을 쓴다(로그인 연동 때 서버 조회로 바꾼다)

### 지역·꽃집 (shop-api)
- `GET /api/shop/brands/{slug}/regions`: 판매 상품이 있는 꽃집의 배송 지역만 온다. 꽃집이 시도 전체를 배송하면 그 시도의 시군구를
  `src/lib/regionTable.ts`(전국 표, 온우림 지역 목록과 같음)에서 모두 채운다. 세종은 시군구 `세종시` 하나
- `GET /api/shop/brands/{slug}/vendors?sido=&sigungu=`: 그 지역 꽃집과 노출 상품. 화환 종류(근조·축하·쌀화환·꽃)만 쓴다
- 꽃집·상품은 온우림 상품을 shop 이 10분마다 동기화한 것이고, **shop-admin 에서 판매가를 정하고 노출한 상품만** 나온다
- 추천할 곳이 없으면 "골라봤어요" 없이 이유부터: 이 종류 상품이 지역에 없으면 같은 지역의 다른 종류 꽃집 수와 지역 바꾸기를 안내(`emptyText`)
- 꽃집 배송 기록(정시율·수락 시간·정확도·최소 주문 시간)·배송 사진·전화번호는 아직 없다. 없으면 배지·사진·촉박 경고를 숨기고,
  추천은 가격·종류·예산으로만 한다(정시 배송 등을 요청하면 "아직 기록이 없어 가격 기준으로 골랐어요")

| 함수 | 용도 |
|---|---|
| `readEvent` | 링크·문자 → 행사 정보 + 읽기 상태(READ/PARTIAL/FAILED) — **연동됨** |
| `interpretAnswer` | 일시 문장 답변 → `YYYY-MM-DDTHH:mm` (해석 불가면 null) — 규칙 실패 시 **연동됨** |
| `interpretPreference` | 업체 고르기 문장 → 선호 조건 — 규칙 실패 시 **연동됨** |
| `listVendors` | 지역별 꽃집·상품(판매가) — **연동됨** |
| `createOrder` | 주문 저장(shop, 결제 대기) — **연동됨** |
| `lookupOrder` | 주문번호 + 주문자 휴대폰 조회 — **연동됨** |
| `loadRegions` | 주문 가능한 시도·시군구 목록 — **연동됨** |
