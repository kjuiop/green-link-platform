/** 로그인·가입 후 돌아갈 경로. 외부 주소로 튕기지 않도록 같은 사이트 경로만 허용한다. */
export function safeReturnTo(value: string | null | undefined): string {
  // 브라우저는 '\\' 를 '/' 로 읽어 '/\\evil.com' 이 외부 주소가 되므로 역슬래시·제어 문자도 막는다
  return value && value.startsWith('/') && !value.startsWith('//') && !/[\\\u0000-\u001f]/.test(value) ? value : '/'
}

const AUTH_PATHS = ['/login', '/signup']

/** 지금 보던 화면으로 돌아오는 로그인 주소. 로그인·가입 화면에서는 기존 returnTo 를 그대로 쓴다. */
export function loginHref(pathname: string, currentReturnTo?: string | null): string {
  const returnTo = AUTH_PATHS.includes(pathname) ? safeReturnTo(currentReturnTo) : pathname
  return returnTo === '/' ? '/login' : `/login?returnTo=${encodeURIComponent(returnTo)}`
}

export function findAccountHref(returnTo: string): string {
  return returnTo === '/' ? '/find-account' : `/find-account?returnTo=${encodeURIComponent(returnTo)}`
}

export function signupHref(returnTo: string): string {
  return returnTo === '/' ? '/signup' : `/signup?returnTo=${encodeURIComponent(returnTo)}`
}
