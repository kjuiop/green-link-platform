// 회원 토큰(shop-api 발급, 14일) 쿠키. httpOnly 라 화면 스크립트가 읽지 못하고, 프록시가 요청에 Authorization 으로 붙인다.
export const MEMBER_COOKIE = 'wf_member'
export const MEMBER_MAX_AGE = 60 * 60 * 24 * 14

export const memberCookieOptions = {
  httpOnly: true,
  secure: process.env.NODE_ENV === 'production',
  sameSite: 'lax' as const,
  path: '/',
}
