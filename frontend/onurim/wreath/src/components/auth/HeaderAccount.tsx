'use client'

import Link from 'next/link'
import { usePathname } from 'next/navigation'
import { logout, useMember } from '@/lib/auth/authStore'
import { loginHref } from '@/lib/auth/returnTo'

export function HeaderAccount() {
  const member = useMember()
  const pathname = usePathname()

  if (member) {
    return (
      <button type="button" onClick={logout} className="text-sm font-medium text-gray-600">
        {member.nickname}님 · 로그아웃
      </button>
    )
  }
  return (
    <Link href={loginHref(pathname)} className="rounded-full bg-gray-900 px-3 py-1.5 text-xs font-semibold text-white">
      로그인
    </Link>
  )
}
