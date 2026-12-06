import { NextRequest, NextResponse } from 'next/server'
import { BRAND_SLUG } from '@/lib/brand'
import { safeReturnTo } from '@/lib/auth/returnTo'
import { BACKEND_URL, clientIpHeaders } from '@/lib/server/backend'
import { MEMBER_COOKIE, MEMBER_MAX_AGE, memberCookieOptions } from '@/lib/server/memberCookie'
import {
  KAKAO_CALLBACK_PATH,
  KAKAO_PHONE_PATH,
  KAKAO_SIGNUP_COOKIE,
  KAKAO_SIGNUP_MAX_AGE,
  KAKAO_STATE_COOKIE,
  decodeKakaoState,
} from '@/lib/server/kakaoState'

// 카카오 로그인 뒤 돌아오는 주소. state 확인 → shop-api 로그인(처음이면 가입) → 회원 쿠키 → 돌아갈 화면
const ERROR_BY_CODE: Record<string, string> = {
  SHOP_MEMBER_011: 'kakao_phone',
  SHOP_MEMBER_012: 'kakao_linked',
}

export async function GET(request: NextRequest): Promise<NextResponse> {
  const params = request.nextUrl.searchParams
  const saved = decodeKakaoState(request.cookies.get(KAKAO_STATE_COOKIE)?.value)
  const returnTo = safeReturnTo(saved?.returnTo)
  const code = params.get('code')

  const fail = (error: string) => {
    const url = new URL('/login', request.nextUrl.origin)
    url.searchParams.set('error', error)
    if (returnTo !== '/') url.searchParams.set('returnTo', returnTo)
    const response = NextResponse.redirect(url)
    response.cookies.set(KAKAO_STATE_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
    return response
  }

  // 사용자가 동의를 취소했거나, state 가 없거나 다르면(다른 사이트가 끼워 넣은 요청) 로그인하지 않는다
  if (params.get('error') || !code || !saved || saved.state !== params.get('state')) return fail('kakao')

  let token: string | null = null
  let signupTicket: string | null = null
  let need = ''
  try {
    const res = await fetch(`${BACKEND_URL}/api/shop/brands/${BRAND_SLUG}/customers/kakao/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...clientIpHeaders(request) },
      body: JSON.stringify({ code, redirectUri: `${request.nextUrl.origin}${KAKAO_CALLBACK_PATH}` }),
    })
    if (!res.ok) {
      const body = (await res.json().catch(() => null)) as { code?: string } | null
      return fail((body?.code && ERROR_BY_CODE[body.code]) || 'kakao')
    }
    const data = (await res.json()) as {
      accessToken?: string
      signupRequired?: boolean
      phoneRequired?: boolean
      nameRequired?: boolean
      signupTicket?: string
    }
    token = data.accessToken ?? null
    signupTicket = data.signupRequired ? (data.signupTicket ?? null) : null
    need = [data.nameRequired && 'name', data.phoneRequired && 'phone'].filter(Boolean).join(',')
  } catch {
    return fail('kakao')
  }

  // 신규인데 카카오가 이름·휴대폰 번호를 주지 않음 → 없는 값만 입력하는 화면으로 이어서 가입
  if (!token && signupTicket) {
    const url = new URL(KAKAO_PHONE_PATH, request.nextUrl.origin)
    if (need) url.searchParams.set('need', need)
    if (returnTo !== '/') url.searchParams.set('returnTo', returnTo)
    const response = NextResponse.redirect(url)
    response.cookies.set(KAKAO_SIGNUP_COOKIE, signupTicket, { ...memberCookieOptions, maxAge: KAKAO_SIGNUP_MAX_AGE })
    response.cookies.set(KAKAO_STATE_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
    return response
  }
  if (!token) return fail('kakao')

  const response = NextResponse.redirect(new URL(returnTo, request.nextUrl.origin))
  response.cookies.set(MEMBER_COOKIE, token, { ...memberCookieOptions, maxAge: MEMBER_MAX_AGE })
  response.cookies.set(KAKAO_STATE_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
  return response
}
