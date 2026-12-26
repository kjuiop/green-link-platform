import type { MetadataRoute } from 'next'
import { EVENT_PAGES, SIDO_PAGES, regionPagePath } from '@/lib/seo/regionPages'
import { fetchRegionCatalog, productsIn } from '@/lib/server/catalog'
import { INDEXABLE_PAGES, IS_PRODUCTION_SITE, SITE_URL } from '@/lib/site'

// 정적 분석되는 값이어야 해서 숫자로 적는다(CATALOG_REVALIDATE_SECONDS 와 같게)
export const revalidate = 3600

/** 색인 페이지 + 실제 주문할 상품이 있는 지역×행사 페이지(없는 지역은 noindex 라 뺀다). */
export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  if (!IS_PRODUCTION_SITE) return []
  const pages: MetadataRoute.Sitemap = INDEXABLE_PAGES.map(({ path, changeFrequency, priority }) => ({
    url: `${SITE_URL}${path === '/' ? '' : path}`,
    changeFrequency,
    priority,
  }))
  for (const sido of SIDO_PAGES) {
    pages.push({ url: `${SITE_URL}/${sido.slug}`, changeFrequency: 'weekly', priority: 0.7 })
    const catalogs = await Promise.all(sido.districts.map((d) => fetchRegionCatalog(sido.name, d.name)))
    sido.districts.forEach((district, index) => {
      for (const event of EVENT_PAGES) {
        if (productsIn(catalogs[index], event.category).length === 0) continue
        pages.push({ url: `${SITE_URL}${regionPagePath(sido, district, event)}`, changeFrequency: 'daily', priority: 0.8 })
      }
    })
  }
  return pages
}
