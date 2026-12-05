import { NextResponse } from 'next/server'
import { MEMBER_COOKIE, memberCookieOptions } from '@/lib/server/memberCookie'

// 로그아웃: 서버에 저장된 세션이 없으므로 회원 토큰 쿠키만 지운다
export async function POST(): Promise<NextResponse> {
  const response = new NextResponse(null, { status: 204 })
  response.cookies.set(MEMBER_COOKIE, '', { ...memberCookieOptions, maxAge: 0 })
  return response
}
