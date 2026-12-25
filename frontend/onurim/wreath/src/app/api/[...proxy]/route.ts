import { NextRequest, NextResponse } from 'next/server'
import { SESSION_COOKIE, SESSION_MAX_AGE, newSessionId, signSession, verifySession } from '@/lib/server/session'
import { MEMBER_COOKIE, MEMBER_MAX_AGE, memberCookieOptions } from '@/lib/server/memberCookie'
import { BACKEND_URL } from '@/lib/server/backend'

// 브라우저는 같은 오리진 /api/shop/... 만 호출하고, 이 라우트가 shop-api 로 넘긴다(CORS·시크릿 노출 없음).
// shop-admin 프록시와 같은 방식이지만 앱 간 코드 공유는 하지 않는다(README).

// 이 앱이 실제로 쓰는 경로만 통과시킨다. 공개 프록시가 shop-api 의 다른 API(로그인·주문 등)로 가는 통로가 되지 않게 한다.
// 새 API 를 쓰게 되면 여기에 추가한다.
const ALLOWED_ROUTES: { method: string; path: RegExp }[] = [
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/ai\/read-event$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/ai\/read-event-image$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/ai\/interpret$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/conversations\/[0-9a-f-]{36}\/messages$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/places\/search$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/phone-verifications$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/phone-verifications\/confirm$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/customers\/(signup|login|password-reset)$/ },
  { method: 'GET', path: /^shop\/brands\/[a-z0-9-]+\/customers\/me(\/(orders|points|senders))?$/ },
  { method: 'PATCH', path: /^shop\/brands\/[a-z0-9-]+\/customers\/me$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/customers\/me\/(password|phone|withdraw)$/ },
  { method: 'GET', path: /^shop\/brands\/[a-z0-9-]+\/regions$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/orders$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/orders\/lookup$/ },
  { method: 'GET', path: /^shop\/brands\/[a-z0-9-]+\/payment-config$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/orders\/[A-Za-z0-9-]{1,40}\/payment\/confirm$/ },
  { method: 'GET', path: /^shop\/brands\/[a-z0-9-]+\/vendors$/ },
]

// authorization 은 브라우저가 보낸 값을 버리고 회원 쿠키로만 만든다
/** 회원 내 정보 조회 경로 */
const MEMBER_ME = /^shop\/brands\/[^/]+\/customers\/me$/

const SKIP_REQUEST_HEADERS = ['host', 'connection', 'origin', 'cookie', 'authorization', 'x-shop-client-ip', 'x-shop-proxy-secret', 'x-shop-client-session']
// 로그인·가입·비밀번호·휴대폰 변경(지금 기기용 새 토큰) 응답의 accessToken 을 쿠키로 옮기는 경로
const ISSUES_MEMBER_TOKEN = /^shop\/brands\/[a-z0-9-]+\/customers\/(signup|login|me\/password|me\/phone)$/
const MEMBER_ONLY = /^shop\/brands\/[a-z0-9-]+\/customers\/me(\/(orders|points|senders|password|phone|withdraw))?$/
// 탈퇴에 성공하면 회원 쿠키를 지운다
const WITHDRAW = /^shop\/brands\/[a-z0-9-]+\/customers\/me\/withdraw$/
// fetch가 본문을 이미 해제하므로 인코딩·길이 헤더를 그대로 넘기면 브라우저가 본문을 잘못 해석한다
const SKIP_RESPONSE_HEADERS = ['transfer-encoding', 'connection', 'content-encoding', 'content-length', 'set-cookie']

async function handler(
  request: NextRequest,
  { params }: { params: Promise<{ proxy: string[] }> },
): Promise<NextResponse> {
  const { proxy } = await params
  const path = proxy.join('/')
  if (!ALLOWED_ROUTES.some((r) => r.method === request.method && r.path.test(path))) {
    return new NextResponse('Not found', { status: 404 })
  }
  // 로그인 확인(내 정보)인데 회원 쿠키가 없으면 shop-api 를 부르지 않고 비회원(204)으로 답한다.
  // 비회원 방문마다 401 이 콘솔 오류로 찍히고 shop-api 요청이 하나 더 가던 것을 없앤다
  if (request.method === 'GET' && MEMBER_ME.test(path) && !request.cookies.get(MEMBER_COOKIE)?.value) {
    return new NextResponse(null, { status: 204 })
  }
  const url = `${BACKEND_URL}/api/${proxy.map(encodeURIComponent).join('/')}${request.nextUrl.search}`

  const headers = new Headers()
  request.headers.forEach((value, key) => {
    if (!SKIP_REQUEST_HEADERS.includes(key.toLowerCase())) headers.set(key, value)
  })

  // 백엔드는 마지막 hop(=Vercel 서버 IP)만 보므로, 읽기 한도(IP당 시간당 횟수)용 실제 사용자 IP를 공유 시크릿과 함께 전달한다.
  // 시크릿이 비어 있으면 백엔드가 이 헤더를 믿지 않아 모든 사용자가 Vercel IP 하나의 한도를 나눠 쓰게 된다.
  const secret = process.env.SHOP_PROXY_SECRET ?? ''
  const clientIp = request.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || request.headers.get('x-real-ip') || ''
  if (clientIp) {
    headers.set('X-Shop-Client-Ip', clientIp)
    headers.set('X-Shop-Proxy-Secret', secret)
  }

  // 브라우저별 AI 호출 한도용 쿠키. 서명이 맞으면 그대로, 없거나 틀리면 새로 발급한다.
  // 시크릿이 없으면 발급하지 않고 IP 한도만 적용된다(백엔드가 헤더를 믿지 않음).
  const verifiedSession = verifySession(request.cookies.get(SESSION_COOKIE)?.value, secret)
  const sessionId = verifiedSession ?? (secret ? newSessionId() : null)
  if (sessionId) {
    headers.set('X-Shop-Client-Session', sessionId)
    headers.set('X-Shop-Proxy-Secret', secret)
  }

  // 회원 토큰(httpOnly 쿠키)이 있으면 shop-api 에 회원으로 보낸다(주문을 회원에 연결, 내 정보·내 주문)
  const memberToken = request.cookies.get(MEMBER_COOKIE)?.value
  if (memberToken) headers.set('Authorization', `Bearer ${memberToken}`)

  const body = request.method !== 'GET' && request.method !== 'HEAD' ? await request.arrayBuffer() : undefined

  let res: Response
  try {
    res = await fetch(url, { method: request.method, headers, body })
  } catch {
    return new NextResponse('Backend unreachable', { status: 503 })
  }

  const resHeaders = new Headers()
  res.headers.forEach((value, key) => {
    if (!SKIP_RESPONSE_HEADERS.includes(key.toLowerCase())) resHeaders.set(key, value)
  })

  let response: NextResponse
  if (res.ok && ISSUES_MEMBER_TOKEN.test(path)) {
    // 토큰은 화면에 주지 않고 httpOnly 쿠키로만 둔다
    const data = (await res.json()) as { accessToken?: string; member?: unknown }
    response = NextResponse.json({ member: data.member ?? null }, { status: res.status })
    if (data.accessToken) {
      response.cookies.set(MEMBER_COOKIE, data.accessToken, { ...memberCookieOptions, maxAge: MEMBER_MAX_AGE })
    }
  } else {
    // 만료·무효 토큰이면 쿠키도 지운다(현재 비밀번호가 틀린 401 은 제외), 탈퇴에 성공해도 지운다.
    // 본문을 복제해 읽으므로 응답을 만들기 전에 판단한다
    const expired = res.status === 401 && !!memberToken && MEMBER_ONLY.test(path) && !(await isPasswordMismatch(res))
    response = new NextResponse(res.body, { status: res.status, headers: resHeaders })
    if (expired || (res.ok && WITHDRAW.test(path))) {
      response.cookies.set(MEMBER_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
    }
  }
  if (sessionId && !verifiedSession) {
    response.cookies.set(SESSION_COOKIE, signSession(sessionId, secret), {
      httpOnly: true,
      secure: process.env.NODE_ENV === 'production',
      sameSite: 'lax',
      path: '/',
      maxAge: SESSION_MAX_AGE,
    })
  }
  return response
}

export const GET = handler
export const POST = handler
export const PATCH = handler

/** 현재 비밀번호가 틀린 401(SHOP_MEMBER_017)인지. 본문은 복제본으로 읽는다(응답 본문은 그대로 전달). */
async function isPasswordMismatch(res: Response): Promise<boolean> {
  try {
    const body = (await res.clone().json()) as { code?: string }
    return body.code === 'SHOP_MEMBER_017'
  } catch {
    return false
  }
}
