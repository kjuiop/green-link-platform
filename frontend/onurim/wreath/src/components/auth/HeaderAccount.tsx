'use client'

import { logout, useMember } from '@/lib/auth/authStore'
import { loginWithKakao } from '@/lib/api/wreathApi'

export function HeaderAccount() {
  const member = useMember()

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
      onClick={() => void loginWithKakao()}
      className="rounded-full bg-kakao px-3 py-1.5 text-xs font-semibold text-gray-900"
    >
      카카오 로그인
    </button>
  )
}
