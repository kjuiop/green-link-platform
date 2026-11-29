'use client'

import { useEffect, type ReactNode } from 'react'
import { useRouter } from 'next/navigation'
import { Loader2 } from 'lucide-react'
import { useDraft, useHydrated } from '@/lib/draft/draftStore'
import type { EventInfo, Product, VendorSummary } from '@/types/wreath'

export interface ReadyDraft {
  event: EventInfo
  vendor: VendorSummary | null
  product: Product | null
}

type Need = 'event' | 'region' | 'order'

export function DraftGate({ need, children }: { need: Need; children: (draft: ReadyDraft) => ReactNode }) {
  const router = useRouter()
  const hydrated = useHydrated()
  const draft = useDraft()
  const { event, vendor, product } = draft

  const ok =
    need === 'event'
      ? !!event
      : need === 'region'
        ? !!event && !!event.sido && !!event.sigungu
        : !!event && !!vendor && !!product

  useEffect(() => {
    if (hydrated && !ok) router.replace('/')
  }, [hydrated, ok, router])

  if (!hydrated || !ok || !event) {
    return (
      <div className="flex flex-1 items-center justify-center py-20 text-gray-400">
        <Loader2 className="size-6 animate-spin" aria-label="불러오는 중" />
      </div>
    )
  }
  return <>{children({ event, vendor, product })}</>
}
