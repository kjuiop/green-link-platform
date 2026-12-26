import type { Metadata } from 'next'
import { pageMetadata } from '@/lib/site'

export const metadata: Metadata = pageMetadata(
  '/lookup',
  '화환 주문 조회',
  '주문번호와 주문하신 분 휴대폰 번호로 화환 주문과 배송 진행 상태를 확인하세요.',
)

export default function LookupLayout({ children }: { children: React.ReactNode }) {
  return children
}
