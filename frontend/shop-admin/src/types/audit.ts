import type { ShopRole } from './auth'

export interface AuditLogItem {
  id: number
  at: string
  actorAdminId: number | null
  actorLoginId: string | null
  actorName: string | null
  actorRole: ShopRole | null
  companyId: number | null
  brandId: number | null
  action: string
  actionLabel: string
  targetType: string | null
  targetId: string | null
  targetLabel: string | null
  summary: string | null
  ip: string | null
}

export interface AuditLogPage {
  items: AuditLogItem[]
  total: number
  page: number
  size: number
  actions: { value: string; label: string }[]
}

export const AUDIT_ROLE_LABEL: Record<ShopRole, string> = {
  SUPER_ADMIN: '슈퍼',
  PARTNER_ADMIN: '파트너',
  BRAND_ADMIN: '브랜드',
}

export const AUDIT_TARGET_LABEL: Record<string, string> = {
  MEMBER: '관리자',
  BRAND: '브랜드',
  MENU: '메뉴',
  SITE_SETTING: '사이트 설정',
  AI_SETTING: 'AI 설정',
  ONURIM_APPLICATION: '온우림 이용 신청',
  SALE_SETTING: '판매 상품',
  CUSTOMER: '고객',
  ORDER: '주문',
}
