import type { DepositMethod } from '@/types/deposit'
import type { DeliveryTimeType } from '@/types/order'

/** 주문 거래명세표·간이영수증 내용(#1129). saleTotal = 장부 매출, paidTotal = 확인된 입금(간이영수증만) */
export interface OrderDocument {
  supplier: {
    brandName: string | null
    businessName: string | null
    ownerName: string | null
    bizNo: string | null
    address: string | null
    phone: string | null
  }
  /** customerId 가 없으면 주문자 */
  buyer: { customerId: number | null; name: string | null; phone: string | null; companyName: string | null; bizNo: string | null }
  orderNo: string
  issuedOn: string
  deliveryAt: string | null
  placeName: string | null
  receiverName: string | null
  items: { name: string; spec: string | null; quantity: number; unitPrice: number; lineAmount: number }[]
  adjustmentAmount: number
  adjustmentReason: string | null
  saleTotal: number
  payments: { receivedOn: string; method: DepositMethod; amount: number }[]
  paidTotal: number
  /** 배송시간 형식(#1152) — 시각 없는 형식이면 날짜만 */
  deliveryTimeType: DeliveryTimeType | null
  deliveryTimeCustom: string | null
}
