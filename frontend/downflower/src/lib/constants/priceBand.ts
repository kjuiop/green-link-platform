import type { ProductCategory } from './productCategory'
import { usesSize } from './productSize'

/**
 * 가격대(검색용, 서버 PriceBand 와 같음). 상품 가격에서 계산하고 저장하지 않는다.
 * 발주 화면 검색은 발주 화면 가격(상품 가격 + 수주사 수수료) 기준.
 */
export const PRICE_BANDS = [
  { value: 'UNDER_3', label: '3만원 미만', min: 0, max: 30_000 },
  { value: 'W3', label: '3만원대', min: 30_000, max: 40_000 },
  { value: 'W4', label: '4만원대', min: 40_000, max: 50_000 },
  { value: 'W5', label: '5만원대', min: 50_000, max: 60_000 },
  { value: 'W6', label: '6만원대', min: 60_000, max: 70_000 },
  { value: 'W7', label: '7만원대', min: 70_000, max: 80_000 },
  { value: 'W8', label: '8만원대', min: 80_000, max: 90_000 },
  { value: 'W9', label: '9만원대', min: 90_000, max: 100_000 },
  { value: 'W10', label: '10만원대', min: 100_000, max: 200_000 },
  { value: 'W20', label: '20만원대', min: 200_000, max: 300_000 },
  { value: 'W30', label: '30만원대', min: 300_000, max: 400_000 },
  { value: 'W40', label: '40만원대', min: 400_000, max: null },
] as const

export type PriceBand = (typeof PRICE_BANDS)[number]['value']

/** 분재 가격 상한(서버 PriceCeiling 과 같음), 누적 조회 */
export const PRICE_CEILINGS = [100_000, 200_000, 300_000] as const

export function usesCeiling(category: ProductCategory | '' | null | undefined): boolean {
  return category === 'BONSAI'
}

export function usesPriceBand(category: ProductCategory | '' | null | undefined): boolean {
  return !!category && !usesSize(category) && !usesCeiling(category)
}

export function priceBandOf(price: number): PriceBand {
  return (PRICE_BANDS.find((b) => price >= b.min && (b.max === null || price < b.max)) ?? PRICE_BANDS[0]).value
}

export function priceBandLabel(value: string | null | undefined): string {
  return PRICE_BANDS.find((b) => b.value === value)?.label ?? '-'
}

export function ceilingLabel(value: number | null | undefined): string {
  return value ? `${value / 10_000}만원 이하` : `${PRICE_CEILINGS[PRICE_CEILINGS.length - 1] / 10_000}만원 초과`
}
