'use client'

import Link from 'next/link'
import { usePathname } from 'next/navigation'
import { Coins } from 'lucide-react'
import { logout, useMember, usePointBalance } from '@/lib/auth/authStore'
import { loginHref } from '@/lib/auth/returnTo'

export function AccountMenu() {
  const member = useMember()
  const points = usePointBalance()
  const pathname = usePathname()

  if (!member) {
    return (
      <Link
        href={loginHref(pathname)}
        className="flex w-full items-center justify-center rounded-xl bg-gray-900 px-4 py-3 text-sm font-semibold text-white"
      >
        로그인
      </Link>
    )
  }

  return (
    <div className="rounded-xl border border-gray-200 bg-white p-3 text-sm">
      <p className="font-semibold text-gray-900">{member.nickname}님</p>
      <p className="mt-1 flex items-center gap-1.5 text-gray-600">
        <Coins className="size-4 text-gray-400" aria-hidden />
        {points.toLocaleString('ko-KR')} P
      </p>
      <div className="mt-2 flex gap-3 text-xs font-medium text-gray-500">
        <Link href="/account" className="underline">
          내 정보
        </Link>
        <button type="button" onClick={logout} className="underline">
          로그아웃
        </button>
      </div>
    </div>
  )
}
