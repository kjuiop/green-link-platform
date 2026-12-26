import type { Metadata, Viewport } from 'next'
import { BRAND_NAME } from '@/lib/brand'
import { NOINDEX, OPEN_GRAPH_BASE, SITE_DESCRIPTION, SITE_URL } from '@/lib/site'
import { Sidebar } from '@/components/layout/Sidebar'
import { MemberSync } from '@/components/auth/MemberSync'
import { SiteFooter } from '@/components/layout/SiteFooter'
import './globals.css'

const DEFAULT_TITLE = `${BRAND_NAME} | 근조화환·축하화환 주문, 부고·청첩 링크로 간편하게`

// 기본은 noindex: 색인할 페이지만 pageMetadata() 로 연다(주문 흐름·계정 화면은 자동으로 검색 제외)
export const metadata: Metadata = {
  metadataBase: new URL(SITE_URL),
  applicationName: BRAND_NAME,
  title: { default: DEFAULT_TITLE, template: `%s | ${BRAND_NAME}` },
  description: SITE_DESCRIPTION,
  robots: NOINDEX,
  openGraph: { ...OPEN_GRAPH_BASE, title: DEFAULT_TITLE, description: SITE_DESCRIPTION },
  twitter: { card: 'summary_large_image', title: DEFAULT_TITLE, description: SITE_DESCRIPTION },
}

/** 검색엔진·AI 검색용 사이트 정보. 사업자 명의·연락처는 결정 전이라 넣지 않는다. */
const JSON_LD = {
  '@context': 'https://schema.org',
  '@graph': [
    {
      '@type': 'Organization',
      '@id': `${SITE_URL}/#organization`,
      name: BRAND_NAME,
      url: SITE_URL,
      logo: `${SITE_URL}/icon.svg`,
    },
    {
      '@type': 'WebSite',
      '@id': `${SITE_URL}/#website`,
      name: BRAND_NAME,
      url: SITE_URL,
      inLanguage: 'ko-KR',
      description: SITE_DESCRIPTION,
      publisher: { '@id': `${SITE_URL}/#organization` },
    },
  ],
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
        <script
          type="application/ld+json"
          // 고정 객체만 직렬화한다(사용자 입력 없음)
          dangerouslySetInnerHTML={{ __html: JSON.stringify(JSON_LD).replace(/</g, '\\u003c') }}
        />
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
