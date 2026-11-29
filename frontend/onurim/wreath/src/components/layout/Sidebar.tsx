'use client'

import Link from 'next/link'
import { usePathname, useRouter } from 'next/navigation'
import { Flower2, MapPin, Plus, Search } from 'lucide-react'
import { resetDraft } from '@/lib/draft/draftStore'

const NAV = [
  { href: '/region', label: '지역으로 꽃집 찾기', icon: MapPin },
  { href: '/lookup', label: '주문 조회', icon: Search },
]

const itemClass = 'flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm text-gray-700 hover:bg-gray-200/60'

export function Sidebar() {
  const pathname = usePathname()
  const router = useRouter()

  function newOrder() {
    resetDraft()
    router.push('/')
  }

  return (
    <aside className="sticky top-0 hidden h-dvh w-64 shrink-0 flex-col gap-1 border-r border-gray-200 bg-gray-50 p-3 lg:flex">
      <Link href="/" className="mb-3 flex items-center gap-2 px-3 py-3 text-lg font-bold text-brand-700">
        <Flower2 className="size-6" aria-hidden />
        온우림 화환
      </Link>
      <button type="button" onClick={newOrder} className={`${itemClass} font-semibold`}>
        <Plus className="size-4" aria-hidden />새 주문
      </button>
      {NAV.map(({ href, label, icon: Icon }) => (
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
    </aside>
  )
}
