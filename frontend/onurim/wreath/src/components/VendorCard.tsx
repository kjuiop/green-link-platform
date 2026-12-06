'use client'

import { useState } from 'react'
import { Flower2, Phone, TriangleAlert } from 'lucide-react'
import { PhotoTile } from '@/components/PhotoTile'
import { VendorPhotoGallery } from '@/components/VendorPhotoGallery'
import { formatPrice } from '@/lib/format'
import { URGENT_LEAD_HOURS, hasVendorStats, isRated } from '@/lib/vendorRecommend'
import type { Product, Vendor } from '@/types/wreath'

const THUMB_COUNT = 4

interface VendorCardProps {
  vendor: Vendor
  products: Product[]
  selectedProductId: string | null
  onSelect: (vendor: Vendor, product: Product) => void
  tag?: string
  tight: boolean
}

const badge = 'rounded-full bg-gray-100 px-2.5 py-1 text-xs font-medium text-gray-700'

/** 배송 기록이 아직 없는 꽃집(지금 실제 데이터 전부)은 배지를 그리지 않는다. */
function StatBadges({ vendor }: { vendor: Vendor }) {
  const { totalDeliveries, onTimeRate, avgAcceptMinutes, accuracyRate, minLeadHours } = vendor.stats
  if (!hasVendorStats(vendor)) return null
  return (
    <ul className="mt-3 flex flex-wrap gap-1.5">
      {isRated(vendor) ? (
        <>
          <li className={badge}>정시 배송 {onTimeRate}%</li>
          <li className={badge}>평균 {avgAcceptMinutes}분 내 수락</li>
          <li className={badge}>리본·상품 정확도 {accuracyRate}%</li>
          <li className={badge}>{totalDeliveries.toLocaleString('ko-KR')}건 배송</li>
        </>
      ) : (
        <li className="rounded-full bg-gray-100 px-2.5 py-1 text-xs font-medium text-gray-500">
          평가 부족 · 신규 꽃집
        </li>
      )}
      {minLeadHours !== null && (
        <li className={minLeadHours <= URGENT_LEAD_HOURS ? 'rounded-full bg-amber-100 px-2.5 py-1 text-xs font-medium text-amber-800' : badge}>
          {minLeadHours <= URGENT_LEAD_HOURS ? '긴급 가능 · ' : ''}최소 {minLeadHours}시간 전 주문
        </li>
      )}
    </ul>
  )
}

function RecentPhotos({ vendor }: { vendor: Vendor }) {
  const [openIndex, setOpenIndex] = useState<number | null>(null)
  const photos = vendor.recentPhotos
  if (photos.length === 0) return null
  const shown = photos.slice(0, THUMB_COUNT)
  const rest = photos.length - THUMB_COUNT

  return (
    <div className="mt-3">
      <p className="mb-1.5 text-xs font-medium text-gray-500">최근 배송 사진</p>
      <ul className="flex gap-2">
        {shown.map((photo, i) => (
          <li key={photo.id} className="relative size-16 shrink-0 overflow-hidden rounded-xl">
            <button
              type="button"
              onClick={() => setOpenIndex(i)}
              aria-label={`${photo.productName} 배송 사진 크게 보기`}
              className="size-full"
            >
              <PhotoTile photo={photo} />
              {rest > 0 && i === THUMB_COUNT - 1 && (
                <span className="absolute inset-0 flex items-center justify-center bg-black/50 text-sm font-semibold text-white">
                  +{rest}
                </span>
              )}
            </button>
          </li>
        ))}
      </ul>
      {openIndex !== null && (
        <VendorPhotoGallery
          vendorName={vendor.name}
          photos={photos}
          startIndex={openIndex}
          onClose={() => setOpenIndex(null)}
        />
      )}
    </div>
  )
}

export function VendorCard({ vendor, products, selectedProductId, onSelect, tag, tight }: VendorCardProps) {
  return (
    <section className="rounded-2xl border border-gray-200 bg-white p-4">
      {tag && (
        <p className="mb-2">
          <span className="inline-block rounded-full bg-brand-50 px-2.5 py-1 text-xs font-semibold text-brand-700">{tag}</span>
        </p>
      )}

      <div className="flex items-start justify-between gap-3">
        <div>
          <h2 className="text-base font-bold">{vendor.name}</h2>
          {vendor.phone && (
            <p className="mt-0.5 flex items-center gap-1 text-xs text-gray-500">
              <Phone className="size-3" aria-hidden />
              {vendor.phone}
            </p>
          )}
        </div>
        <p className="shrink-0 text-sm text-gray-500">
          <span className="font-semibold text-gray-900">{formatPrice(vendor.minPrice)}</span>부터
        </p>
      </div>

      {tight && (
        <p role="note" className="mt-3 flex items-start gap-2 rounded-xl bg-amber-50 px-3 py-2.5 text-sm text-amber-800">
          <TriangleAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
          <span>
            일정이 촉박해요. 이 꽃집은 최소 {vendor.stats.minLeadHours}시간 전 주문이 필요해요.{' '}
            {vendor.phone ? (
              <a href={`tel:${vendor.phone}`} className="font-semibold underline">
                전화로 확인해 주세요
              </a>
            ) : (
              '주문 전에 꽃집에 확인해 주세요.'
            )}
          </span>
        </p>
      )}

      <StatBadges vendor={vendor} />
      <RecentPhotos vendor={vendor} />

      {products.length === 0 ? (
        <p className="mt-3 text-sm text-gray-400">선택한 종류의 상품이 없어요.</p>
      ) : (
        <ul className="mt-3 divide-y divide-gray-100">
          {products.map((product) => {
            const selected = product.id === selectedProductId
            return (
              <li key={product.id} className="flex items-center gap-3 py-3">
                <div className="flex size-14 shrink-0 items-center justify-center rounded-xl bg-gray-100 text-gray-400">
                  <Flower2 className="size-6" aria-hidden />
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium">{product.name}</p>
                  <p className="text-sm font-semibold">{formatPrice(product.price)}</p>
                </div>
                <button
                  type="button"
                  onClick={() => onSelect(vendor, product)}
                  aria-pressed={selected}
                  className={`shrink-0 rounded-full px-4 py-2 text-sm font-semibold ${
                    selected ? 'bg-brand-600 text-white' : 'border border-gray-300 text-gray-700'
                  }`}
                >
                  {selected ? '선택됨' : '선택'}
                </button>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
