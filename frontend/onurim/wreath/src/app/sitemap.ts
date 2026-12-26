import type { MetadataRoute } from 'next'
import { INDEXABLE_PAGES, IS_PRODUCTION_SITE, SITE_URL } from '@/lib/site'

export default function sitemap(): MetadataRoute.Sitemap {
  if (!IS_PRODUCTION_SITE) return []
  return INDEXABLE_PAGES.map(({ path, changeFrequency, priority }) => ({
    url: `${SITE_URL}${path === '/' ? '' : path}`,
    changeFrequency,
    priority,
  }))
}
