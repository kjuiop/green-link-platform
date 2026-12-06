// 카카오 로그인 중 state(CSRF 방지 값)와 돌아갈 화면을 잠깐 두는 httpOnly 쿠키
export const KAKAO_STATE_COOKIE = 'wf_kakao_state'
export const KAKAO_STATE_MAX_AGE = 60 * 10

export const KAKAO_CALLBACK_PATH = '/auth/kakao/callback'

// 카카오가 휴대폰 번호를 주지 않았을 때 shop-api 가 준 가입 대기표(서명, 10분)를 두는 httpOnly 쿠키.
// 화면 스크립트는 읽지 못하고, 가입 마치기(/api/auth/kakao/complete)에서 서버가 꺼내 쓴다
export const KAKAO_SIGNUP_COOKIE = 'wf_kakao_signup'
export const KAKAO_SIGNUP_MAX_AGE = 60 * 10
export const KAKAO_PHONE_PATH = '/auth/kakao/phone'

export function encodeKakaoState(state: string, returnTo: string): string {
  return `${state}.${Buffer.from(returnTo, 'utf8').toString('base64url')}`
}

export function decodeKakaoState(value: string | undefined): { state: string; returnTo: string } | null {
  if (!value) return null
  const dot = value.indexOf('.')
  if (dot <= 0) return null
  try {
    return { state: value.slice(0, dot), returnTo: Buffer.from(value.slice(dot + 1), 'base64url').toString('utf8') }
  } catch {
    return null
  }
}
