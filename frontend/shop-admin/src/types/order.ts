import type { CashReceiptType } from './customer'

export type OrderStatusFilter = 'ALL' | 'PAYMENT_PENDING' | 'EXPIRED' | 'PAID' | 'ORDERED' | 'ORDER_FAILED' | 'NOT_DISPATCHED'

/** 접수 경로(#1079). AI_FLOWER 는 고객이 직접 주문, 나머지는 직원 접수 */
export type OrderChannel = 'PHONE' | 'SMS' | 'KAKAO' | 'SHOP' | 'AI_FLOWER' | 'OTHER'

/** 고객 주문 상태(직원 축) */
export type CustomerOrderStatus = 'RECEIVED' | 'ON_HOLD' | 'COMPLETED' | 'CANCELLED'

export const ORDER_CHANNEL_LABEL: Record<OrderChannel, string> = {
  PHONE: '전화',
  SMS: '문자',
  KAKAO: '카카오톡',
  SHOP: '쇼핑몰',
  AI_FLOWER: 'AI flower',
  OTHER: '기타',
}

export const CUSTOMER_ORDER_STATUS_LABEL: Record<CustomerOrderStatus, string> = {
  RECEIVED: '접수',
  ON_HOLD: '보류',
  COMPLETED: '완료',
  CANCELLED: '취소',
}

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
  channel: OrderChannel
  orderStatus: CustomerOrderStatus
  /** 직원이 아직 확인하지 않은 주문(쇼핑몰·AI flower) */
  unchecked: boolean
  /** 배송시간 형식(#1152). 이전 주문은 BY */
  deliveryTimeType: DeliveryTimeType
  deliveryTimeCustom: string | null
  /** 증빙(#1200): 처리 기록이 없으면 PENDING */
  evidenceStatus: import('./evidence').EvidenceStatus
}

export interface AdminOrderPage {
  items: AdminOrderRow[]
  total: number
  page: number
  size: number
  /** 같은 조건 판매금액 합(#1085) */
  totalAmount: number
  /** 브랜드 전체 미확인 건수(필터 무관) */
  uncheckedCount: number
}

/** 처리할 주문 요약(#1089). 숫자마다 목록의 같은 조건 */
export interface OrderSummary {
  todayDelivery: number
  unchecked: number
  notDispatched: number
  attention: number
}

/** 상태 탭 = 고객 주문 상태(#1085). ALL 은 전체 */
export type OrderTab = 'ALL' | CustomerOrderStatus

export const ORDER_TABS: { value: OrderTab; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'RECEIVED', label: '접수' },
  { value: 'ON_HOLD', label: '보류' },
  { value: 'COMPLETED', label: '완료' },
  { value: 'CANCELLED', label: '취소' },
]

export function parseOrderTab(value: string | null): OrderTab | null {
  return ORDER_TABS.some((t) => t.value === value) ? (value as OrderTab) : null
}

export interface AdminOrderItem {
  name: string
  /** 규격(직접 입력 상품) */
  spec: string | null
  /** 판매 설정(온우림 상품)에 연결되지 않은 직접 입력 상품 */
  direct: boolean
  vendorName: string | null
  quantity: number
  unitPrice: number
  /** 참고 발주가. 직접 입력 상품은 null */
  onurimPrice: number | null
  lineAmount: number
  /** 판매 설정 id(복사 때 같은 상품으로). 직접 입력 상품은 null */
  saleSettingId: number | null
  /** 자체 상품 id(#1099). 자체 상품도 direct=true(온우림 상품 없음) */
  ownProductId: number | null
  /** 줄 id — 발주 확정 때 줄을 가리킨다(#1107) */
  id: number
  /** 보낼 온우림 상품. 직접 입력·자체 상품은 발주 확정 전까지 null */
  onurimProductId: number | null
}

/** 접수 정보(#1079). internalMemo 는 shop 안에서만 — 온우림에 보내지 않는다 */
export interface OrderIntake {
  channel: OrderChannel
  receivedByName: string | null
  eventAt: string | null
  cardMessage: string | null
  vendorMemo: string | null
  internalMemo: string | null
  paymentTerms: PaymentTerms | null
  adjustmentAmount: number
  adjustmentReason: string | null
  /** 배송시간 형식(#1152). 이전 주문은 BY */
  deliveryTimeType: DeliveryTimeType
  deliveryTimeCustom: string | null
  /** 결제조건이 현금영수증일 때만(#1152) */
  cashReceiptType: CashReceiptType | null
  cashReceiptNumber: string | null
}

export interface AdminOrderDetail {
  id: number
  orderNo: string
  status: string
  totalAmount: number
  createdAt: string
  /** 결제 기한(AI flower). 직원 접수 주문은 null */
  expiresAt: string | null
  deliveryAt: string
  ordererName: string
  ordererPhone: string
  receiverName: string
  receiverPhone: string | null
  /** 직원 접수는 장소명만 있고 주소가 없을 수 있다 */
  deliveryAddress: string | null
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
  orderStatus: CustomerOrderStatus
  unchecked: boolean
  checkedAt: string | null
  checkedByName: string | null
  intake: OrderIntake
  /** 연결된 고객(복사 때 같은 고객으로) */
  customerId: number | null
  /** 주문 버전 — 수정 때 돌려보낸다(#1093) */
  version: number
}

/** 고객 주문 상태 변경(#1091) */
export type OrderStatusChange = 'HOLD' | 'RESUME' | 'COMPLETE' | 'CANCEL'

/** 주문 이력 한 줄(#1091) */
export interface OrderHistoryItem {
  at: string
  action: string
  actionLabel: string
  actorName: string | null
  summary: string | null
}

export const ORDER_STATUS_OPTIONS: { value: OrderStatusFilter; label: string }[] = [
  { value: 'ALL', label: '전체 상태' },
  { value: 'PAYMENT_PENDING', label: '결제대기' },
  { value: 'EXPIRED', label: '만료' },
  { value: 'PAID', label: '결제완료' },
  { value: 'ORDERED', label: '발주완료' },
  { value: 'ORDER_FAILED', label: '발주실패' },
  { value: 'NOT_DISPATCHED', label: '미발주' },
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
  NOT_DISPATCHED: { label: '미발주', className: 'bg-gray-100 text-gray-700' },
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

/** 직원 발주 창(#1107). missing = 발주 전에 채워야 할 항목, vendors = 배송 지역 수주사와 판매 가능한 온우림 상품 */
export interface DispatchOptions {
  missing: string[]
  vendors: DispatchVendor[]
  /** 온우림에서 취소돼 다시 발주하는 주문(#1109) */
  redispatch: boolean
  /** 같은 브랜드에서 발주돼 진행 중인 비슷한 주문 — 있으면 확인해야 발주(T-012) */
  liveSimilar: LiveSimilarOrder[]
}

export interface LiveSimilarOrder {
  orderId: number
  orderNo: string
  onurimOrderNumber: string | null
  vendorName: string | null
  /** PENDING·ACCEPTED, 확인 전이면 null */
  progressStatus: string | null
  receiverName: string | null
  placeName: string | null
  deliveryAt: string
  /** 배송시간 형식(#1159) — formatDelivery 로 주문 목록과 같게 표시 */
  deliveryTimeType: DeliveryTimeType
  deliveryTimeCustom: string | null
  itemSummary: string
  /** RECIPIENT·ORDERER_PHONE·PLACE·PRODUCT·RIBBON */
  matched: string[]
}

export interface DispatchVendor {
  companyId: number
  name: string
  products: DispatchProduct[]
}

/** settingId = 판매 설정 id, onurimPrice = 발주가(상품가 + 수주사 수수료) */
export interface DispatchProduct {
  settingId: number
  onurimProductId: number
  name: string
  category: string | null
  onurimPrice: number
}

/** 결제조건(#1138). IMMEDIATE·OTHER 는 이전 값 — 기존 주문 표시만, 새로 고를 수 없다 */
export type PaymentTerms =
  | 'TRANSFER'
  | 'TAX_INVOICE'
  | 'MONTHLY'
  | 'SIMPLE_RECEIPT'
  | 'CASH_RECEIPT'
  | 'CARD'
  | 'IMMEDIATE'
  | 'OTHER'

export const PAYMENT_TERMS_LABEL: Record<PaymentTerms, string> = {
  TRANSFER: '계좌이체(통장입금)',
  TAX_INVOICE: '계산서',
  MONTHLY: '월말거래',
  SIMPLE_RECEIPT: '간이영수증',
  CASH_RECEIPT: '현금영수증',
  CARD: '카드결제',
  IMMEDIATE: '즉시결제(이전)',
  OTHER: '기타(이전)',
}

/** 새로 고를 수 있는 6종(요청서 순서) */
export const SELECTABLE_PAYMENT_TERMS: PaymentTerms[] = [
  'TRANSFER',
  'TAX_INVOICE',
  'MONTHLY',
  'SIMPLE_RECEIPT',
  'CASH_RECEIPT',
  'CARD',
]

export type EventKind = 'FUNERAL' | 'WEDDING' | 'OTHER'

/**
 * 배송시간 형식(#1152). 온우림 주문과 같은 5가지 — 순서·라벨도 온우림 화면과 같다.
 * 3시간이내(수주 승인 + 3시간, 온우림 기준)·직접입력은 시각 없이 배송일만.
 */
export type DeliveryTimeType = 'BY' | 'CEREMONY' | 'EVENT' | 'WITHIN_3H' | 'CUSTOM'

export const DELIVERY_TIME_TYPES: DeliveryTimeType[] = ['BY', 'CEREMONY', 'EVENT', 'WITHIN_3H', 'CUSTOM']

export const DELIVERY_TIME_TYPE_LABEL: Record<DeliveryTimeType, string> = {
  BY: '까지',
  CEREMONY: '예식',
  EVENT: '행사',
  WITHIN_3H: '3시간이내',
  CUSTOM: '직접입력',
}

/** 시·분을 입력받는 형식 */
export function hasDeliveryTime(type: DeliveryTimeType): boolean {
  return type !== 'WITHIN_3H' && type !== 'CUSTOM'
}

/** 직접입력 문구 최대 길이(서버와 같음) */
export const DELIVERY_TIME_CUSTOM_MAX = 100

/**
 * 배송 일정 표시(온우림과 같은 표현): 2026-12-26 10:00까지 / 14:00 예식 / 15:00 행사 / 3시간이내 / 직접입력 문구.
 * withDate=false 면 날짜 없이.
 */
export function formatDelivery(
  at: string | null,
  type: DeliveryTimeType | null | undefined,
  custom: string | null | undefined,
  withDate = true,
): string {
  if (!at) return ''
  const date = at.slice(0, 10)
  const time = at.slice(11, 16)
  const t = type ?? 'BY'
  const tail =
    t === 'BY' ? `${time}까지`
      : t === 'CEREMONY' ? `${time} 예식`
        : t === 'EVENT' ? `${time} 행사`
          : t === 'WITHIN_3H' ? '3시간이내'
            : custom || '직접입력'
  return withDate ? `${date} ${tail}` : tail
}

/** 직원 주문 접수 요청(#1079). 상품 줄은 saleSettingId 가 있으면 판매 상품, 없으면 직접 입력 */
export interface ReceiveOrderBody {
  channel: OrderChannel
  customerId: number | null
  ordererName: string
  ordererPhone: string
  eventKind: EventKind | null
  /** 시각 없는 형식(3시간이내·직접입력)이면 그날 00:00 */
  deliveryAt: string
  deliveryTimeType: DeliveryTimeType
  deliveryTimeCustom: string | null
  placeName: string | null
  deliveryAddress: string | null
  deliveryAddressDetail: string | null
  sido: string | null
  sigungu: string | null
  receiverName: string
  receiverPhone: string | null
  ribbonLeft: string | null
  ribbonRight: string | null
  cardMessage: string | null
  memo: string | null
  vendorMemo: string | null
  internalMemo: string | null
  paymentTerms: PaymentTerms | null
  /** 결제조건이 현금영수증일 때만 */
  cashReceiptType: CashReceiptType | null
  cashReceiptNumber: string | null
  adjustmentAmount: number
  adjustmentReason: string | null
  items: {
    saleSettingId: number | null
    name: string | null
    spec: string | null
    quantity: number
    unitPrice: number | null
    /** 자체 상품 줄(#1099). saleSettingId 와 함께 보내지 않는다 */
    ownProductId: number | null
  }[]
  /** 비슷한 주문 경고를 보고 계속 접수(#1083) */
  duplicateAcknowledged: boolean
}

/** 주문 팝업에서 고른 고객의 거래 정보(#1097). recentPrices 는 참고값 — 단가를 자동으로 바꾸지 않는다 */
export interface IntakeCustomerContext {
  customerId: number
  /** 고객 이름(거래처명). 복사·수정으로 열면 주문자 이름과 다를 수 있다(#1144) */
  customerName: string
  segment: 'PERSONAL' | 'BUSINESS' | 'FLORIST'
  companyName: string | null
  paymentTerms: PaymentTerms | null
  /** 고객 기본 현금영수증(#1152) — 주문에서 현금영수증을 고르면 기본값으로 제안 */
  cashReceiptType: CashReceiptType | null
  cashReceiptNumber: string | null
  memo: string | null
  /** 상태와 관계없이 최근 10건 */
  recentOrders: {
    id: number
    orderNo: string
    createdAt: string
    deliveryAt: string | null
    itemSummary: string
    totalAmount: number
    status: string
    orderStatus: CustomerOrderStatus | null
  }[]
  /** 결제대기·만료·취소 제외. 판매 상품은 saleSettingId, 자체 상품은 ownProductId, 직접 입력은 이름+규격 기준 가장 최근 단가 */
  recentPrices: {
    saleSettingId: number | null
    ownProductId: number | null
    name: string
    spec: string | null
    unitPrice: number
    orderedAt: string
    orderNo: string
  }[]
  /** 주문자 추천(#1142·#1144): 대표번호, 등록 연락처, 지난 주문 주문자(최근 순, 번호 중복 제거). 최대 20개 */
  senders: SenderSuggestion[]
}

/** 주문자 추천 한 줄. phone 은 숫자만. PRIMARY: 고객 대표번호, CONTACT: 고객 상세에 등록한 연락처, ORDER: 지난 주문 */
export interface SenderSuggestion {
  name: string
  phone: string
  source: 'PRIMARY' | 'CONTACT' | 'ORDER'
}

export interface IntakeCustomer {
  id: number
  name: string
  phone: string
  type: 'GUEST' | 'MEMBER'
  lastOrderAt: string | null
  /** 거래처 정보(#1095) */
  segment: 'PERSONAL' | 'BUSINESS' | 'FLORIST'
  companyName: string | null
}

export interface IntakeProduct {
  saleSettingId: number
  name: string
  category: string | null
  vendorName: string | null
  salePrice: number | null
  /** 참고 발주가(온우림 금액) */
  onurimPrice: number
  /** 고객 화면 노출 여부 — 숨긴 상품도 직원은 접수할 수 있다 */
  displayed: boolean
}

/** 신규 주문 팝업 자체 상품(#1099). 사용 중인 상품만 */
export interface IntakeOwnProduct {
  ownProductId: number
  code: string | null
  name: string
  /** 카테고리 이름(근조화환 등) */
  category: string
  spec: string | null
  salePrice: number
  /** 대표 사진(#1103). 없으면 null */
  photoUrl: string | null
}

export type DuplicateField = 'RECIPIENT' | 'ORDERER_PHONE' | 'PLACE' | 'PRODUCT' | 'RIBBON'

export const DUPLICATE_FIELD_LABEL: Record<DuplicateField, string> = {
  RECIPIENT: '받는 분',
  ORDERER_PHONE: '주문자 전화',
  PLACE: '배송지',
  PRODUCT: '상품',
  RIBBON: '리본 문구',
}

/** 비슷한 주문 후보(#1083). 저장 응답 409 SHOP_ORDER_020 의 candidates */
export interface DuplicateCandidate {
  orderId: number
  orderNo: string
  channel: OrderChannel
  ordererName: string
  ordererPhone: string
  receiverName: string
  receiverPhone: string | null
  placeName: string | null
  deliveryAddress: string | null
  deliveryAt: string
  ribbonRight: string | null
  itemSummary: string
  totalAmount: number
  matched: DuplicateField[]
}

/** 온우림 배송완료 사진(#1123). type: STORE(매장)·SITE(현장), sentToCustomer: 수주사가 고객 발송용으로 고른 사진 */
/** 발주(온우림 참조번호)별 배송완료 사진(#1193). onurimOrderNumber 는 지금 연결된 발주(current)만 있다 */
export interface DeliveryPhotoGroup {
  ref: string
  current: boolean
  onurimOrderNumber: string | null
  photos: DeliveryPhoto[]
}

export interface DeliveryPhoto {
  id: number
  url: string
  type: 'STORE' | 'SITE' | string
  sentToCustomer: boolean
  uploadedAt: string | null
}

/** 발주된 주문 배송지 수정 결과(#1196). vendorAccepted 면 꽃집에 전화로도 알려야 한다 */
export interface ChangeDeliveryResult {
  order: AdminOrderDetail
  changes: string[]
  vendorAccepted: boolean
}
