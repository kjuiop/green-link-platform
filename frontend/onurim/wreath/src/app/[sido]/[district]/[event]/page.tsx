import type { Metadata } from 'next'
import Link from 'next/link'
import { notFound } from 'next/navigation'
import { ClipboardPaste, MapPin } from 'lucide-react'
import { HomeHeader } from '@/components/Header'
import { JsonLd } from '@/components/seo/JsonLd'
import { formatPrice } from '@/lib/format'
import {
  EVENT_PAGES,
  SIDO_PAGES,
  findDistrict,
  findEvent,
  findSido,
  regionFaqs,
  regionPagePath,
  regionPickerHref,
  type District,
  type EventPage,
  type SidoPage,
} from '@/lib/seo/regionPages'
import { fetchRegionCatalog, productsIn } from '@/lib/server/catalog'
import { NOINDEX, SITE_URL, pageMetadata } from '@/lib/site'

// 정적 분석되는 값이어야 해서 숫자로 적는다(CATALOG_REVALIDATE_SECONDS 와 같게)
export const revalidate = 3600
export const dynamicParams = false

const MAX_PRODUCTS = 6

export function generateStaticParams() {
  return SIDO_PAGES.flatMap((sido) =>
    sido.districts.flatMap((district) =>
      EVENT_PAGES.map((event) => ({ sido: sido.slug, district: district.slug, event: event.slug })),
    ),
  )
}

type Params = Promise<{ sido: string; district: string; event: string }>

interface Resolved {
  sido: SidoPage
  district: District
  event: EventPage
}

function resolve(p: { sido: string; district: string; event: string }): Resolved | null {
  const sido = findSido(p.sido)
  const district = sido && findDistrict(sido, p.district)
  const event = findEvent(p.event)
  return sido && district && event ? { sido, district, event } : null
}

async function load({ sido, district, event }: Resolved) {
  const catalog = await fetchRegionCatalog(sido.name, district.name)
  const products = productsIn(catalog, event.category)
  return { catalog, products, minPrice: products.length > 0 ? products[0].price : null }
}

export async function generateMetadata({ params }: { params: Params }): Promise<Metadata> {
  const r = resolve(await params)
  if (!r) return {}
  const { products, minPrice } = await load(r)
  const place = `${r.sido.label} ${r.district.name}`
  const title = `${place} ${r.event.noun} 주문`
  const description =
    minPrice !== null
      ? `${place} ${r.event.place}으로 ${r.event.noun}을 보내세요. 지금 주문할 수 있는 ${r.event.noun} ${products.length}개, ${formatPrice(minPrice)}부터. ${r.event.kind === 'FUNERAL' ? '부고' : '청첩장'} 링크만 붙여넣으면 장소와 일정을 읽어 드려요.`
      : `${place} ${r.event.place}으로 ${r.event.noun}을 보내는 방법과 주문 가능한 지역을 안내해 드려요.`
  const meta = pageMetadata(regionPagePath(r.sido, r.district, r.event), title, description)
  // 실제 주문할 상품이 없는 지역은 얇은 페이지라 색인하지 않는다(기획서)
  return minPrice !== null ? meta : { ...meta, robots: NOINDEX }
}

export default async function RegionEventPage({ params }: { params: Params }) {
  const r = resolve(await params)
  if (!r) notFound()
  const { sido, district, event } = r
  const { catalog, products, minPrice } = await load(r)
  const place = `${sido.label} ${district.name}`
  const path = regionPagePath(sido, district, event)
  const faqs = regionFaqs(place, event, minPrice)
  const shown = products.slice(0, MAX_PRODUCTS)
  const otherEvents = EVENT_PAGES.filter((e) => e.slug !== event.slug)
  const otherDistricts = sido.districts.filter((d) => d.slug !== district.slug)

  const jsonLd = [
    {
      '@context': 'https://schema.org',
      '@type': 'BreadcrumbList',
      itemListElement: [
        { '@type': 'ListItem', position: 1, name: '홈', item: SITE_URL },
        { '@type': 'ListItem', position: 2, name: sido.label, item: `${SITE_URL}/${sido.slug}` },
        { '@type': 'ListItem', position: 3, name: `${district.name} ${event.noun}`, item: `${SITE_URL}${path}` },
      ],
    },
    {
      '@context': 'https://schema.org',
      '@type': 'FAQPage',
      mainEntity: faqs.map((f) => ({
        '@type': 'Question',
        name: f.question,
        acceptedAnswer: { '@type': 'Answer', text: f.answer },
      })),
    },
    ...(shown.length > 0
      ? [
          {
            '@context': 'https://schema.org',
            '@type': 'ItemList',
            name: `${place} ${event.noun}`,
            itemListElement: shown.map((p, index) => ({
              '@type': 'ListItem',
              position: index + 1,
              item: {
                '@type': 'Product',
                name: p.name,
                category: event.noun,
                offers: {
                  '@type': 'Offer',
                  price: p.price,
                  priceCurrency: 'KRW',
                  availability: 'https://schema.org/InStock',
                  url: `${SITE_URL}${path}`,
                  seller: { '@type': 'Organization', name: p.vendorName },
                  areaServed: place,
                },
              },
            })),
          },
        ]
      : []),
  ]

  return (
    <>
      <HomeHeader />
      <main className="flex-1 px-5 pb-10 pt-6 lg:py-10">
        <nav aria-label="위치" className="text-xs text-gray-500">
          <Link href="/">홈</Link> › <Link href={`/${sido.slug}`}>{sido.label}</Link> ›{' '}
          <span>
            {district.name} {event.noun}
          </span>
        </nav>
        <h1 className="mt-2 text-2xl font-bold leading-snug lg:text-3xl">
          {place} {event.noun} 주문
        </h1>
        <p className="mt-2 text-sm text-gray-600 lg:text-base">
          {minPrice !== null
            ? `지금 ${place}에서 주문할 수 있는 ${event.noun}은 ${products.length}개, ${formatPrice(minPrice)}부터예요.`
            : catalog.ok
              ? `아직 ${place}에서 ${event.noun}을 받는 꽃집이 없어요. 다른 지역이나 다른 화환을 찾아보세요.`
              : '지금 상품 정보를 불러오지 못했어요. 잠시 후 다시 확인하거나 지역으로 꽃집을 찾아보세요.'}
        </p>

        {shown.length > 0 && (
          <section className="mt-6">
            <h2 className="text-lg font-semibold">
              {place}에서 주문할 수 있는 {event.noun}
            </h2>
            <ul className="mt-3 divide-y divide-gray-100 rounded-xl border border-gray-200">
              {shown.map((p) => (
                <li key={p.id} className="flex items-center justify-between gap-3 px-4 py-3">
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium text-gray-900">{p.name}</p>
                    <p className="truncate text-xs text-gray-500">{p.vendorName}</p>
                  </div>
                  <p className="shrink-0 text-sm font-semibold text-gray-900">{formatPrice(p.price)}</p>
                </li>
              ))}
            </ul>
            {products.length > shown.length && (
              <p className="mt-2 text-xs text-gray-500">외 {products.length - shown.length}개 상품</p>
            )}
          </section>
        )}

        <div className="mt-6 flex flex-col gap-2 sm:flex-row">
          <Link
            href={regionPickerHref(sido, district, event)}
            className="flex flex-1 items-center justify-center gap-2 rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white"
          >
            <MapPin className="size-5" aria-hidden />
            {district.name} 꽃집 보기
          </Link>
          <Link
            href="/"
            className="flex flex-1 items-center justify-center gap-2 rounded-xl border border-gray-300 py-3.5 text-base font-semibold text-gray-700"
          >
            <ClipboardPaste className="size-5" aria-hidden />
            {event.kind === 'FUNERAL' ? '부고' : '청첩장'} 링크로 주문하기
          </Link>
        </div>

        <section className="mt-8">
          <h2 className="text-lg font-semibold">주문 방법</h2>
          <ol className="mt-3 list-decimal space-y-1.5 pl-5 text-sm text-gray-700">
            <li>
              {event.kind === 'FUNERAL' ? '부고 문자나 부고 링크' : '청첩 문자나 모바일 청첩장 링크'}를 붙여넣으면{' '}
              {event.place}과 일정을 읽어 드려요. 없으면 직접 적어도 돼요.
            </li>
            <li>{place}에서 주문을 받는 꽃집과 상품을 가격과 함께 골라 드려요.</li>
            <li>받는 분·리본 문구·보내는 분을 적어 주문해요.</li>
          </ol>
        </section>

        <section className="mt-8">
          <h2 className="text-lg font-semibold">자주 묻는 질문</h2>
          <div className="mt-3 divide-y divide-gray-100 rounded-xl border border-gray-200">
            {faqs.map((f) => (
              <details key={f.question} className="group px-4 py-3">
                <summary className="cursor-pointer list-none text-sm font-medium text-gray-900">{f.question}</summary>
                <p className="mt-2 text-sm leading-relaxed text-gray-600">{f.answer}</p>
              </details>
            ))}
          </div>
        </section>

        <section className="mt-8">
          <h2 className="text-lg font-semibold">다른 화환</h2>
          <ul className="mt-3 flex flex-wrap gap-2">
            {otherEvents.map((e) => (
              <li key={e.slug}>
                <Link
                  href={regionPagePath(sido, district, e)}
                  className="block rounded-full border border-gray-200 px-3.5 py-1.5 text-sm text-gray-700"
                >
                  {district.name} {e.noun}
                </Link>
              </li>
            ))}
          </ul>
        </section>

        <section className="mt-8">
          <h2 className="text-lg font-semibold">
            {sido.label} 다른 구 {event.noun}
          </h2>
          <ul className="mt-3 grid grid-cols-3 gap-2 sm:grid-cols-4 lg:grid-cols-5">
            {otherDistricts.map((d) => (
              <li key={d.slug}>
                <Link
                  href={regionPagePath(sido, d, event)}
                  className="block rounded-lg border border-gray-200 px-3 py-2 text-center text-sm text-gray-700"
                >
                  {d.name}
                </Link>
              </li>
            ))}
          </ul>
        </section>
      </main>
      <JsonLd data={jsonLd} />
    </>
  )
}
