/** 고객·상품 적립률과 주문 포인트(#1207). 적립률은 % (소수 둘째 자리까지, 0~100) */
export type ProductPointPolicy = 'CUSTOMER_RATE' | 'PRODUCT_RATE' | 'EXCLUDED'

export const PRODUCT_POINT_POLICIES: { value: ProductPointPolicy; label: string }[] = [
  { value: 'CUSTOMER_RATE', label: '고객 기본 적립률 사용' },
  { value: 'PRODUCT_RATE', label: '상품별 적립률' },
  { value: 'EXCLUDED', label: '적립 제외' },
]

/** PRODUCT: 상품 적립률, EXCLUDED: 적립 제외, CUSTOMER: 고객 기본 적립률, BRAND: 브랜드 기본 적립률(#1213), NONE: 모두 미설정(0%) */
export type PointRateSource = 'PRODUCT' | 'EXCLUDED' | 'CUSTOMER' | 'BRAND' | 'NONE'

export interface PointPlanLine {
  name: string
  lineAmount: number
  /** 할인 배분 후 적립 기준 금액 */
  baseAmount: number
  rate: number
  source: PointRateSource
  points: number
}

export interface PointPlan {
  expectedPoints: number
  customerId: number | null
  lines: PointPlanLine[]
}

export interface OrderPoints {
  plan: PointPlan
  /** 지금까지 실제로 적립된 순합계 */
  earned: number
  /** false: 적립 대상 아님(고객 없음·AI flower 주문) */
  eligible: boolean
  customerRateSet: boolean
}

export interface PointPreviewLine {
  ownProductId?: number | null
  saleSettingId?: number | null
  name: string
  spec?: string | null
  lineAmount: number
}

export const POINT_RATE_MAX = 100

/** '3.5' → 3.5, 빈 값 → null(미설정). 범위·자릿수가 맞지 않으면 undefined */
export function parseRate(input: string): number | null | undefined {
  const t = input.trim()
  if (t === '') return null
  if (!/^\d{1,3}(\.\d{1,2})?$/.test(t)) return undefined
  const n = Number(t)
  return n >= 0 && n <= POINT_RATE_MAX ? n : undefined
}

export function rateText(rate: number | null | undefined): string {
  return rate == null ? '미설정' : `${rate}%`
}

export function sourceText(source: PointRateSource, rate: number): string {
  switch (source) {
    case 'PRODUCT':
      return `상품 ${rate}%`
    case 'EXCLUDED':
      return '적립 제외'
    case 'CUSTOMER':
      return `고객 ${rate}%`
    case 'BRAND':
      return `브랜드 기본 ${rate}%`
    default:
      return '적립률 미설정(0%)'
  }
}
