export type AdminRole = 'SUPER_ADMIN' | 'PARTNER_ADMIN' | 'BRAND_ADMIN'
export type CompanyType = 'ORDERING' | 'VENDOR' | 'BOTH'

const ROLE_KEY = 'adminRole'
const COMPANY_TYPE_KEY = 'companyType'

function read(key: string): string | null {
  return typeof window === 'undefined' ? null : localStorage.getItem(key)
}

export function saveSession(role: string | null | undefined, companyType: string | null | undefined): void {
  localStorage.removeItem('role')
  if (role) localStorage.setItem(ROLE_KEY, role)
  else localStorage.removeItem(ROLE_KEY)
  if (companyType) localStorage.setItem(COMPANY_TYPE_KEY, companyType)
  else localStorage.removeItem(COMPANY_TYPE_KEY)
}

export function clearSession(): void {
  localStorage.removeItem('role')
  localStorage.removeItem(ROLE_KEY)
  localStorage.removeItem(COMPANY_TYPE_KEY)
}

export function getAdminRole(): AdminRole | null {
  return read(ROLE_KEY) as AdminRole | null
}

export function getCompanyType(): CompanyType | null {
  return read(COMPANY_TYPE_KEY) as CompanyType | null
}

export function isSuperAdmin(): boolean {
  return getAdminRole() === 'SUPER_ADMIN'
}

function isCompanyAdmin(): boolean {
  const role = getAdminRole()
  return role === 'PARTNER_ADMIN' || role === 'BRAND_ADMIN'
}

/** 발주 능력: 슈퍼관리자이거나 파트너·브랜드 관리자의 회사 유형이 ORDERING/BOTH */
export function canOrder(): boolean {
  if (isSuperAdmin()) return true
  if (!isCompanyAdmin()) return false
  const type = getCompanyType()
  return type === 'ORDERING' || type === 'BOTH'
}

/** 수주 능력: 파트너·브랜드 관리자의 회사 유형이 VENDOR/BOTH (슈퍼관리자는 수주 관점이 아님) */
export function canReceive(): boolean {
  if (!isCompanyAdmin()) return false
  const type = getCompanyType()
  return type === 'VENDOR' || type === 'BOTH'
}

/** 수주 능력만 있는 사용자 (발주 불가) */
export function isVendorOnly(): boolean {
  return canReceive() && !canOrder()
}

/** 로그인한 회사 ID (로그인 응답의 vendorId 필드에 저장됨) */
export function getMyCompanyId(): string | null {
  return read('vendorId')
}

/**
 * 이 주문을 수주 관점으로 보는지 여부. 수주 전용 사용자는 항상 수주 관점이고,
 * 수발주(BOTH) 사용자는 자기 회사가 배정된 수주사인 주문만 수주 관점이다. (백엔드 OrderController.isVendorFor와 동일)
 */
export function isVendorSideOf(order: { vendorId?: string | null }): boolean {
  if (!canReceive()) return false
  if (!canOrder()) return true
  const mine = getMyCompanyId()
  return mine !== null && order.vendorId != null && String(order.vendorId) === mine
}

/** 설정 화면 등 발주사 단위 기능에서 쓰는 구분: 슈퍼관리자 / 발주 가능 파트너 / 수주 전용 파트너 */
export function getViewRole(): 'SUPER_ADMIN' | 'ORDERING' | 'VENDOR' | '' {
  if (isSuperAdmin()) return 'SUPER_ADMIN'
  if (canOrder()) return 'ORDERING'
  if (canReceive()) return 'VENDOR'
  return ''
}

/** JWT 의 exp(초)가 지났는지. 형식을 읽을 수 없는 토큰도 만료로 본다. (#1177) */
export function isTokenExpired(token: string, nowMs: number = Date.now()): boolean {
  try {
    const payload = token.split('.')[1]
    if (!payload) return true
    const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(payload.length / 4) * 4, '='))
    const exp = JSON.parse(json).exp
    if (typeof exp !== 'number') return true
    return exp * 1000 <= nowMs
  } catch {
    return true
  }
}

/**
 * 로그인 상태인지. 토큰이 있고, 만료되지 않았고, 현재 버전 세션(adminRole 있음)이어야 한다.
 * 이전 버전 토큰으로 로그인된 세션(adminRole 없음)은 재로그인이 필요하다.
 */
export function hasCurrentSession(): boolean {
  const token = read('accessToken')
  return token !== null && read(ROLE_KEY) !== null && !isTokenExpired(token)
}

/** 로그인 정보를 모두 지운다. (로그아웃·만료) */
export function clearAuth(): void {
  localStorage.removeItem('accessToken')
  clearSession()
}

/**
 * 로그인 후 돌아갈 경로로 써도 되는 값인지. 같은 사이트 경로만 허용해 외부 주소로 보내는 데 악용되지 않게 한다. (#1177)
 * 브라우저와 같은 방식으로 해석해(탭·줄바꿈 제거, '\' → '/') origin 이 같을 때만 경로를 돌려준다.
 * '//evil.com', '/\evil.com', '/\t/evil.com' 처럼 다른 호스트로 해석되는 값과 로그인 화면 자신은 제외한다.
 */
export function safeRedirectPath(value: string | null | undefined): string | null {
  if (typeof window === 'undefined' || !value || !value.startsWith('/')) return null
  let url: URL
  try {
    url = new URL(value, window.location.origin)
  } catch {
    return null
  }
  if (url.origin !== window.location.origin) return null
  if (url.pathname === '/login' || url.pathname.startsWith('/login/')) return null
  return url.pathname + url.search + url.hash
}

/** 로그인 정보를 지우고 로그인 화면으로 보낸다. 지금 경로를 redirect 로 넘겨 로그인 후 돌아오게 한다. */
export function redirectToLogin(): void {
  if (typeof window === 'undefined') return
  clearAuth()
  const current = safeRedirectPath(window.location.pathname + window.location.search)
  window.location.replace(current ? `/login?redirect=${encodeURIComponent(current)}` : '/login')
}
