import { clearSession, getSession } from '@/lib/session'

export class ApiError extends Error {
  /** data: 오류 응답 본문 전체(예: 비슷한 주문 후보) */
  constructor(readonly status: number, readonly code: string, message: string, readonly data?: unknown) {
    super(message)
  }
}

const NETWORK_MESSAGE = '서버에 연결할 수 없습니다. 잠시 후 다시 시도하세요.'

interface Options {
  method?: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'
  body?: unknown
  auth?: boolean
  /** 추가 헤더(예: Idempotency-Key) */
  headers?: Record<string, string>
}

export async function apiFetch<T>(
  path: string,
  { method = 'GET', body, auth = true, headers: extraHeaders }: Options = {},
): Promise<T> {
  const headers: Record<string, string> = { ...extraHeaders }
  const isForm = body instanceof FormData
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json'
  if (auth) {
    const token = getSession()?.accessToken
    if (token) headers.Authorization = `Bearer ${token}`
  }

  let res: Response
  try {
    res = await fetch(path, { method, headers, body: body === undefined ? undefined : isForm ? body : JSON.stringify(body) })
  } catch {
    throw new ApiError(503, 'NETWORK', NETWORK_MESSAGE)
  }

  if (!res.ok) {
    if (res.status === 401 && auth) {
      clearSession()
      window.location.replace('/login')
    }
    const err = (await res.json().catch(() => null)) as { code?: string; message?: string } | null
    if (res.status === 503 && !err?.code) throw new ApiError(503, 'NETWORK', NETWORK_MESSAGE)
    throw new ApiError(res.status, err?.code ?? 'UNKNOWN', err?.message ?? '요청을 처리하지 못했습니다.', err ?? undefined)
  }

  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

/**
 * 인증 헤더를 붙여 파일을 내려받는다(#1121 청구서 엑셀). 서버가 준 파일 이름(Content-Disposition)을 쓰고 없으면 fallbackName.
 */
export async function apiDownload(path: string, fallbackName: string): Promise<void> {
  const headers: Record<string, string> = {}
  const token = getSession()?.accessToken
  if (token) headers.Authorization = `Bearer ${token}`
  let res: Response
  try {
    res = await fetch(path, { headers })
  } catch {
    throw new ApiError(503, 'NETWORK', NETWORK_MESSAGE)
  }
  if (!res.ok) {
    if (res.status === 401) {
      clearSession()
      window.location.replace('/login')
    }
    const err = (await res.json().catch(() => null)) as { code?: string; message?: string } | null
    throw new ApiError(res.status, err?.code ?? 'UNKNOWN', err?.message ?? '파일을 내려받지 못했습니다.', err ?? undefined)
  }
  const disposition = res.headers.get('Content-Disposition') ?? ''
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(disposition)?.[1]
  const name = encoded ? decodeURIComponent(encoded) : fallbackName
  const url = URL.createObjectURL(await res.blob())
  const a = document.createElement('a')
  a.href = url
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}
