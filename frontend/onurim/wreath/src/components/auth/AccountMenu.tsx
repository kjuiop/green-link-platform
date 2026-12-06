'use client'

import Link from 'next/link'
import { usePathname } from 'next/navigation'
import { Coins } from 'lucide-react'
import { logout, useMember } from '@/lib/auth/authStore'
import { useMyPoints } from '@/lib/auth/usePoints'
import { loginHref } from '@/lib/auth/returnTo'

export function AccountMenu() {
  const member = useMember()
  const { summary } = useMyPoints()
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
      <Link href="/points" className="mt-1 flex items-center gap-1.5 text-gray-600">
        <Coins className="size-4 text-gray-400" aria-hidden />
        {summary ? `${summary.balance.toLocaleString('ko-KR')} P` : '포인트'}
      </Link>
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
