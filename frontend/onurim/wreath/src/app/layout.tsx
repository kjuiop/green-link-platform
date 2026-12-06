import type { Metadata, Viewport } from 'next'
import { BRAND_NAME } from '@/lib/brand'
import { Sidebar } from '@/components/layout/Sidebar'
import { MemberSync } from '@/components/auth/MemberSync'
import { SiteFooter } from '@/components/layout/SiteFooter'
import './globals.css'

export const metadata: Metadata = {
  title: BRAND_NAME,
  description: '부고·청첩장 링크만 붙여넣으면 근처 꽃집으로 화환을 보내드려요',
}

export const viewport: Viewport = {
  width: 'device-width',
  initialScale: 1,
  themeColor: '#2f7552',
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="ko">
      <body className="font-sans antialiased">
        <MemberSync />
        <div className="lg:flex lg:min-h-dvh lg:bg-white">
          <Sidebar />
          <div className="mx-auto flex min-h-dvh w-full max-w-md flex-col bg-white shadow-sm lg:max-w-none lg:flex-1 lg:shadow-none">
            <div className="mx-auto flex w-full flex-1 flex-col lg:max-w-3xl">
              {children}
            </div>
            {/* 본문 칸 밖: 오른쪽 영역 전체 폭 띠 */}
            <SiteFooter />
          </div>
        </div>
      </body>
    </html>
  )
}
