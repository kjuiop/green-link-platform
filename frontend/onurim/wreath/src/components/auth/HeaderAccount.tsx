'use client'

import { useState } from 'react'
import { logout, useMember } from '@/lib/auth/authStore'
import { loginWithKakao } from '@/lib/api/wreathApi'

export function HeaderAccount() {
  const member = useMember()
  const [loading, setLoading] = useState(false)
  const [failed, setFailed] = useState(false)

  async function login() {
    if (loading) return
    setLoading(true)
    setFailed(false)
    try {
      await loginWithKakao()
    } catch {
      setFailed(true)
    } finally {
      setLoading(false)
    }
  }

  if (member) {
    return (
      <button type="button" onClick={logout} className="text-sm font-medium text-gray-600">
        {member.nickname}님 · 로그아웃
      </button>
    )
  }
  return (
    <button
      type="button"
      onClick={() => void login()}
      disabled={loading}
      className="rounded-full bg-kakao px-3 py-1.5 text-xs font-semibold text-gray-900 disabled:opacity-60"
    >
      {failed ? '다시 시도' : '카카오 로그인'}
    </button>
  )
}
