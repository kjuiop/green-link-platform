export type OrderStatusFilter = 'ALL' | 'PAYMENT_PENDING' | 'EXPIRED' | 'PAID' | 'ORDERED' | 'ORDER_FAILED'

/** 온우림 진행 필터. ATTENTION = 발주 실패 + 거절·취소 + 지연 */
export type OrderProgressFilter = 'ALL' | 'ATTENTION' | 'DELAYED' | 'REJECTED_OR_CANCELLED' | 'WAITING' | 'PREPARING'

export const ORDER_PROGRESS_OPTIONS: { value: OrderProgressFilter; label: string }[] = [
  { value: 'ALL', label: '전체 진행' },
  { value: 'ATTENTION', label: '확인 필요' },
  { value: 'DELAYED', label: '지연' },
  { value: 'REJECTED_OR_CANCELLED', label: '거절·취소' },
  { value: 'WAITING', label: '수락 대기' },
  { value: 'PREPARING', label: '준비 중' },
]

export function parseOrderStatus(value: string | null): OrderStatusFilter {
  return ORDER_STATUS_OPTIONS.some((o) => o.value === value) ? (value as OrderStatusFilter) : 'ALL'
}

export function parseOrderProgress(value: string | null): OrderProgressFilter {
  return ORDER_PROGRESS_OPTIONS.some((o) => o.value === value) ? (value as OrderProgressFilter) : 'ALL'
}

export interface AdminOrderRow {
  id: number
  orderNo: string
  status: string
  createdAt: string
  deliveryAt: string
  ordererName: string
  receiverName: string
  totalAmount: number
  vendorName: string | null
  itemSummary: string
  /** 온우림 진행 상태(PENDING·ACCEPTED·DELIVERED·REJECTED·CANCELLED), 미확인 null */
  onurimStatus: string | null
  /** 온우림 주문의 현재 수주사(거절 후 바꾸면 상품의 수주사와 달라짐), 미확인 null */
  onurimVendorName: string | null
  delayed: boolean
}

export interface AdminOrderPage {
  items: AdminOrderRow[]
  total: number
  page: number
  size: number
}

export interface AdminOrderItem {
  name: string
  vendorName: string | null
  quantity: number
  unitPrice: number
  onurimPrice: number
  lineAmount: number
}

export interface AdminOrderDetail {
  id: number
  orderNo: string
  status: string
  totalAmount: number
  createdAt: string
  expiresAt: string
  deliveryAt: string
  ordererName: string
  ordererPhone: string
  receiverName: string
  receiverPhone: string | null
  deliveryAddress: string
  deliveryAddressDetail: string | null
  ribbonLeft: string | null
  ribbonRight: string | null
  placeName: string | null
  sido: string | null
  sigungu: string | null
  eventKind: 'FUNERAL' | 'WEDDING' | 'OTHER' | null
  memo: string | null
  items: AdminOrderItem[]
  paidAt: string | null
  onurimOrderNumber: string | null
  orderAttempts: number
  nextAttemptAt: string | null
  orderFailReason: string | null
  /** 이 서버에서 [결제 완료로 처리(테스트)] 사용 가능(개발 서버만) */
  testPaymentEnabled: boolean
  onurimStatus: string | null
  onurimAcceptedAt: string | null
  onurimCompletedAt: string | null
  onurimCheckedAt: string | null
  onurimVendorName: string | null
  delayed: boolean
  /** 토스 결제 정보. 결제 전·테스트 결제는 null */
  payment: OrderPayment | null
}

export const ORDER_STATUS_OPTIONS: { value: OrderStatusFilter; label: string }[] = [
  { value: 'ALL', label: '전체 상태' },
  { value: 'PAYMENT_PENDING', label: '결제대기' },
  { value: 'EXPIRED', label: '만료' },
  { value: 'PAID', label: '결제완료' },
  { value: 'ORDERED', label: '발주완료' },
  { value: 'ORDER_FAILED', label: '발주실패' },
]

/** 온우림 진행 상태 — 운영자용. 거절·취소는 빨간색(고객에게는 '확인 중'으로 보인다) */
export const ONURIM_PROGRESS_LABEL: Record<string, { label: string; className: string }> = {
  PENDING: { label: '수락 대기', className: 'bg-yellow-50 text-yellow-700' },
  ACCEPTED: { label: '준비 중', className: 'bg-blue-50 text-blue-700' },
  DELIVERED: { label: '배송 완료', className: 'bg-green-50 text-green-700' },
  REJECTED: { label: '수주 거절', className: 'bg-red-100 text-red-700' },
  CANCELLED: { label: '주문 취소', className: 'bg-red-100 text-red-700' },
}

export const ORDER_STATUS_LABEL: Record<string, { label: string; className: string }> = {
  PAYMENT_PENDING: { label: '결제대기', className: 'bg-yellow-100 text-yellow-800' },
  EXPIRED: { label: '만료', className: 'bg-gray-100 text-gray-600' },
  PAID: { label: '결제완료', className: 'bg-blue-100 text-blue-800' },
  ORDERED: { label: '발주완료', className: 'bg-green-100 text-green-800' },
  ORDER_FAILED: { label: '발주실패', className: 'bg-red-100 text-red-700' },
}

export interface OrderPayment {
  provider: string
  /** 토스 결제수단(카드·간편결제·계좌이체 등) */
  method: string | null
  amount: number
  approvedAt: string | null
  /** 토스 상점관리자에서 찾을 때 쓰는 결제 키 앞부분 */
  paymentKeyHint: string | null
}

/** 거절 주문 재발주 후보(#1072). totalAmount = 온우림 결제 금액(상품 + 수주사 수수료), difference = 지금 대비 */
export interface VendorCandidate {
  companyId: number
  companyName: string
  totalAmount: number
  difference: number
}
