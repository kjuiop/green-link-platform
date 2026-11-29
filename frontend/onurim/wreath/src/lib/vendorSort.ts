import type { ProductCategory, Vendor } from '@/types/wreath'

export type CategoryFilter = ProductCategory | 'ALL'
export type VendorSortKey = 'RECOMMENDED' | 'PRICE' | 'ON_TIME' | 'FAST_ACCEPT' | 'URGENT'

export const VENDOR_SORTS: { value: VendorSortKey; label: string }[] = [
  { value: 'RECOMMENDED', label: '추천순' },
  { value: 'PRICE', label: '최저가순' },
  { value: 'ON_TIME', label: '정시 배송률순' },
  { value: 'FAST_ACCEPT', label: '응답 빠른순' },
  { value: 'URGENT', label: '긴급 가능순' },
]

export const MIN_RATED_DELIVERIES = 30
export const URGENT_LEAD_HOURS = 2

export function isRated(vendor: Vendor): boolean {
  return vendor.stats.totalDeliveries >= MIN_RATED_DELIVERIES
}

export function priceOf(vendor: Vendor, category: CategoryFilter): number {
  const prices = vendor.products.filter((p) => category === 'ALL' || p.category === category).map((p) => p.price)
  return prices.length === 0 ? Infinity : Math.min(...prices)
}

export function hasProducts(vendor: Vendor, category: CategoryFilter): boolean {
  return priceOf(vendor, category) !== Infinity
}

function compareNullLast(a: number | null, b: number | null, direction: 1 | -1): number {
  if (a === null && b === null) return 0
  if (a === null) return 1
  if (b === null) return -1
  return (a - b) * direction
}

function comparePrice(a: Vendor, b: Vendor, category: CategoryFilter): number {
  const pa = priceOf(a, category)
  const pb = priceOf(b, category)
  if (pa === pb) return 0
  return pa < pb ? -1 : 1
}

function compareBy(key: VendorSortKey, a: Vendor, b: Vendor, category: CategoryFilter): number {
  switch (key) {
    case 'RECOMMENDED':
      return (
        Number(isRated(b)) - Number(isRated(a)) ||
        compareNullLast(a.stats.onTimeRate, b.stats.onTimeRate, -1) ||
        compareNullLast(a.stats.avgAcceptMinutes, b.stats.avgAcceptMinutes, 1) ||
        comparePrice(a, b, category)
      )
    case 'PRICE':
      return comparePrice(a, b, category)
    case 'ON_TIME':
      return compareNullLast(a.stats.onTimeRate, b.stats.onTimeRate, -1) || comparePrice(a, b, category)
    case 'FAST_ACCEPT':
      return compareNullLast(a.stats.avgAcceptMinutes, b.stats.avgAcceptMinutes, 1) || comparePrice(a, b, category)
    case 'URGENT':
      return (
        a.stats.minLeadHours - b.stats.minLeadHours ||
        compareNullLast(a.stats.onTimeRate, b.stats.onTimeRate, -1) ||
        comparePrice(a, b, category)
      )
  }
}

export function sortVendors(vendors: Vendor[], key: VendorSortKey, category: CategoryFilter): Vendor[] {
  return [...vendors].sort(
    (a, b) =>
      Number(hasProducts(b, category)) - Number(hasProducts(a, category)) ||
      compareBy(key, a, b, category) ||
      a.name.localeCompare(b.name, 'ko'),
  )
}

export interface TopPick {
  label: string
  reason: string
}

export function topPick(vendor: Vendor, key: VendorSortKey, sorted: Vendor[], category: CategoryFilter): TopPick | null {
  const candidates = sorted.filter((v) => hasProducts(v, category))
  if (candidates.length < 2 || candidates[0].id !== vendor.id) return null
  const { onTimeRate, avgAcceptMinutes, minLeadHours } = vendor.stats

  switch (key) {
    case 'RECOMMENDED':
      return isRated(vendor) ? { label: '추천', reason: '정시 배송률과 응답 속도가 좋은 꽃집이에요' } : null
    case 'PRICE':
      return { label: '최저가', reason: '이 지역에서 가장 저렴해요' }
    case 'ON_TIME':
      return onTimeRate === null ? null : { label: '정시 배송 1위', reason: `이 지역에서 정시 배송률이 가장 높아요 (${onTimeRate}%)` }
    case 'FAST_ACCEPT':
      return avgAcceptMinutes === null
        ? null
        : { label: '응답 1위', reason: `평균 ${avgAcceptMinutes}분 내 수락해서 가장 빨라요` }
    case 'URGENT':
      return { label: '긴급 가능', reason: `가장 빨리 준비해요 (최소 ${minLeadHours}시간 전 주문)` }
  }
}

export function isTightSchedule(scheduledAt: string, minLeadHours: number, now: number): boolean {
  if (!scheduledAt) return false
  const time = new Date(scheduledAt).getTime()
  if (Number.isNaN(time)) return false
  return (time - now) / 3_600_000 < minLeadHours
}
