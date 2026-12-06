'use client'

import { useState } from 'react'
import { usePathname } from 'next/navigation'
import { Loader2, MessageCircle } from 'lucide-react'

interface KakaoLoginButtonProps {
  /** 로그인 뒤 돌아올 화면. 없으면 지금 화면 */
  returnTo?: string
  label?: string
  className?: string
}

/**
 * 카카오 로그인 시작(서버 라우트 → 카카오 로그인 화면). 페이지가 아니라 서버 라우트라 일반 링크로 이동한다.
 * 로그인 뒤에는 returnTo 로 돌아오고, 로그인 상태는 MemberSync 가 맞춘다.
 */
export function KakaoLoginButton({ returnTo, label = '카카오로 계속하기', className = '' }: KakaoLoginButtonProps) {
  const pathname = usePathname()
  const [moving, setMoving] = useState(false)
  const href = `/api/auth/kakao/start?returnTo=${encodeURIComponent(returnTo ?? pathname)}`

  return (
    <a
      href={href}
      onClick={(e) => {
        if (moving) e.preventDefault()
        setMoving(true)
      }}
      aria-disabled={moving}
      className={`flex items-center justify-center gap-2 rounded-xl bg-kakao px-4 py-3 text-sm font-semibold text-gray-900 aria-disabled:opacity-60 ${className}`}
    >
      {moving ? <Loader2 className="size-4 animate-spin" aria-hidden /> : <MessageCircle className="size-4 fill-current" aria-hidden />}
      {label}
    </a>
  )
}
