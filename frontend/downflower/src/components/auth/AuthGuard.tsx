'use client'

import { useEffect } from 'react'
import { useIsClient } from '@/hooks/use-is-client'
import { hasCurrentSession, redirectToLogin } from '@/lib/session'

/**
 * 로그인이 필요한 화면을 감싼다. (#1177)
 * 로그인 확인이 끝나기 전과 로그인하지 않은 상태에서는 아무것도 그리지 않고 로그인 화면으로 보낸다.
 * 토큰이 localStorage 에 있어 서버(middleware)에선 확인할 수 없으므로 브라우저에서 확인한다.
 * 서버·hydration 첫 렌더는 항상 null 이라 hydration 오류가 나지 않는다.
 */
export function AuthGuard({ children }: { children: React.ReactNode }) {
  const isClient = useIsClient()
  const authed = isClient && hasCurrentSession()

  useEffect(() => {
    if (isClient && !authed) redirectToLogin()
  }, [isClient, authed])

  return authed ? <>{children}</> : null
}
