import type { OwnProduct, OwnProductInput, OwnProductPage, OwnProductQuery } from '@/types/ownProduct'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/products`

export function fetchOwnProducts(brandId: number, q: OwnProductQuery): Promise<OwnProductPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.category !== 'ALL') params.set('category', q.category)
  if (q.priceBand !== null) params.set('priceBand', String(q.priceBand))
  if (q.active !== 'ALL') params.set('active', String(q.active === 'ACTIVE'))
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  return apiFetch<OwnProductPage>(`${base(brandId)}?${params}`)
}

/** 같은 상품코드가 있으면 409 SHOP_PRODUCT_003 */
export function createOwnProduct(brandId: number, body: OwnProductInput): Promise<OwnProduct> {
  return apiFetch<OwnProduct>(base(brandId), { method: 'POST', body })
}

/** 바꿔도 지난 주문은 그대로(주문에는 접수 때 값이 남는다) */
export function updateOwnProduct(brandId: number, id: number, body: OwnProductInput): Promise<OwnProduct> {
  return apiFetch<OwnProduct>(`${base(brandId)}/${id}`, { method: 'PUT', body })
}

export function setOwnProductActive(brandId: number, id: number, active: boolean): Promise<OwnProduct> {
  return apiFetch<OwnProduct>(`${base(brandId)}/${id}/active`, { method: 'POST', body: { active } })
}

/** 대표 사진 올리기·바꾸기(#1103). 10MB 이하 jpg·png, 저장소가 준비 안 됐으면 503 SHOP_PRODUCT_006 */
export function uploadOwnProductPhoto(brandId: number, id: number, file: File): Promise<OwnProduct> {
  const form = new FormData()
  form.append('file', file)
  return apiFetch<OwnProduct>(`${base(brandId)}/${id}/photo`, { method: 'POST', body: form })
}

export function deleteOwnProductPhoto(brandId: number, id: number): Promise<OwnProduct> {
  return apiFetch<OwnProduct>(`${base(brandId)}/${id}/photo`, { method: 'DELETE' })
}
