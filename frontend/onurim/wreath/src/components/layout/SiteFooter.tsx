'use client'

import { usePathname } from 'next/navigation'
import { LegalFooter } from '@/components/layout/LegalFooter'
import { SIDO_PAGES } from '@/lib/seo/regionPages'

/**
 * 본문 하단 공통 푸터(약관·처리방침·사업자 정보). PC·모바일 공통.
 * 아래에 입력창·다음 버튼이 붙는 주문 흐름 화면(채팅·주문서 등)은 빼고, 그 화면들은 "개인정보처리방침 보기" 링크를 쓴다.
 */
const FOOTER_PATHS = [
  '/',
  '/lookup',
  '/points',
  '/account',
  '/login',
  '/find-account',
  '/privacy',
  '/terms',
  // 검색 유입용 지역 페이지(/seoul, /seoul/gangnam/geunjo …)
  ...SIDO_PAGES.map((s) => `/${s.slug}`),
]

export function SiteFooter() {
  const pathname = usePathname()
  const show = FOOTER_PATHS.some((p) => (p === '/' ? pathname === '/' : pathname === p || pathname.startsWith(`${p}/`)))
  if (!show) return null
  return (
    <div className="border-t border-gray-100 bg-gray-50">
      <LegalFooter />
    </div>
  )
}
