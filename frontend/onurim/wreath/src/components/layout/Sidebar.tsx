'use client'

import Link from 'next/link'
import { usePathname, useRouter } from 'next/navigation'
import { History, MapPin, Plus, Search } from 'lucide-react'
import { AccountMenu } from '@/components/auth/AccountMenu'
import { Wordmark } from '@/components/Wordmark'
import { LegalFooter } from '@/components/layout/LegalFooter'
import { useMember } from '@/lib/auth/authStore'
import { resetDraft } from '@/lib/draft/draftStore'

const NAV = [{ href: '/region', label: '지역으로 꽃집 찾기', icon: MapPin }]

const itemClass = 'flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm text-gray-700 hover:bg-gray-200/60'

export function Sidebar() {
  const pathname = usePathname()
  const router = useRouter()
  const member = useMember()
  const nav = [...NAV, member ? { href: '/lookup', label: '이전 주문', icon: History } : { href: '/lookup', label: '주문 조회', icon: Search }]

  function newOrder() {
    resetDraft()
    router.push('/')
  }

  return (
    <aside className="sticky top-0 hidden h-dvh w-64 shrink-0 flex-col gap-1 border-r border-gray-200 bg-gray-50 p-3 lg:flex">
      <Link href="/" className="mb-3 px-3 py-3">
        <Wordmark className="text-xl" />
      </Link>
      <button type="button" onClick={newOrder} className={`${itemClass} font-semibold`}>
        <Plus className="size-4" aria-hidden />새 주문
      </button>
      {nav.map(({ href, label, icon: Icon }) => (
        <Link
          key={href}
          href={href}
          aria-current={pathname === href ? 'page' : undefined}
          className={`${itemClass} ${pathname === href ? 'bg-gray-200/70 font-semibold' : ''}`}
        >
          <Icon className="size-4" aria-hidden />
          {label}
        </Link>
      ))}
      <div className="mt-auto">
        <AccountMenu />
        <LegalFooter compact />
      </div>
    </aside>
  )
}
