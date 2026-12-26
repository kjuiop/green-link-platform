import { BRAND_SLUG } from '@/lib/brand'
import { BACKEND_URL } from '@/lib/server/backend'
import type { ProductCategory } from '@/types/wreath'

/** 검색 유입 페이지용 지역 상품. 정적 생성 + 1시간마다 갱신(방문마다 서버 함수를 돌리지 않는다). */
export const CATALOG_REVALIDATE_SECONDS = 3600

const WREATH_CATEGORIES: ProductCategory[] = ['MEMORIAL', 'ANNIVERSARY', 'RICE_WREATH', 'FLOWER']

export interface CatalogProduct {
  id: number
  name: string
  category: ProductCategory
  price: number
  vendorName: string
}

export interface RegionCatalog {
  /** 읽기에 실패했으면 false(상품 없음과 구분) */
  ok: boolean
  products: CatalogProduct[]
}

interface VendorResponse {
  id: number
  name: string
  products: { id: number; name: string; category: string | null; salePrice: number }[]
}

/** 그 지역에서 주문 가능한 화환 상품(가격순). shop-api 공개 API 를 서버에서 바로 부른다. */
export async function fetchRegionCatalog(sido: string, sigungu: string): Promise<RegionCatalog> {
  const query = new URLSearchParams({ sido, sigungu })
  try {
    const res = await fetch(`${BACKEND_URL}/api/shop/brands/${BRAND_SLUG}/vendors?${query}`, {
      next: { revalidate: CATALOG_REVALIDATE_SECONDS },
    })
    if (!res.ok) return { ok: false, products: [] }
    const vendors = (await res.json()) as VendorResponse[]
    const products = vendors
      .flatMap((v) =>
        v.products
          .filter((p) => WREATH_CATEGORIES.includes(p.category as ProductCategory))
          .map((p) => ({
            id: p.id,
            name: p.name,
            category: p.category as ProductCategory,
            price: p.salePrice,
            vendorName: v.name,
          })),
      )
      .sort((a, b) => a.price - b.price || a.name.localeCompare(b.name, 'ko'))
    return { ok: true, products }
  } catch {
    return { ok: false, products: [] }
  }
}

export function productsIn(catalog: RegionCatalog, category: ProductCategory): CatalogProduct[] {
  return catalog.products.filter((p) => p.category === category)
}
