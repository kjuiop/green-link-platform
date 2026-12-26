import type {
  AdminOrderDetail,
  DeliveryPhotoGroup,
  AdminOrderPage,
  IntakeCustomer,
  IntakeCustomerContext,
  IntakeOwnProduct,
  IntakeProduct,
  OrderChannel,
  OrderProgressFilter,
  OrderStatusFilter,
  OrderHistoryItem,
  OrderStatusChange,
  OrderSummary,
  OrderTab,
  ReceiveOrderBody,
  VendorCandidate,
  DispatchOptions,
  ChangeDeliveryResult,
} from '@/types/order'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/orders`

export interface OrderQuery {
  status: OrderStatusFilter
  progress: OrderProgressFilter
  keyword: string
  tab: OrderTab
  channel: OrderChannel | 'ALL'
  /** yyyy-MM-dd, 빈 문자열이면 조건 없음 */
  deliveryFrom: string
  deliveryTo: string
  uncheckedOnly: boolean
  /** 증빙 미처리만(#1200) — 다른 조건과 함께 */
  evidencePendingOnly?: boolean
  page: number
  size: number
}

export function fetchOrders(brandId: number, q: OrderQuery): Promise<AdminOrderPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.status !== 'ALL') params.set('status', q.status)
  if (q.progress !== 'ALL') params.set('progress', q.progress)
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  if (q.tab !== 'ALL') params.set('orderStatus', q.tab)
  if (q.channel !== 'ALL') params.set('channel', q.channel)
  if (q.deliveryFrom) params.set('deliveryFrom', q.deliveryFrom)
  if (q.deliveryTo) params.set('deliveryTo', q.deliveryTo)
  if (q.uncheckedOnly) params.set('uncheckedOnly', 'true')
  if (q.evidencePendingOnly) params.set('evidencePendingOnly', 'true')
  return apiFetch<AdminOrderPage>(`${base(brandId)}?${params}`)
}

/** 고객 주문 상태 변경(#1091). 취소는 reason 필수 */
export function changeOrderStatus(brandId: number, orderId: number, change: OrderStatusChange, reason?: string): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/status`, { method: 'POST', body: { change, reason: reason ?? null } })
}

/** 주문 이력(#1091) */
export function fetchOrderHistory(brandId: number, orderId: number): Promise<OrderHistoryItem[]> {
  return apiFetch<OrderHistoryItem[]>(`${base(brandId)}/${orderId}/history`)
}

/** 주문 관리 요약 카드(#1089) */
export function fetchOrderSummary(brandId: number): Promise<OrderSummary> {
  return apiFetch<OrderSummary>(`${base(brandId)}/summary`)
}

/** 미확인 주문 확인(#1085). 이미 확인된 주문이면 그대로 돌려준다 */
export function checkOrder(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/check`, { method: 'POST' })
}

/** 결제 완료로 처리(테스트) → 바로 온우림 발주. 슈퍼관리자 + 개발 서버만 */
export function markTestPayment(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/test-payment`, { method: 'POST' })
}

/** 발주 실패 → 온우림 발주 다시 시도. 슈퍼관리자만 */
export function retryOnurimOrder(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/retry-onurim`, { method: 'POST' })
}

export function fetchOrder(brandId: number, orderId: number): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}`)
}

/** 발주별 배송완료 사진, 최근 발주부터(#1193) */
export function fetchDeliveryPhotoGroups(brandId: number, orderId: number): Promise<DeliveryPhotoGroup[]> {
  return apiFetch<DeliveryPhotoGroup[]>(`${base(brandId)}/${orderId}/delivery-photo-groups`)
}

/** 온우림에서 수주거절된 주문을 다시 발주할 수 있는 수주사(#1072). 금액은 온우림 결제 금액(수수료 포함) */
export function fetchVendorCandidates(brandId: number, orderId: number): Promise<VendorCandidate[]> {
  return apiFetch<VendorCandidate[]>(`${base(brandId)}/${orderId}/vendor-candidates`)
}

/** 고른 수주사로 다시 발주(같은 온우림 주문, 발주대기로). expectedTotalAmount 는 목록에서 본 금액 */
export function reassignOrder(
  brandId: number,
  orderId: number,
  vendorCompanyId: number,
  expectedTotalAmount: number,
): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/reassign`, {
    method: 'POST',
    body: { vendorCompanyId, expectedTotalAmount },
  })
}

/** 발주된 주문 배송지·빈소/호실 수정(#1196) — 온우림 주문서에 먼저 반영. version 은 화면이 연 주문 버전 */
export function changeOrderDelivery(
  brandId: number,
  orderId: number,
  deliveryPlace: string,
  addressDetail: string,
  version: number,
): Promise<ChangeDeliveryResult> {
  return apiFetch<ChangeDeliveryResult>(`${base(brandId)}/${orderId}/delivery`, {
    method: 'PUT',
    body: { deliveryPlace, addressDetail, version },
  })
}

/** 직원 발주 창(#1107): 빠진 필수값 + 배송 지역 수주사·온우림 상품 */
export function fetchDispatchOptions(brandId: number, orderId: number): Promise<DispatchOptions> {
  return apiFetch<DispatchOptions>(`${base(brandId)}/${orderId}/dispatch-options`)
}

/** 직원 발주 확정(#1107). 줄마다 온우림 상품(판매 설정 id). version 이 다르면 409 SHOP_ORDER_027 */
export function dispatchOrder(
  brandId: number,
  orderId: number,
  body: {
    version: number
    vendorCompanyId: number
    lines: { itemId: number; productSettingId: number }[]
    /** 진행 중인 비슷한 발주를 확인했다(#1109) */
    similarAcknowledged?: boolean
  },
): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}/dispatch`, { method: 'POST', body })
}

/** 직원 주문 접수(#1079). 같은 idempotencyKey 로 다시 보내면 처음 만든 주문을 돌려준다 */
/** 직원 접수 주문 수정(#1093). version 이 다르면 409 SHOP_ORDER_027 */
export function reviseOrder(brandId: number, orderId: number, body: ReceiveOrderBody & { version: number }): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(`${base(brandId)}/${orderId}`, { method: 'PUT', body })
}

export function receiveOrder(brandId: number, body: ReceiveOrderBody, idempotencyKey: string): Promise<AdminOrderDetail> {
  return apiFetch<AdminOrderDetail>(base(brandId), { method: 'POST', body, headers: { 'Idempotency-Key': idempotencyKey } })
}

/** 신규 주문 팝업 고객 검색(#1081) — 이름·전화 2자 이상 */
export function searchIntakeCustomers(brandId: number, q: string): Promise<IntakeCustomer[]> {
  return apiFetch<IntakeCustomer[]>(`${base(brandId)}/intake/customers?${new URLSearchParams({ q })}`)
}

/** 신규 주문 팝업에서 고른 고객의 결제조건·메모·최근 주문·상품별 최근 판매가(#1097) */
export function fetchIntakeCustomerContext(brandId: number, customerId: number): Promise<IntakeCustomerContext> {
  return apiFetch<IntakeCustomerContext>(`${base(brandId)}/intake/customers/${customerId}`)
}

/** 신규 주문 팝업 판매 상품 검색(#1081) — 숨긴 상품 포함, 노출 상품 먼저 */
export function searchIntakeProducts(brandId: number, q: string): Promise<IntakeProduct[]> {
  return apiFetch<IntakeProduct[]>(`${base(brandId)}/intake/products?${new URLSearchParams({ q })}`)
}

/** 신규 주문 팝업 자체 상품 검색(#1099) — 사용 중인 상품만, 상품명·코드·규격 */
export function searchIntakeOwnProducts(brandId: number, q: string): Promise<IntakeOwnProduct[]> {
  return apiFetch<IntakeOwnProduct[]>(`${base(brandId)}/intake/own-products?${new URLSearchParams({ q })}`)
}
