'use client'

import { useEffect, useMemo, useState } from 'react'
import { useRouter } from 'next/navigation'
import { Loader2, MapPin, SearchX } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { DraftGate, type ReadyDraft } from '@/components/DraftGate'
import { VendorCard } from '@/components/VendorCard'
import { listVendors } from '@/lib/api/wreathApi'
import { PRODUCT_CATEGORIES, defaultCategory } from '@/lib/categories'
import { eventKindLabel } from '@/lib/event'
import { formatPrice, formatScheduledAt } from '@/lib/format'
import { patchDraft } from '@/lib/draft/draftStore'
import {
  VENDOR_SORTS,
  isTightSchedule,
  sortVendors,
  topPick,
  type CategoryFilter,
  type VendorSortKey,
} from '@/lib/vendorSort'
import type { Product, Vendor } from '@/types/wreath'

interface Loaded {
  key: string
  vendors: Vendor[] | null
}

function VendorList({ draft }: { draft: ReadyDraft }) {
  const router = useRouter()
  const { event, vendor: selectedVendor, product: selectedProduct } = draft
  const key = `${event.sido}/${event.sigungu}`
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [category, setCategory] = useState<CategoryFilter>(defaultCategory(event.kind))
  const [sort, setSort] = useState<VendorSortKey>('RECOMMENDED')
  const [now] = useState(() => Date.now())

  useEffect(() => {
    let cancelled = false
    listVendors(event.sido, event.sigungu)
      .then((vendors) => {
        if (!cancelled) setLoaded({ key, vendors })
      })
      .catch(() => {
        if (!cancelled) setLoaded({ key, vendors: null })
      })
    return () => {
      cancelled = true
    }
  }, [event.sido, event.sigungu, key])

  const loading = loaded?.key !== key
  const vendors = loading ? null : loaded.vendors
  const sorted = useMemo(() => (vendors ? sortVendors(vendors, sort, category) : null), [vendors, sort, category])

  function select(vendor: Vendor, product: Product) {
    patchDraft({ vendor: { id: vendor.id, name: vendor.name, phone: vendor.phone }, product })
  }

  const filters: { value: CategoryFilter; label: string }[] = [{ value: 'ALL', label: '전체' }, ...PRODUCT_CATEGORIES]
  const canNext = !!selectedVendor && !!selectedProduct

  return (
    <>
      <StepHeader title="꽃집 선택" backHref={event.source === 'REGION' ? '/region' : '/confirm'} step={2} />
      <main className="flex-1 px-5 py-5">
        <div className="mb-4 rounded-2xl bg-white p-4 text-sm">
          <p className="flex items-center gap-1.5 font-semibold">
            <MapPin className="size-4 text-brand-600" aria-hidden />
            {event.sido} {event.sigungu}
          </p>
          <p className="mt-1 text-gray-500">
            {eventKindLabel(event.kind)}
            {event.venueName && ` · ${event.venueName}`}
            {event.scheduledAt && ` · ${formatScheduledAt(event.scheduledAt)}`}
          </p>
        </div>

        <div role="radiogroup" aria-label="상품 종류" className="-mx-5 mb-4 flex gap-2 overflow-x-auto px-5">
          {filters.map((f) => (
            <button
              key={f.value}
              type="button"
              role="radio"
              aria-checked={category === f.value}
              onClick={() => setCategory(f.value)}
              className={`shrink-0 rounded-full border px-3.5 py-2 text-sm font-medium ${
                category === f.value ? 'border-brand-600 bg-brand-600 text-white' : 'border-gray-300 bg-white text-gray-700'
              }`}
            >
              {f.label}
            </button>
          ))}
        </div>

        <div role="radiogroup" aria-label="정렬" className="-mx-5 mb-4 flex gap-2 overflow-x-auto px-5">
          {VENDOR_SORTS.map((s) => (
            <button
              key={s.value}
              type="button"
              role="radio"
              aria-checked={sort === s.value}
              onClick={() => setSort(s.value)}
              className={`shrink-0 rounded-full px-3 py-1.5 text-xs font-medium ${
                sort === s.value ? 'bg-gray-900 text-white' : 'bg-gray-100 text-gray-700'
              }`}
            >
              {s.label}
            </button>
          ))}
        </div>

        {loading && (
          <div className="flex items-center justify-center py-16 text-gray-400">
            <Loader2 className="size-6 animate-spin" aria-label="꽃집을 찾는 중" />
          </div>
        )}

        {!loading && vendors === null && (
          <p role="alert" className="py-16 text-center text-sm text-red-600">
            꽃집 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.
          </p>
        )}

        {vendors && vendors.length === 0 && (
          <div className="flex flex-col items-center gap-2 py-16 text-center text-gray-500">
            <SearchX className="size-8" aria-hidden />
            <p className="text-sm">이 지역에서 주문을 받는 꽃집이 아직 없어요.</p>
            <button type="button" onClick={() => router.push('/region')} className="text-sm font-semibold text-brand-700">
              다른 지역 찾아보기
            </button>
          </div>
        )}

        {sorted && sorted.length > 0 && (
          <div className="space-y-3">
            {sorted.map((vendor) => (
              <VendorCard
                key={vendor.id}
                vendor={vendor}
                products={vendor.products.filter((p) => category === 'ALL' || p.category === category)}
                selectedProductId={selectedVendor?.id === vendor.id ? (selectedProduct?.id ?? null) : null}
                onSelect={select}
                pick={topPick(vendor, sort, sorted, category)}
                tight={isTightSchedule(event.scheduledAt, vendor.stats.minLeadHours, now)}
              />
            ))}
          </div>
        )}
      </main>

      <div className="sticky bottom-0 border-t border-gray-100 bg-white p-4">
        {canNext && (
          <p className="mb-2 truncate text-xs text-gray-500">
            {selectedVendor.name} · {selectedProduct.name} · {formatPrice(selectedProduct.price)}
          </p>
        )}
        <button
          type="button"
          onClick={() => router.push('/order')}
          disabled={!canNext}
          className="w-full rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          주문서 작성
        </button>
      </div>
    </>
  )
}

export default function VendorsPage() {
  return <DraftGate need="region">{(draft) => <VendorList draft={draft} />}</DraftGate>
}
