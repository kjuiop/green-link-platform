import { randomUUID } from 'node:crypto'
import { NextRequest, NextResponse } from 'next/server'
import { BRAND_SLUG } from '@/lib/brand'
import { safeReturnTo } from '@/lib/auth/returnTo'
import { BACKEND_URL } from '@/lib/server/backend'
import { memberCookieOptions } from '@/lib/server/memberCookie'
import { KAKAO_CALLBACK_PATH, KAKAO_STATE_COOKIE, KAKAO_STATE_MAX_AGE, encodeKakaoState } from '@/lib/server/kakaoState'

// 카카오로 시작하기: state 를 쿠키에 두고 shop-api 가 만든 카카오 로그인 주소로 보낸다
export async function GET(request: NextRequest): Promise<NextResponse> {
  const returnTo = safeReturnTo(request.nextUrl.searchParams.get('returnTo'))
  const redirectUri = `${request.nextUrl.origin}${KAKAO_CALLBACK_PATH}`
  const state = randomUUID()
  const query = new URLSearchParams({ redirectUri, state })

  let url: string | null = null
  try {
    const res = await fetch(`${BACKEND_URL}/api/shop/brands/${BRAND_SLUG}/customers/kakao/authorize-url?${query}`)
    if (res.ok) url = ((await res.json()) as { url?: string }).url ?? null
  } catch {
    url = null
  }
  if (!url) {
    const failed = new URL('/login', request.nextUrl.origin)
    failed.searchParams.set('error', 'kakao')
    if (returnTo !== '/') failed.searchParams.set('returnTo', returnTo)
    return NextResponse.redirect(failed)
  }

  const response = NextResponse.redirect(url)
  response.cookies.set(KAKAO_STATE_COOKIE, encodeKakaoState(state, returnTo), {
    ...memberCookieOptions,
    maxAge: KAKAO_STATE_MAX_AGE,
  })
  return response
}
