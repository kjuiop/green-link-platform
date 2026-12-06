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
      <div className="flex items-center gap-2 text-sm font-medium text-gray-600">
        <Link href="/account">{member.nickname}님</Link>
        <span aria-hidden className="text-gray-300">
          ·
        </span>
        <button type="button" onClick={logout}>
          로그아웃
        </button>
      </div>
    )
  }
  return (
    <Link href={loginHref(pathname)} className="rounded-full bg-gray-900 px-3 py-1.5 text-xs font-semibold text-white">
      로그인
    </Link>
  )
}
