export type EventKind = 'FUNERAL' | 'WEDDING' | 'OTHER'
export type EventSource = 'PASTE' | 'MANUAL' | 'REGION'
export type MissingField = 'venueName' | 'address' | 'scheduledAt' | 'targetName'
export type ProductCategory = 'MEMORIAL' | 'ANNIVERSARY' | 'RICE_WREATH' | 'FLOWER'

export interface EventInfo {
  kind: EventKind
  source: EventSource
  venueName: string
  address: string
  sido: string
  sigungu: string
  scheduledAt: string
  targetName: string
  hostName: string
  missingFields: MissingField[]
}

export interface Region {
  sido: string
  sigungu: string
}

export interface RegionOption {
  sido: string
  sigunguList: string[]
}

export interface Product {
  id: string
  name: string
  category: ProductCategory
  price: number
  imageUrl: string | null
}

export interface VendorSummary {
  id: string
  name: string
  phone: string
}

export interface Vendor extends VendorSummary {
  regions: Region[]
  minPrice: number
  products: Product[]
}

export interface OrderForm {
  ribbonLeft: string
  ribbonRight: string
  senderName: string
  senderPhone: string
  memo: string
}

export interface Order {
  orderNo: string
  createdAt: string
  event: EventInfo
  form: OrderForm
  vendorName: string
  vendorPhone: string
  productName: string
  amount: number
  status: 'RECEIVED'
}

export interface CreateOrderInput {
  event: EventInfo
  vendor: VendorSummary
  product: Product
  form: OrderForm
}
