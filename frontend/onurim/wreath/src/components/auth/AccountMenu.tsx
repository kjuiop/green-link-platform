'use client'

import { Coins } from 'lucide-react'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { logout, useMember, usePointBalance } from '@/lib/auth/authStore'

export function AccountMenu() {
  const member = useMember()
  const points = usePointBalance()

  if (!member) return <KakaoLoginButton label="카카오로 로그인" className="w-full" />

  return (
    <div className="rounded-xl border border-gray-200 bg-white p-3 text-sm">
      <p className="font-semibold text-gray-900">{member.nickname}님</p>
      <p className="mt-1 flex items-center gap-1.5 text-gray-600">
        <Coins className="size-4 text-gray-400" aria-hidden />
        {points.toLocaleString('ko-KR')} P
      </p>
      <button type="button" onClick={logout} className="mt-2 text-xs font-medium text-gray-500 underline">
        로그아웃
      </button>
    </div>
  )
}
