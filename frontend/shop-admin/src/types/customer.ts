import type { AdminOrderRow, PaymentTerms } from './order'

/** 회원 여부(GUEST·MEMBER)는 쇼핑몰 로그인용 값이라 관리 화면에는 보이지 않는다(#1138) */
export type CustomerType = 'GUEST' | 'MEMBER'

/**
 * 거래처 구분(#1095). 개인·기업만 고른다(#1138).
 * FLORIST 는 1138 SQL 실행 전 남은 이전 값 — 기업으로 보여준다.
 */
export type CustomerSegment = 'PERSONAL' | 'BUSINESS' | 'FLORIST'
export type CustomerSegmentFilter = 'ALL' | 'PERSONAL' | 'BUSINESS'

export const CUSTOMER_SEGMENTS: CustomerSegment[] = ['PERSONAL', 'BUSINESS']

export const CUSTOMER_SEGMENT_LABEL: Record<string, { label: string; className: string }> = {
  PERSONAL: { label: '개인', className: 'bg-gray-100 text-gray-700' },
  BUSINESS: { label: '기업', className: 'bg-blue-100 text-blue-700' },
  FLORIST: { label: '기업', className: 'bg-blue-100 text-blue-700' },
}

export const CUSTOMER_SEGMENT_OPTIONS: { value: CustomerSegmentFilter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'PERSONAL', label: '개인' },
  { value: 'BUSINESS', label: '기업' },
]

/** 현금영수증 구분(#1138): 소득공제는 휴대폰, 지출증빙은 사업자번호 */
export type CashReceiptType = 'INCOME_DEDUCTION' | 'EXPENSE_PROOF'

export const CASH_RECEIPT_TYPE_LABEL: Record<CashReceiptType, string> = {
  INCOME_DEDUCTION: '소득공제',
  EXPENSE_PROOF: '지출증빙',
}

/** 거래처 정보(서버 길이 제한과 같음) */
export const CUSTOMER_FIELD_MAX = {
  name: 50,
  companyName: 100,
  contactName: 50,
  email: 100,
  bizAddress: 200,
  bizAddressDetail: 100,
  bizType: 50,
  bizItem: 50,
} as const

export interface AdminCustomerProfile {
  segment: CustomerSegment
  companyName: string | null
  contactName: string | null
  /** 숫자 10자리 */
  bizNo: string | null
  email: string | null
  paymentTerms: PaymentTerms | null
  /** 사업장 우편번호(숫자 5자리)·주소·상세주소·업태·종목(#1138) */
  postalCode: string | null
  bizAddress: string | null
  bizAddressDetail: string | null
  bizType: string | null
  bizItem: string | null
  /** 결제조건이 현금영수증일 때만 */
  cashReceiptType: CashReceiptType | null
  cashReceiptNumber: string | null
  updatedByName: string | null
  updatedAt: string | null
}

/** 등록·수정 본문. phone 은 등록 때만 쓴다 */
export interface CustomerProfileInput {
  phone?: string
  name: string
  segment: CustomerSegment
  companyName: string
  contactName: string
  bizNo: string
  email: string
  paymentTerms: PaymentTerms | null
  postalCode: string
  bizAddress: string
  bizAddressDetail: string
  bizType: string
  bizItem: string
  cashReceiptType: CashReceiptType | null
  cashReceiptNumber: string
}

export interface CustomerDuplicateItem {
  id: number
  name: string
  phone: string
  segment: CustomerSegment
  companyName: string | null
  bizNo: string | null
}

/** samePhone 이 있으면 등록할 수 없다 — sameBizNo 는 경고만 */
export interface CustomerDuplicates {
  samePhone: CustomerDuplicateItem | null
  sameBizNo: CustomerDuplicateItem[]
}

/** 회원 가입 방식(비회원은 null) */
export type LoginMethod = 'ID' | 'KAKAO' | 'ID_KAKAO'

export const LOGIN_METHOD_LABEL: Record<LoginMethod, string> = {
  ID: '아이디',
  KAKAO: '카카오',
  ID_KAKAO: '아이디·카카오',
}

/** 메모 최대 길이(서버와 같음) */
export const CUSTOMER_MEMO_MAX = 1000

export interface AdminCustomerRow {
  id: number
  type: string
  name: string
  /** 숫자만 */
  phone: string
  /** 결제 완료 이후 주문 수·금액 */
  orderCount: number
  paidAmount: number
  lastOrderAt: string | null
  createdAt: string
  /** 메모 첫 줄(없으면 null) */
  memoPreview: string | null
  loginMethod: LoginMethod | null
  /** 마지막 탈퇴 시각(재가입해도 남음) */
  withdrawnAt: string | null
  segment: CustomerSegment
  companyName: string | null
  /** 고객 기본 적립률 %(#1207). null = 미설정(0% 로 계산하지만 명시 0% 와 구분) */
  defaultPointRate: number | null
  /** 보유 포인트 */
  pointBalance: number
}

export interface AdminCustomerPage {
  items: AdminCustomerRow[]
  total: number
  page: number
  size: number
}

export interface AdminCustomerDetail {
  id: number
  type: string
  name: string
  phone: string
  orderCount: number
  paidAmount: number
  lastOrderAt: string | null
  createdAt: string
  memo: string | null
  memoUpdatedByName: string | null
  memoUpdatedAt: string | null
  /** 회원 정보(비회원이면 null·false). 선택 정보(성별·연령대·생일)는 받지 않는다 */
  loginMethod: LoginMethod | null
  loginId: string | null
  joinedAt: string | null
  marketingAgreed: boolean
  marketingAgreedAt: string | null
  /** 마지막 탈퇴 시각(재가입해도 남음) */
  withdrawnAt: string | null
  profile: AdminCustomerProfile
  /** 최근 주문 20건(결제 전·만료 포함) */
  orders: AdminOrderRow[]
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

export const POINT_TYPE_LABEL: Record<PointTransactionType, string> = {
  EARN: '배송 완료 적립',
  USE: '주문에 사용',
  USE_CANCEL: '사용 취소',
  EXPIRE: '소멸',
  ADJUST: '관리자 조정',
  ORDER_EARN: '주문 적립',
  ORDER_EARN_CANCEL: '적립 취소·환수',
  ORDER_EARN_ADJUST: '적립 차액 조정',
}

export interface AdminPointItem {
  id: number
  type: PointTransactionType
  amount: number
  balanceAfter: number
  orderNo: string | null
  reason: string | null
  adminName: string | null
  createdAt: string
}

export interface AdminPointSummary {
  balance: number
  /** 결제됐고 배송 전인 회원 주문의 적립 예정 합(원장 밖 계산) */
  pending: number
  /** 최근 100건 */
  items: AdminPointItem[]
  /** 누적 합계(#1207): 적립·사용·취소/환수·관리자 조정 */
  totals: { earned: number; used: number; cancelled: number; adjusted: number } | null
}

export const POINT_REASON_MAX = 200

/** 고객 연락처(#1142). 회사 공용 계정의 담당자·번호 — 주문자 추천에 먼저 보인다. phone 은 숫자만 */
export interface CustomerContact {
  id: number
  name: string
  phone: string
  memo: string | null
  updatedAt: string
}

export interface CustomerContactInput {
  name: string
  phone: string
  memo: string
}

export const CUSTOMER_CONTACT_NAME_MAX = 50
export const CUSTOMER_CONTACT_MEMO_MAX = 100
export const CUSTOMER_CONTACT_LIMIT = 50

/** 고객 추가 정보(#1220). 예전 프로그램에서 옮겨 온 항목 — 나중에 홈페이지와 연동 */
export interface CustomerExtras {
  legacyNo: string | null
  groupCode: string | null
  ceoName: string | null
  department: string | null
  jobTitle: string | null
  tel: string | null
  workPostalCode: string | null
  workAddress: string | null
  homePostalCode: string | null
  homeAddress: string | null
  orderer: string | null
  birthDate: string | null
  anniversary: string | null
  bizName: string | null
  legacyRegisteredOn: string | null
  legacyOrderCount: number | null
  senderNames: string[]
}

export const CUSTOMER_SENDER_LIMIT = 30

/** 엑셀 가져오기 미리보기(#1220) */
export interface ImportFieldChange {
  rowNo: number | null
  field: string
  before: string | null
  after: string | null
  action: 'FILLED' | 'OVERWRITTEN' | 'KEPT'
}

export interface CustomerImportPreview {
  token: string
  totalRows: number
  customers: number
  newCustomers: number
  existingCustomers: number
  mergedRows: number
  errorRows: number
  warningCount: number
  pointsTotal: number
  segmentValues: { value: string; count: number; suggested: 'PERSONAL' | 'BUSINESS' }[]
  errors: { rowNo: number; message: string }[]
  warnings: { rowNo: number; message: string }[]
  merges: { phone: string; name: string; rows: number[]; existingCustomerId: number | null; changes: ImportFieldChange[] }[]
}

export interface CustomerImportChunkResult {
  offset: number
  processed: number
  created: number
  merged: number
  unchanged: number
  pointsGranted: number
  nextOffset: number
  total: number
}
