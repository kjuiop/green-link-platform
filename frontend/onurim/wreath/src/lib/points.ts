/** 적립률: 주문금액의 5% (shop 포인트 정책, 유효기간 없음) */
export const POINT_RATE = 0.05

export function calcPoints(amount: number): number {
  return Math.floor(amount * POINT_RATE)
}
