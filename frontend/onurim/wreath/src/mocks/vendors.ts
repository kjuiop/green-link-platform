import type { Product, Region, Vendor } from '@/types/wreath'

function makeProducts(id: string, base: number): Product[] {
  return [
    { id: `${id}-m1`, name: '근조 3단 화환', category: 'MEMORIAL', price: base, imageUrl: null },
    { id: `${id}-m2`, name: '근조 3단 화환 프리미엄', category: 'MEMORIAL', price: base + 20000, imageUrl: null },
    { id: `${id}-r1`, name: '근조 쌀화환 20kg', category: 'RICE_WREATH', price: base + 10000, imageUrl: null },
    { id: `${id}-a1`, name: '축하 3단 화환', category: 'ANNIVERSARY', price: base, imageUrl: null },
    { id: `${id}-a2`, name: '축하 3단 화환 프리미엄', category: 'ANNIVERSARY', price: base + 20000, imageUrl: null },
    { id: `${id}-f1`, name: '꽃바구니', category: 'FLOWER', price: base - 10000, imageUrl: null },
  ]
}

function vendor(id: string, name: string, phone: string, regions: Region[], base: number): Vendor {
  const products = makeProducts(id, base)
  return {
    id,
    name,
    phone,
    regions,
    products,
    minPrice: Math.min(...products.map((p) => p.price)),
  }
}

export const MOCK_VENDORS: Vendor[] = [
  vendor('v1', '플로라 강남꽃배달', '02-555-0101', [
    { sido: '서울', sigungu: '강남구' },
    { sido: '서울', sigungu: '서초구' },
    { sido: '서울', sigungu: '송파구' },
  ], 60000),
  vendor('v2', '한송이 근조화환', '02-555-0102', [
    { sido: '서울', sigungu: '전체' },
    { sido: '경기', sigungu: '성남시' },
  ], 65000),
  vendor('v3', '송파 하늘꽃집', '02-555-0103', [
    { sido: '서울', sigungu: '송파구' },
    { sido: '서울', sigungu: '강동구' },
  ], 55000),
  vendor('v4', '경기꽃드림', '031-555-0104', [{ sido: '경기', sigungu: '전체' }], 58000),
  vendor('v5', '인천 바다꽃집', '032-555-0105', [{ sido: '인천', sigungu: '전체' }], 57000),
  vendor('v6', '해운대 플라워', '051-555-0106', [
    { sido: '부산', sigungu: '해운대구' },
    { sido: '부산', sigungu: '부산진구' },
  ], 62000),
  vendor('v7', '부산 근조화환센터', '051-555-0107', [{ sido: '부산', sigungu: '전체' }], 59000),
  vendor('v8', '달구벌 화환', '053-555-0108', [{ sido: '대구', sigungu: '전체' }], 56000),
  vendor('v9', '대전 꽃마을', '042-555-0109', [{ sido: '대전', sigungu: '전체' }], 54000),
]
