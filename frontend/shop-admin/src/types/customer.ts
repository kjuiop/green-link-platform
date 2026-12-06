import type { AdminOrderRow } from './order'

export type CustomerType = 'GUEST' | 'MEMBER'
export type CustomerTypeFilter = 'ALL' | CustomerType

export const CUSTOMER_TYPE_OPTIONS: { value: CustomerTypeFilter; label: string }[] = [
  { value: 'ALL', label: '전체 고객' },
  { value: 'GUEST', label: '비회원' },
  { value: 'MEMBER', label: '회원' },
]

export const CUSTOMER_TYPE_LABEL: Record<string, { label: string; className: string }> = {
  GUEST: { label: '비회원', className: 'bg-gray-100 text-gray-700' },
  MEMBER: { label: '회원', className: 'bg-emerald-100 text-emerald-700' },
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
  /** 최근 주문 20건(결제 전·만료 포함) */
  orders: AdminOrderRow[]
}

export type PointTransactionType = 'EARN' | 'USE' | 'USE_CANCEL' | 'EXPIRE' | 'ADJUST'

export const POINT_TYPE_LABEL: Record<PointTransactionType, string> = {
  EARN: '배송 완료 적립',
  USE: '주문에 사용',
  USE_CANCEL: '사용 취소',
  EXPIRE: '소멸',
  ADJUST: '관리자 조정',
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
}

export const POINT_REASON_MAX = 200
