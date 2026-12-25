import { redirectToLogin } from '@/lib/session'

function getToken(): string | null {
  return typeof window !== 'undefined' ? localStorage.getItem('accessToken') : null
}

export function authHeaders(): HeadersInit {
  const token = getToken()
  return {
    'Content-Type': 'application/json',
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
  }
}

export function authBearerHeader(): HeadersInit {
  const token = getToken()
  return token ? { Authorization: `Bearer ${token}` } : {}
}

export async function fetchWithAuth(url: string, options?: RequestInit): Promise<Response> {
  const res = await fetch(url, options)
  // 로그인이 없거나 만료되면 백엔드가 401 을 준다 (#1177). 권한 부족은 403 이라 화면에서 처리한다.
  if (res.status === 401) {
    redirectToLogin()
    throw new Error('인증이 만료되었습니다.')
  }
  return res
}
