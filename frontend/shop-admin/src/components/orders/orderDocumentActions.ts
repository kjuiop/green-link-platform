/**
 * 주문 상세 '출력' 영역의 아직 연동 전 버튼(#1190).
 * 지금은 안내 문구만 돌려준다 — 서버 호출·주문 상태 변경·거래 기록 생성·카드 정보 입력/저장 없음.
 * 계산서(바로빌)·카드 결제(PG)를 연동할 때 이 파일의 해당 함수만 바꾼다.
 */
export type OrderDocumentContext = { brandId: number; orderId: number }

export type OrderDocumentActionResult = { message: string }

/** [계산서발행] */
export async function requestTaxInvoice(ctx: OrderDocumentContext): Promise<OrderDocumentActionResult> {
  void ctx
  return { message: '계산서 발행은 추후 연결 예정이에요.' }
}

/** [카드결제] */
export async function requestCardPayment(ctx: OrderDocumentContext): Promise<OrderDocumentActionResult> {
  void ctx
  return { message: '카드 결제는 추후 연결 예정이에요.' }
}
