import { NextRequest, NextResponse } from 'next/server'
import { SESSION_COOKIE, SESSION_MAX_AGE, newSessionId, signSession, verifySession } from '@/lib/server/session'

// 브라우저는 같은 오리진 /api/shop/... 만 호출하고, 이 라우트가 shop-api 로 넘긴다(CORS·시크릿 노출 없음).
// shop-admin 프록시와 같은 방식이지만 앱 간 코드 공유는 하지 않는다(README).
const BACKEND_URL = process.env.API_URL ?? 'http://localhost:8082'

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
  { method: 'GET', path: /^shop\/brands\/[a-z0-9-]+\/regions$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/orders$/ },
  { method: 'POST', path: /^shop\/brands\/[a-z0-9-]+\/orders\/lookup$/ },
  { method: 'GET', path: /^shop\/brands\/[a-z0-9-]+\/vendors$/ },
]

const SKIP_REQUEST_HEADERS = ['host', 'connection', 'origin', 'cookie', 'x-shop-client-ip', 'x-shop-proxy-secret', 'x-shop-client-session']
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

  const response = new NextResponse(res.body, { status: res.status, headers: resHeaders })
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
