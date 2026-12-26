import type { Metadata } from 'next'
import { pageMetadata } from '@/lib/site'

export const metadata: Metadata = pageMetadata(
  '/region',
  '지역으로 화환 꽃집 찾기',
  '화환을 받을 장소의 지역과 행사(근조·결혼·개업)를 고르면 그 지역에서 주문을 받는 꽃집과 화환 가격을 보여 드려요.',
)

export default function RegionLayout({ children }: { children: React.ReactNode }) {
  return children
}
