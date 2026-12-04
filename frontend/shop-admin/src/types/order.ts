export type OrderStatusFilter = 'ALL' | 'PAYMENT_PENDING' | 'EXPIRED' | 'PAID' | 'ORDERED' | 'ORDER_FAILED'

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
}

export const ORDER_STATUS_OPTIONS: { value: OrderStatusFilter; label: string }[] = [
  { value: 'ALL', label: '전체 상태' },
  { value: 'PAYMENT_PENDING', label: '결제대기' },
  { value: 'EXPIRED', label: '만료' },
  { value: 'PAID', label: '결제완료' },
  { value: 'ORDERED', label: '발주완료' },
  { value: 'ORDER_FAILED', label: '발주실패' },
]

export const ORDER_STATUS_LABEL: Record<string, { label: string; className: string }> = {
  PAYMENT_PENDING: { label: '결제대기', className: 'bg-yellow-100 text-yellow-800' },
  EXPIRED: { label: '만료', className: 'bg-gray-100 text-gray-600' },
  PAID: { label: '결제완료', className: 'bg-blue-100 text-blue-800' },
  ORDERED: { label: '발주완료', className: 'bg-green-100 text-green-800' },
  ORDER_FAILED: { label: '발주실패', className: 'bg-red-100 text-red-700' },
}
