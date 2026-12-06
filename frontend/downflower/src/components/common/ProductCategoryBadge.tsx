import { PRODUCT_CATEGORIES, categoryLabel } from '@/lib/constants/productCategory'
import type { ProductCategory } from '@/lib/constants/productCategory'
import { ceilingLabel, priceBandLabel, usesCeiling, usesPriceBand } from '@/lib/constants/priceBand'
import { sizeLabel, usesSize } from '@/lib/constants/productSize'

/** 종류별 배지 색 */
const CATEGORY_COLOR: Record<ProductCategory, string> = {
  ANNIVERSARY: 'bg-pink-50 text-pink-700 ring-pink-200',
  MEMORIAL: 'bg-gray-100 text-gray-700 ring-gray-300',
  ORCHID_EAST: 'bg-violet-50 text-violet-700 ring-violet-200',
  ORCHID_WEST: 'bg-purple-50 text-purple-700 ring-purple-200',
  FLOWER: 'bg-rose-50 text-rose-700 ring-rose-200',
  INDOOR: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  RICE_WREATH: 'bg-amber-50 text-amber-700 ring-amber-200',
  BONSAI: 'bg-orange-50 text-orange-800 ring-orange-200',
}

interface Props {
  category: ProductCategory | null
  sizeClass: string | null
  priceBand: string | null
  priceCeiling: number | null
}

/** 종류 색 배지 + 아래 분류(가격대·관엽 크기·분재 상한). 종류가 없으면 "종류 미지정" */
export function ProductCategoryBadge({ category, sizeClass, priceBand, priceCeiling }: Props) {
  if (!category) {
    return (
      <span className="inline-flex rounded px-1.5 py-0.5 text-xs font-medium text-orange-600 ring-1 ring-inset ring-orange-300">
        종류 미지정
      </span>
    )
  }
  let detail: React.ReactNode = null
  if (usesSize(category)) {
    detail = <span className={sizeClass ? '' : 'text-orange-600'}>{sizeLabel(sizeClass)}</span>
  } else if (usesCeiling(category)) {
    detail = ceilingLabel(priceCeiling)
  } else if (usesPriceBand(category) && priceBand) {
    detail = priceBandLabel(priceBand)
  }
  return (
    <div className="flex flex-col items-start gap-0.5">
      <span className={`inline-flex rounded px-1.5 py-0.5 text-xs font-medium ring-1 ring-inset ${CATEGORY_COLOR[category]}`}>
        {categoryLabel(category)}
      </span>
      {detail && <span className="text-xs text-gray-500">{detail}</span>}
    </div>
  )
}

/** 상품 목록 종류 필터: 전체 / 종류들 / 종류 미지정(NONE) */
export function ProductCategoryFilterSelect({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  return (
    <select
      value={value}
      onChange={(e) => onChange(e.target.value)}
      aria-label="종류"
      className="h-9 rounded-md border border-input bg-white px-3 text-sm focus:outline-none focus:ring-1 focus:ring-green-700"
    >
      <option value="">종류 전체</option>
      {PRODUCT_CATEGORIES.map((c) => (
        <option key={c.value} value={c.value}>{c.label}</option>
      ))}
      <option value="NONE">종류 미지정</option>
    </select>
  )
}

/** 기본(본부)/자체 구분 배지 — 선택 창과 같은 색 */
export function ProductOriginBadge({ base }: { base: boolean }) {
  return (
    <span
      className={`inline-flex whitespace-nowrap rounded px-1.5 py-0.5 text-xs font-medium ${
        base ? 'bg-green-50 text-green-700' : 'bg-blue-50 text-blue-700'
      }`}
    >
      {base ? '기본' : '자체'}
    </span>
  )
}
