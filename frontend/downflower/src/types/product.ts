import type { ProductCategory } from '@/lib/constants/productCategory'
import type { ProductSize, ProductSizeFilter } from '@/lib/constants/productSize'

export interface Product {
  id: string
  name: string
  price: number
  memo?: string
  createdAt: string
  sortOrder: number
  category: ProductCategory | null
  /** 관엽 크기 분류(기본상품만, 관엽이 아니거나 미분류면 null) */
  sizeClass: ProductSize | null
}

export interface ProductRequest {
  name: string
  price: number
  memo?: string
  sortOrder: number
  category: ProductCategory
  /** 기본상품 관엽만 */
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
  baseProductId?: string
  keyword?: string
  sido?: string
  sigungu?: string
}
