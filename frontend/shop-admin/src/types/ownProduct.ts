/** 브랜드 자체 상품(#1099). 온우림 상품과 별개 */
export type OwnProductCategory =
  | 'FUNERAL_WREATH'
  | 'CELEBRATION_WREATH'
  | 'RICE_WREATH'
  | 'ORIENTAL_ORCHID'
  | 'WESTERN_ORCHID'
  | 'BASKET_BOUQUET'
  | 'FOLIAGE'
  | 'OTHER'

export const OWN_PRODUCT_CATEGORIES: { value: OwnProductCategory; label: string }[] = [
  { value: 'FUNERAL_WREATH', label: '근조화환' },
  { value: 'CELEBRATION_WREATH', label: '축하화환' },
  { value: 'RICE_WREATH', label: '쌀화환' },
  { value: 'ORIENTAL_ORCHID', label: '동양란' },
  { value: 'WESTERN_ORCHID', label: '서양란' },
  { value: 'BASKET_BOUQUET', label: '꽃바구니/꽃다발' },
  { value: 'FOLIAGE', label: '관엽식물' },
  { value: 'OTHER', label: '기타' },
]

/** 가격대(만원 단위, 서버 계산과 같음): 3=3만원대(미만 포함) … 40=40만원 이상 */
export const PRICE_BANDS: { value: number; label: string }[] = [
  ...[3, 4, 5, 6, 7, 8, 9].map((v) => ({ value: v, label: v === 3 ? '3만원대 이하' : `${v}만원대` })),
  { value: 10, label: '10만원대' },
  { value: 20, label: '20만원대' },
  { value: 30, label: '30만원대' },
  { value: 40, label: '40만원 이상' },
]

/** 서버 길이·금액 제한과 같음 */
export const OWN_PRODUCT_MAX = { code: 30, name: 100, spec: 50, memo: 500, price: 100_000_000 } as const

export interface OwnProduct {
  id: number
  code: string | null
  name: string
  category: OwnProductCategory
  categoryLabel: string
  spec: string | null
  salePrice: number
  cost: number | null
  memo: string | null
  active: boolean
  priceBand: number
  createdAt: string
  updatedAt: string
  updatedByName: string | null
  /** 대표 사진 주소(#1103). 없으면 null */
  photoUrl: string | null
}

/** 대표 사진: 서버와 같은 제한(10MB, jpg·png) */
export const OWN_PRODUCT_PHOTO = { maxBytes: 10 * 1024 * 1024, types: ['image/jpeg', 'image/png'] } as const

export interface OwnProductPage {
  items: OwnProduct[]
  total: number
  page: number
  size: number
}

export interface OwnProductInput {
  code: string
  name: string
  category: OwnProductCategory
  spec: string
  salePrice: number | null
  cost: number | null
  memo: string
}

export interface OwnProductQuery {
  category: OwnProductCategory | 'ALL'
  priceBand: number | null
  active: 'ALL' | 'ACTIVE' | 'INACTIVE'
  keyword: string
  page: number
  size: number
}
