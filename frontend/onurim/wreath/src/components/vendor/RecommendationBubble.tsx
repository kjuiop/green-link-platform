'use client'

import { useState, type ComponentProps } from 'react'
import { ChevronDown, TriangleAlert } from 'lucide-react'
import { VendorCard } from '@/components/VendorCard'
import { ChatAvatar } from '@/components/vendor/ChatAvatar'
import { isTightSchedule, type CategoryFilter } from '@/lib/vendorRecommend'
import type { EventInfo, Product, Vendor, VendorChatMessage } from '@/types/wreath'

interface RecommendationBubbleProps {
  message: VendorChatMessage
  expanded: boolean
  vendors: Vendor[]
  category: CategoryFilter
  event: EventInfo
  now: number
  selectedVendorId: string | null
  selectedProductId: string | null
  onSelect: (vendor: Vendor, product: Product) => void
}

const reveal = (index: number) => ({ animationDelay: `${index * 250}ms` })

function Alternative({
  vendor,
  tag,
  line,
  ...card
}: { vendor: Vendor; tag: string; line: string } & Omit<CardProps, 'tag'>) {
  const [open, setOpen] = useState(false)
  return (
    <li className="rounded-2xl border border-gray-200 bg-white">
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-expanded={open}
        className="flex w-full items-start justify-between gap-3 px-4 py-3 text-left"
      >
        <span className="text-sm">
          <span className="mr-2 inline-block rounded-full bg-gray-100 px-2 py-0.5 text-xs font-semibold text-gray-700">{tag}</span>
          {line}
        </span>
        <ChevronDown className={`mt-0.5 size-4 shrink-0 text-gray-400 transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
      </button>
      {open && (
        <div className="px-2 pb-2">
          <VendorCard vendor={vendor} {...card} />
        </div>
      )}
    </li>
  )
}

type CardProps = Pick<
  ComponentProps<typeof VendorCard>,
  'products' | 'selectedProductId' | 'onSelect' | 'tag' | 'tight'
>

export function RecommendationBubble({
  message,
  expanded,
  vendors,
  category,
  event,
  now,
  selectedVendorId,
  selectedProductId,
  onSelect,
}: RecommendationBubbleProps) {
  const byId = new Map(vendors.map((v) => [v.id, v]))
  const top = message.topId ? byId.get(message.topId) : undefined

  function cardProps(vendor: Vendor): Omit<CardProps, 'tag'> {
    return {
      products: vendor.products.filter((p) => category === 'ALL' || p.category === category),
      selectedProductId: selectedVendorId === vendor.id ? selectedProductId : null,
      onSelect,
      tight: isTightSchedule(event.scheduledAt, vendor.stats.minLeadHours, now),
    }
  }

  const lines = message.lines ?? []
  const notes = message.notes ?? []
  const alternatives = (message.alternatives ?? []).flatMap((alt) => {
    const vendor = byId.get(alt.vendorId)
    return vendor ? [{ ...alt, vendor }] : []
  })

  return (
    <div className="flex items-start gap-2 lg:gap-3">
      <ChatAvatar />
      <div className="min-w-0 flex-1 space-y-3 text-sm lg:text-base lg:leading-relaxed">
        <p className="max-w-[85%] rounded-2xl rounded-tl-sm bg-white px-4 py-2.5 shadow-sm motion-safe:animate-reveal lg:max-w-none lg:bg-transparent lg:px-0 lg:shadow-none">
          {message.text}
        </p>

        {expanded && top && (
          <>
            {lines.length > 0 && (
              <ul className="space-y-1 text-gray-700">
                {lines.map((line, i) => (
                  <li key={line} style={reveal(i + 1)} className="flex gap-2 motion-safe:animate-reveal">
                    <span aria-hidden className="text-brand-600">
                      ·
                    </span>
                    {line}
                  </li>
                ))}
              </ul>
            )}

            <div style={reveal(lines.length + 1)} className="motion-safe:animate-reveal">
              <VendorCard vendor={top} tag="제가 고른 곳" {...cardProps(top)} />
            </div>

            {notes.map((note) => (
              <p
                key={note}
                role="note"
                className="flex items-start gap-2 rounded-xl bg-amber-50 px-3 py-2.5 text-sm text-amber-800"
              >
                <TriangleAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
                {note}
              </p>
            ))}

            {alternatives.length > 0 && (
              <div style={reveal(lines.length + 2)} className="motion-safe:animate-reveal">
                <p className="mb-2 font-medium">다른 선택지도 있어요</p>
                <ul className="space-y-2">
                  {alternatives.map((alt) => (
                    <Alternative key={alt.vendorId} vendor={alt.vendor} tag={alt.tag} line={alt.line} {...cardProps(alt.vendor)} />
                  ))}
                </ul>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  )
}
