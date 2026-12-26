import type { MetadataRoute } from 'next'
import { IS_PRODUCTION_SITE, SITE_URL } from '@/lib/site'

/** 운영은 검색 허용 + sitemap, dev 는 전체 차단(페이지도 noindex). */
export default function robots(): MetadataRoute.Robots {
  if (!IS_PRODUCTION_SITE) {
    return { rules: { userAgent: '*', disallow: '/' } }
  }
  return {
    rules: { userAgent: '*', allow: '/', disallow: ['/api/'] },
    sitemap: `${SITE_URL}/sitemap.xml`,
  }
}
