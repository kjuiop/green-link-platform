import type { ProductCategory } from '@/lib/constants/productCategory'
import type { ProductSize, ProductSizeFilter } from '@/lib/constants/productSize'
import type { PriceBand } from '@/lib/constants/priceBand'

export interface Product {
  id: string
  name: string
  price: number
  memo?: string
  createdAt: string
  sortOrder: number
  category: ProductCategory | null
  /** 관엽 크기 분류(관엽이 아니거나 미분류면 null) */
  sizeClass: ProductSize | null
  /** 기본가 기준 가격대(관엽·분재는 null) */
  priceBand: PriceBand | null
  /** 분재: 들어가는 가장 낮은 가격 상한(모든 상한보다 비싸면 null) */
  priceCeiling: number | null
}

export interface ProductRequest {
  name: string
  price: number
  memo?: string
  sortOrder: number
  category: ProductCategory
  /** 관엽만(수주사 상품은 자체상품만) */
  sizeClass?: ProductSize | null
}

export interface VendorProduct {
  id: string
  name: string
  price: number
  memo?: string
  sortOrder: number
  enabled: boolean
  baseProductId: string | null
  basePrice: number | null
  createdAt: string
  category: ProductCategory | null
  /** 관엽 크기(자체상품은 자기 값, 기본상품 복사본은 기본상품 값) */
  sizeClass: ProductSize | null
  /** 발주 화면 가격(가격 + 수수료) 기준 가격대(관엽·분재는 null) */
  priceBand: PriceBand | null
  /** 분재: 같은 기준의 가장 낮은 가격 상한 */
  priceCeiling: number | null
}

export interface VendorSearchResult {
  vendorId: string
  companyName: string
  phone: string | null
  businessStatus: string | null
  regions: { sido: string; sigungu: string }[]
  capabilities: string[]
  matchedProductCount: number
  minPrice: number
}

export interface VendorSearchParams {
  category?: ProductCategory
  sizeClass?: ProductSizeFilter
  priceBand?: PriceBand
  priceCeiling?: number
  baseProductId?: string
  keyword?: string
  sido?: string
  sigungu?: string
}
