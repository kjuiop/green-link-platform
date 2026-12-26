import type { Metadata } from 'next'
import Link from 'next/link'
import { notFound } from 'next/navigation'
import { HomeHeader } from '@/components/Header'
import { JsonLd } from '@/components/seo/JsonLd'
import { EVENT_PAGES, SIDO_PAGES, findSido, regionPagePath } from '@/lib/seo/regionPages'
import { SITE_URL, pageMetadata } from '@/lib/site'

export const dynamicParams = false

export function generateStaticParams() {
  return SIDO_PAGES.map((s) => ({ sido: s.slug }))
}

type Params = Promise<{ sido: string }>

export async function generateMetadata({ params }: { params: Params }): Promise<Metadata> {
  const sido = findSido((await params).sido)
  if (!sido) return {}
  return pageMetadata(
    `/${sido.slug}`,
    `${sido.label} 근조화환·축하화환 주문`,
    `${sido.label} ${sido.districts.length}개 구의 장례식장·예식장으로 근조화환과 결혼 축하화환을 보내세요. 구를 고르면 그 지역에서 주문할 수 있는 화환과 가격을 보여 드려요.`,
  )
}

export default async function SidoPage({ params }: { params: Params }) {
  const sido = findSido((await params).sido)
  if (!sido) notFound()

  const breadcrumb = {
    '@context': 'https://schema.org',
    '@type': 'BreadcrumbList',
    itemListElement: [
      { '@type': 'ListItem', position: 1, name: '홈', item: SITE_URL },
      { '@type': 'ListItem', position: 2, name: sido.label, item: `${SITE_URL}/${sido.slug}` },
    ],
  }

  return (
    <>
      <HomeHeader />
      <main className="flex-1 px-5 pb-10 pt-6 lg:py-10">
        <nav aria-label="위치" className="text-xs text-gray-500">
          <Link href="/">홈</Link> › <span>{sido.label}</span>
        </nav>
        <h1 className="mt-2 text-2xl font-bold leading-snug lg:text-3xl">{sido.label} 근조화환·축하화환 주문</h1>
        <p className="mt-2 text-sm text-gray-600 lg:text-base">
          화환을 받을 장소가 있는 구를 고르세요. 그 지역에서 주문할 수 있는 화환과 가격을 보여 드려요.
        </p>

        {EVENT_PAGES.map((event) => (
          <section key={event.slug} className="mt-8">
            <h2 className="text-lg font-semibold">
              {sido.label} {event.noun}
            </h2>
            <ul className="mt-3 grid grid-cols-3 gap-2 sm:grid-cols-4 lg:grid-cols-5">
              {sido.districts.map((district) => (
                <li key={district.slug}>
                  <Link
                    href={regionPagePath(sido, district, event)}
                    className="block rounded-lg border border-gray-200 px-3 py-2 text-center text-sm text-gray-700 hover:border-brand-500"
                  >
                    {district.name}
                  </Link>
                </li>
              ))}
            </ul>
          </section>
        ))}
      </main>
      <JsonLd data={breadcrumb} />
    </>
  )
}
