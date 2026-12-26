export type EventKind = 'FUNERAL' | 'WEDDING' | 'OTHER'
export type EventSource = 'PASTE' | 'MANUAL' | 'REGION'
export type MissingField = 'venueName' | 'address' | 'scheduledAt' | 'targetName'
export type SlotKey = 'venueName' | 'region' | 'address' | 'scheduledAt' | 'targetName' | 'receiverName'
export type ProductCategory = 'MEMORIAL' | 'ANNIVERSARY' | 'RICE_WREATH' | 'FLOWER'

export interface ScheduleCandidate {
  label: string
  value: string
  evidence: string
}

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
  /** 화환 받는 분(온우림 필수). 대화에서 묻는다. 예전 draft 에는 없을 수 있다 */
  receiverName?: string
  /** 홈 '자주 쓰는 말' 버튼으로 행사 종류를 정하고 시작(대화에서 종류를 다시 묻지 않음) */
  kindPreset?: boolean
  missingFields: MissingField[]
  evidence: Partial<Record<SlotKey, string>>
  scheduleCandidates: ScheduleCandidate[]
}

export type ReadStatus = 'READ' | 'PARTIAL' | 'FAILED'

export interface ReadInput {
  text: string
}

/**
 * LINK_UNREADABLE: 링크를 가져오지 못했거나 페이지에서 읽을 내용이 없음 → 문구 붙여넣기·직접 입력 안내
 * NOT_EVENT: 부고·청첩과 무관한 글 → 문구·링크 붙여넣기·직접 입력 안내
 */
export type ReadFailure = 'LINK_UNREADABLE' | 'NOT_EVENT'

export interface ReadResult {
  event: EventInfo
  status: ReadStatus
  failureReason: ReadFailure | null
}

export interface Region {
  sido: string
  sigungu: string
}

/** 장소 검색 후보(카카오 로컬). 고르면 주소·시도·시군구를 채운다. */
export interface PlaceOption {
  name: string
  address: string
  roadAddress: string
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

export interface VendorStats {
  totalDeliveries: number
  onTimeRate: number | null
  avgAcceptMinutes: number | null
  accuracyRate: number | null
  /** 최소 몇 시간 전 주문이 필요한지. 배송 기록이 아직 없으면 null */
  minLeadHours: number | null
}

export interface VendorPhoto {
  id: string
  productName: string
  category: ProductCategory
  deliveredAt: string
  imageUrl: string | null
}

export interface Vendor extends VendorSummary {
  regions: Region[]
  minPrice: number
  products: Product[]
  stats: VendorStats
  recentPhotos: VendorPhoto[]
}

export type PreferenceKey = 'PRICE' | 'ON_TIME' | 'ACCURACY' | 'FAST_ACCEPT' | 'URGENT'

export interface Preference {
  priorities: PreferenceKey[]
  budget: number | null
  category: ProductCategory | 'ALL'
  excluded?: string[]
}

export interface AlternativePick {
  vendorId: string
  tag: string
  line: string
}

export interface VendorChatMessage {
  id: string
  role: 'user' | 'ai'
  text: string
  lines?: string[]
  topId?: string
  alternatives?: AlternativePick[]
  notes?: string[]
}

export interface VendorChat {
  preference: Preference
  messages: VendorChatMessage[]
}

export interface OrderForm {
  ribbonLeft: string
  ribbonRight: string
  senderName: string
  senderPhone: string
  memo: string
  /** 배송 장소 이름(예: 서울아산병원 장례식장) */
  placeName: string
  address: string
  /** 호실·빈소 등 */
  addressDetail: string
  /** yyyy-MM-ddTHH:mm */
  deliveryAt: string
  receiverName: string
  /** 선택. 적으면 배송 완료 사진을 받는 분께도 보낸다 */
  receiverPhone: string
}

/** 고객용 진행 단계(shop 이 온우림 상태를 단순화). 거절·취소·발주 실패는 CHECKING */
export type OrderProgress = 'PAYMENT_PENDING' | 'EXPIRED' | 'PAID' | 'WAITING' | 'PREPARING' | 'DELIVERED' | 'CHECKING'

/** shop 주문 상태 */
export type OrderStatus = 'PAYMENT_PENDING' | 'EXPIRED' | 'PAID' | 'ORDERED' | 'ORDER_FAILED'

export interface SenderInfo {
  name: string
  phone: string
}

export type Gender = 'FEMALE' | 'MALE'

export interface Member {
  id: string
  nickname: string
  name: string
  phone: string | null
  ribbonLeft: string
  /** 선택 정보: 선택 정보 수집에 동의한 회원만 있다. */
  gender?: Gender
  ageRange?: string
  birthday?: string // MMDD
  birthyear?: string // YYYY
  marketingAgreed?: boolean
  /** 광고 수신에 동의한 시각(ISO). 철회했으면 없음 */
  marketingAgreedAt?: string
  /** 선택 정보 수집에 동의했는지 */
  optionalAgreed?: boolean
  /** 아이디·비밀번호가 있는지(false 면 카카오로만 가입 → 비밀번호 변경 없음) */
  hasPassword?: boolean
}

export interface Order {
  orderNo: string
  createdAt: string
  event: EventInfo
  form: OrderForm
  vendorId: string
  vendorName: string
  vendorPhone: string
  productId: string
  productName: string
  amount: number
  status: OrderStatus
  /** 결제 대기 주문의 결제 기한 */
  expiresAt?: string
  /** 서버에서 확인한 진행 단계·시각(조회했을 때만) */
  progress?: OrderProgress
  acceptedAt?: string | null
  completedAt?: string | null
  memberId?: string
  /** 배송이 끝나면 적립될 예정 포인트(화면 계산, 실제 적립은 서버가 배송 완료 때) */
  earnedPoints?: number
}

export type PointTransactionType =
  | 'EARN'
  | 'USE'
  | 'USE_CANCEL'
  | 'EXPIRE'
  | 'ADJUST'
  | 'ORDER_EARN'
  | 'ORDER_EARN_CANCEL'
  | 'ORDER_EARN_ADJUST'

export interface PointItem {
  id: number
  type: PointTransactionType
  amount: number
  balanceAfter: number
  orderNo: string | null
  reason: string | null
  createdAt: string
}

export interface PointSummary {
  balance: number
  /** 결제됐고 배송 전인 주문의 적립 예정 합 */
  pending: number
  items: PointItem[]
}

export interface CreateOrderInput {
  event: EventInfo
  vendor: VendorSummary
  product: Product
  form: OrderForm
}
