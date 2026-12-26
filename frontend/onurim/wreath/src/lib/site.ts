import type { Metadata } from 'next'
import { BRAND_NAME } from '@/lib/brand'

/**
 * 운영 사이트인지(검색 허용). Vercel 빌드의 브랜치로 정하고 SITE_ENV 로 덮어쓴다.
 * 값을 모르면 운영으로 본다 — 운영이 실수로 검색에서 빠지는 쪽이 dev 가 색인되는 쪽보다 피해가 크다.
 */
export const IS_PRODUCTION_SITE =
  (process.env.SITE_ENV ?? (process.env.VERCEL_GIT_COMMIT_REF === 'develop' ? 'development' : 'production')) ===
  'production'

/** canonical·sitemap·OG 의 절대 주소 기준. 운영 도메인이 바뀌면 SITE_URL env 만 바꾼다. */
export const SITE_URL = (
  process.env.SITE_URL ?? (IS_PRODUCTION_SITE ? 'https://ai-flower.onurim.com' : 'https://dev-ai-flower.onurim.com')
).replace(/\/$/, '')

export const SITE_DESCRIPTION = '부고·청첩장 링크만 붙여넣으면 근처 꽃집으로 근조화환·축하화환을 보내드려요'

export const NOINDEX: Metadata['robots'] = { index: false, follow: false }

/**
 * 검색에 내보낼 페이지. 루트는 기본 noindex 라 여기 적은 페이지만 색인을 연다(dev 는 계속 noindex).
 * sitemap 도 이 목록으로 만든다.
 */
export const INDEXABLE_PAGES: { path: string; changeFrequency: 'daily' | 'weekly' | 'monthly' | 'yearly'; priority: number }[] = [
  { path: '/', changeFrequency: 'weekly', priority: 1 },
  { path: '/region', changeFrequency: 'weekly', priority: 0.8 },
  { path: '/lookup', changeFrequency: 'monthly', priority: 0.5 },
  { path: '/terms', changeFrequency: 'yearly', priority: 0.2 },
  { path: '/privacy', changeFrequency: 'yearly', priority: 0.2 },
]

/** 하위 페이지가 openGraph 를 덮어쓰면 통째로 바뀌므로 공통값을 같이 넣는다. */
export const OG_IMAGE = { url: '/opengraph-image', width: 1200, height: 630, alt: BRAND_NAME }
export const OPEN_GRAPH_BASE = { siteName: BRAND_NAME, locale: 'ko_KR', type: 'website' as const, images: [OG_IMAGE] }

/** 색인 대상 페이지의 메타데이터: title·description·canonical·OG 를 한 번에. */
export function pageMetadata(path: string, title: string | null, description: string = SITE_DESCRIPTION): Metadata {
  const fullTitle = title ? `${title} | ${BRAND_NAME}` : undefined
  return {
    ...(title ? { title } : {}),
    description,
    alternates: { canonical: path },
    robots: IS_PRODUCTION_SITE ? { index: true, follow: true } : NOINDEX,
    openGraph: { ...OPEN_GRAPH_BASE, url: path, description, ...(fullTitle ? { title: fullTitle } : {}) },
    twitter: { card: 'summary_large_image', images: [OG_IMAGE.url], description, ...(fullTitle ? { title: fullTitle } : {}) },
  }
}
