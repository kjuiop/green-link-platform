import { NextRequest, NextResponse } from 'next/server'
import { BRAND_SLUG } from '@/lib/brand'
import { BACKEND_URL, clientIpHeaders } from '@/lib/server/backend'
import { MEMBER_COOKIE, MEMBER_MAX_AGE, memberCookieOptions } from '@/lib/server/memberCookie'
import { KAKAO_SIGNUP_COOKIE } from '@/lib/server/kakaoState'

// 카카오 가입 마치기: 가입 대기표(httpOnly 쿠키) + 화면이 보낸 이름·번호·문자 인증 토큰 → shop-api → 회원 쿠키
const EXPIRED = { code: 'SHOP_MEMBER_020', message: '카카오 가입 시간이 지났어요. 카카오 로그인을 다시 해 주세요.' }

export async function POST(request: NextRequest): Promise<NextResponse> {
  const ticket = request.cookies.get(KAKAO_SIGNUP_COOKIE)?.value
  if (!ticket) return NextResponse.json(EXPIRED, { status: 400 })

  const input = (await request.json().catch(() => null)) as {
    name?: unknown
    phone?: unknown
    verificationToken?: unknown
  } | null
  const text = (v: unknown) => (typeof v === 'string' && v !== '' ? v : null)
  const name = text(input?.name)
  const phone = text(input?.phone)
  const verificationToken = text(input?.verificationToken)

  let res: Response
  try {
    res = await fetch(`${BACKEND_URL}/api/shop/brands/${BRAND_SLUG}/customers/kakao/complete`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...clientIpHeaders(request) },
      body: JSON.stringify({ signupTicket: ticket, name, phone, verificationToken }),
    })
  } catch {
    return NextResponse.json({ message: '잠시 후 다시 시도해 주세요.' }, { status: 503 })
  }

  const body = (await res.json().catch(() => null)) as
    | { accessToken?: string; member?: unknown; code?: string; message?: string }
    | null
  if (!res.ok || !body?.accessToken) {
    const response = NextResponse.json(
      { code: body?.code ?? null, message: body?.message ?? '가입하지 못했어요. 잠시 후 다시 시도해 주세요.' },
      { status: res.ok ? 502 : res.status },
    )
    // 대기표가 만료·위조면 쿠키도 지운다(다시 카카오 로그인부터)
    if (body?.code === EXPIRED.code) response.cookies.set(KAKAO_SIGNUP_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
    return response
  }

  // 토큰은 화면에 주지 않고 httpOnly 쿠키로만 둔다
  const response = NextResponse.json({ member: body.member ?? null })
  response.cookies.set(MEMBER_COOKIE, body.accessToken, { ...memberCookieOptions, maxAge: MEMBER_MAX_AGE })
  response.cookies.set(KAKAO_SIGNUP_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
  return response
}
