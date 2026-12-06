import type { AccessStatus, Session, ShopRole } from '@/types/auth'

const KEY = 'shopAdminSession'
const ROLES: ShopRole[] = ['SUPER_ADMIN', 'PARTNER_ADMIN', 'BRAND_ADMIN']
const ACCESS_STATUSES: AccessStatus[] = ['APPROVED', 'PENDING', 'REJECTED', 'NONE', 'SITE_DISABLED', 'SUSPENDED']
export const SESSION_EVENT = 'shop-admin-session'

export function readSessionRaw(): string | null {
  return localStorage.getItem(KEY)
}

// 곧 만료될 토큰으로 화면을 그렸다가 바로 401 로 튕기지 않도록 둔 여유
const EXPIRY_LEEWAY_MS = 30_000

type TokenTimes = { iat?: unknown; exp?: unknown }

function readTokenTimes(token: string | undefined): TokenTimes | null {
  const payload = token?.split('.')[1]
  if (!payload) return null
  try {
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, '='))) as TokenTimes
  } catch {
    return null
  }
}

/**
 * 토큰 만료 여부만 본다(서명 검증은 서버). 형식이 깨졌으면 만료로 본다.
 * receivedAt(받은 로컬 시각)이 있으면 받은 시각 + 토큰 수명(exp - iat)으로 판단해 PC 시계가 틀려도 맞게 본다.
 */
export function isTokenExpired(token: string | undefined, receivedAt?: number, now = Date.now()): boolean {
  const times = readTokenTimes(token)
  if (!times || typeof times.exp !== 'number') return true
  const expiresAt =
    typeof receivedAt === 'number' && typeof times.iat === 'number'
      ? receivedAt + (times.exp - times.iat) * 1000
      : times.exp * 1000
  return expiresAt <= now + EXPIRY_LEEWAY_MS
}

/**
 * 저장된 세션을 읽는다. 토큰이 만료된 세션은 없는 것으로 본다 — 브라우저를 오래 닫아 두었다가 열 때
 * 화면을 먼저 그렸다가 401 로 로그인에 튕기지 않게 한다.
 */
export function parseSession(raw: string | null): Session | null {
  if (!raw) return null
  try {
    const parsed = JSON.parse(raw) as (Partial<Session> & { receivedAt?: number }) | null
    if (!parsed || typeof parsed !== 'object') return null
    if (parsed.role === undefined || (parsed.role !== null && !ROLES.includes(parsed.role))) return null
    if (parsed.companyId === undefined) return null
    if (!parsed.accessStatus || !ACCESS_STATUSES.includes(parsed.accessStatus)) return null
    if (isTokenExpired(parsed.accessToken, parsed.receivedAt)) return null
    return parsed as Session
  } catch {
    return null
  }
}

export function getSession(): Session | null {
  if (typeof window === 'undefined') return null
  return parseSession(readSessionRaw())
}

export function setSession(session: Session) {
  // 받은 로컬 시각을 함께 저장해 만료 판단이 PC 시계와 무관하게 한다
  localStorage.setItem(KEY, JSON.stringify({ ...session, receivedAt: Date.now() }))
  window.dispatchEvent(new Event(SESSION_EVENT))
}

export function clearSession() {
  localStorage.removeItem(KEY)
  window.dispatchEvent(new Event(SESSION_EVENT))
}
