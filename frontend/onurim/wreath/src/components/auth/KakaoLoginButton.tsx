'use client'

import { useState } from 'react'
import { Loader2, MessageCircle } from 'lucide-react'
import { loginWithKakao } from '@/lib/api/wreathApi'
import type { Member } from '@/types/wreath'

interface KakaoLoginButtonProps {
  onLoggedIn?: (member: Member) => void
  label?: string
  className?: string
}

export function KakaoLoginButton({ onLoggedIn, label = '카카오로 계속하기', className = '' }: KakaoLoginButtonProps) {
  const [loading, setLoading] = useState(false)
  const [failed, setFailed] = useState(false)

  async function login() {
    if (loading) return
    setLoading(true)
    setFailed(false)
    try {
      onLoggedIn?.(await loginWithKakao())
    } catch {
      setFailed(true)
      setLoading(false)
    }
  }

  return (
    <>
      <button
        type="button"
        onClick={login}
        disabled={loading}
        className={`flex items-center justify-center gap-2 rounded-xl bg-kakao px-4 py-3 text-sm font-semibold text-gray-900 disabled:opacity-60 ${className}`}
      >
        {loading ? <Loader2 className="size-4 animate-spin" aria-hidden /> : <MessageCircle className="size-4 fill-current" aria-hidden />}
        {label}
      </button>
      {failed && (
        <p role="alert" className="mt-2 text-xs text-red-600">
          로그인하지 못했어요. 잠시 후 다시 시도해 주세요.
        </p>
      )}
    </>
  )
}
