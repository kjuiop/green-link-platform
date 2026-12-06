import type { ProductCategory } from './productCategory'

/** 관엽 기본상품 크기 분류(서버 ProductSize 와 같음) */
export const PRODUCT_SIZES = [
  { value: 'TABLETOP', label: '탁상용', spec: '30~50cm' },
  { value: 'SMALL', label: '소형', spec: '60~90cm' },
  { value: 'MEDIUM', label: '중형', spec: '100~130cm' },
  { value: 'LARGE', label: '대형', spec: '150~170cm' },
  { value: 'XLARGE', label: '특대형', spec: '180cm 이상' },
] as const

export type ProductSize = (typeof PRODUCT_SIZES)[number]['value']

/** 업체 검색용 "미분류"(관엽인데 크기 분류가 없는 기본상품) */
export const UNCLASSIFIED = 'UNCLASSIFIED'
export type ProductSizeFilter = ProductSize | typeof UNCLASSIFIED

/** 크기 분류를 쓰는 상품 종류인지(지금은 관엽만) */
export function usesSize(category: ProductCategory | '' | null | undefined): boolean {
  return category === 'INDOOR'
}

export function sizeLabel(value: string | null | undefined): string {
  if (!value) return '미분류'
  return PRODUCT_SIZES.find((s) => s.value === value)?.label ?? value
}
