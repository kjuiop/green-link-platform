export type OrderStatusFilter = 'ALL' | 'PAYMENT_PENDING' | 'EXPIRED'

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
}

export const ORDER_STATUS_OPTIONS: { value: OrderStatusFilter; label: string }[] = [
  { value: 'ALL', label: '전체 상태' },
  { value: 'PAYMENT_PENDING', label: '결제대기' },
  { value: 'EXPIRED', label: '만료' },
]

export const ORDER_STATUS_LABEL: Record<string, { label: string; className: string }> = {
  PAYMENT_PENDING: { label: '결제대기', className: 'bg-yellow-100 text-yellow-800' },
  EXPIRED: { label: '만료', className: 'bg-gray-100 text-gray-600' },
}
