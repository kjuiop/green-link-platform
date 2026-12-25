/** 브랜드 사업체 정보(#1121) — 청구서 공급자 칸 */
export interface BusinessInfo {
  brandId: number
  businessName: string | null
  ownerName: string | null
  bizNo: string | null
  address: string | null
  phone: string | null
  bankName: string | null
  bankAccount: string | null
  accountHolder: string | null
  updatedAt: string | null
  /** 상호·사업자번호가 둘 다 없음 */
  empty: boolean
}

export type BusinessInfoInput = Omit<BusinessInfo, 'brandId' | 'updatedAt' | 'empty'>

export interface InvoiceItem {
  name: string
  spec: string | null
  quantity: number
  unitPrice: number
  lineAmount: number
}

export interface InvoiceOrder {
  orderId: number
  orderNo: string
  /** 첫 매출 기록일 — 이 달 청구서에 들어간 기준 */
  bookedOn: string
  deliveryAt: string | null
  placeName: string | null
  receiverName: string | null
  items: InvoiceItem[]
  adjustmentAmount: number
  adjustmentReason: string | null
  sale: number
  allocated: number
  outstanding: number
}

export interface Invoice {
  month: string
  supplier: Omit<BusinessInfo, 'brandId' | 'updatedAt'> & { brandName: string }
  customer: {
    id: number
    name: string | null
    phone: string | null
    companyName: string | null
    contactName: string | null
    bizNo: string | null
    email: string | null
    paymentTerms: string | null
    /** 사업장 주소+상세주소 한 줄·업태·종목(#1138) */
    address: string | null
    bizType: string | null
    bizItem: string | null
  }
  orders: InvoiceOrder[]
  saleTotal: number
  allocatedTotal: number
  outstandingTotal: number
}
