import { categoryLabel } from '@/lib/constants/productCategory'
import { ceilingLabel, priceBandLabel, usesCeiling, usesPriceBand } from '@/lib/constants/priceBand'
import { sizeLabel, usesSize } from '@/lib/constants/productSize'
import type { ProductCategory } from '@/lib/constants/productCategory'

interface Props {
  category: ProductCategory | null
  sizeClass: string | null
  priceBand: string | null
  priceCeiling: number | null
}

/** 상품 종류 + 분류: "축하 · 3만원대" / "관엽 · 대형"(미분류는 주황) / "분재 · 20만원 이하" */
export function ProductClassText({ category, sizeClass, priceBand, priceCeiling }: Props) {
  const name = categoryLabel(category)
  if (usesSize(category)) {
    return (
      <>
        {name} · <span className={sizeClass ? '' : 'text-orange-600'}>{sizeLabel(sizeClass)}</span>
      </>
    )
  }
  if (usesCeiling(category)) return <>{name} · {ceilingLabel(priceCeiling)}</>
  if (usesPriceBand(category) && priceBand) return <>{name} · {priceBandLabel(priceBand)}</>
  return <>{name}</>
}
