import type { EventKind, ProductCategory } from '@/types/wreath'

export const PRODUCT_CATEGORIES: { value: ProductCategory; label: string }[] = [
  { value: 'MEMORIAL', label: '근조' },
  { value: 'ANNIVERSARY', label: '축하' },
  { value: 'RICE_WREATH', label: '쌀화환' },
  { value: 'FLOWER', label: '꽃' },
]

export function defaultCategory(kind: EventKind): ProductCategory | 'ALL' {
  if (kind === 'FUNERAL') return 'MEMORIAL'
  if (kind === 'WEDDING') return 'ANNIVERSARY'
  return 'ALL'
}
