import type { Product, ProductCategory, Region, Vendor, VendorPhoto, VendorStats } from '@/types/wreath'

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

const PHOTO_SAMPLES: { productName: string; category: ProductCategory }[] = [
  { productName: '근조 3단 화환', category: 'MEMORIAL' },
  { productName: '축하 3단 화환', category: 'ANNIVERSARY' },
  { productName: '근조 쌀화환 20kg', category: 'RICE_WREATH' },
  { productName: '꽃바구니', category: 'FLOWER' },
]

function makePhotos(id: string, count: number): VendorPhoto[] {
  return Array.from({ length: count }, (_, i) => {
    const sample = PHOTO_SAMPLES[i % PHOTO_SAMPLES.length]
    const day = String(28 - i * 2).padStart(2, '0')
    return { id: `${id}-p${i + 1}`, ...sample, deliveredAt: `2026-11-${day}T10:30:00`, imageUrl: null }
  })
}

function stats(
  totalDeliveries: number,
  onTimeRate: number,
  avgAcceptMinutes: number,
  accuracyRate: number,
  minLeadHours: number,
): VendorStats {
  return { totalDeliveries, onTimeRate, avgAcceptMinutes, accuracyRate, minLeadHours }
}

function newcomer(totalDeliveries: number, minLeadHours: number): VendorStats {
  return { totalDeliveries, onTimeRate: null, avgAcceptMinutes: null, accuracyRate: null, minLeadHours }
}

function vendor(
  id: string,
  name: string,
  phone: string,
  regions: Region[],
  base: number,
  vendorStats: VendorStats,
  photoCount: number,
): Vendor {
  const products = makeProducts(id, base)
  return {
    id,
    name,
    phone,
    regions,
    products,
    minPrice: Math.min(...products.map((p) => p.price)),
    stats: vendorStats,
    recentPhotos: makePhotos(id, photoCount),
  }
}

export const MOCK_VENDORS: Vendor[] = [
  vendor('v1', '플로라 강남꽃배달', '02-555-0101', [
    { sido: '서울', sigungu: '강남구' },
    { sido: '서울', sigungu: '서초구' },
    { sido: '서울', sigungu: '송파구' },
  ], 60000, stats(1240, 98, 5, 99.7, 2), 6),
  vendor('v2', '한송이 근조화환', '02-555-0102', [
    { sido: '서울', sigungu: '전체' },
    { sido: '경기', sigungu: '성남시' },
  ], 65000, stats(860, 96, 3, 99.5, 3), 5),
  vendor('v3', '송파 하늘꽃집', '02-555-0103', [
    { sido: '서울', sigungu: '송파구' },
    { sido: '서울', sigungu: '강동구' },
  ], 55000, stats(310, 91, 12, 98.2, 2), 4),
  vendor('v4', '경기꽃드림', '031-555-0104', [{ sido: '경기', sigungu: '전체' }], 58000, stats(520, 94, 8, 99.0, 3), 4),
  vendor('v5', '인천 바다꽃집', '032-555-0105', [{ sido: '인천', sigungu: '전체' }], 57000, stats(180, 95, 7, 99.1, 2), 3),
  vendor('v6', '해운대 플라워', '051-555-0106', [
    { sido: '부산', sigungu: '해운대구' },
    { sido: '부산', sigungu: '부산진구' },
  ], 62000, stats(640, 97, 4, 99.4, 2), 5),
  vendor('v7', '부산 근조화환센터', '051-555-0107', [{ sido: '부산', sigungu: '전체' }], 59000, stats(1500, 99, 2, 99.8, 1), 6),
  vendor('v8', '달구벌 화환', '053-555-0108', [{ sido: '대구', sigungu: '전체' }], 56000, stats(270, 93, 9, 98.8, 2), 4),
  vendor('v9', '대전 꽃마을', '042-555-0109', [{ sido: '대전', sigungu: '전체' }], 54000, stats(90, 92, 15, 98.0, 4), 3),
  vendor('v10', '서울 24시 근조꽃', '02-555-0110', [{ sido: '서울', sigungu: '전체' }], 72000, stats(2100, 99, 2, 99.9, 1), 6),
  vendor('v11', '강남 새싹플라워', '02-555-0111', [
    { sido: '서울', sigungu: '강남구' },
    { sido: '서울', sigungu: '서초구' },
  ], 48000, newcomer(8, 3), 0),
  vendor('v12', '송파 장미화원', '02-555-0112', [
    { sido: '서울', sigungu: '송파구' },
    { sido: '서울', sigungu: '강동구' },
  ], 52000, stats(420, 90, 20, 97.5, 6), 3),
  vendor('v13', '성남 푸른꽃집', '031-555-0113', [{ sido: '경기', sigungu: '성남시' }], 60000, stats(700, 96, 6, 99.2, 3), 4),
  vendor('v14', '센텀 근조꽃배달', '051-555-0114', [{ sido: '부산', sigungu: '해운대구' }], 50000, stats(45, 88, 25, 97.0, 5), 2),
]
