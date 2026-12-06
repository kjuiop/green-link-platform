import { MapPin } from 'lucide-react'
import { eventKindLabel } from '@/lib/event'
import { formatScheduledAt } from '@/lib/format'
import { conditionSummary } from '@/lib/vendorRecommend'
import type { EventInfo, Preference } from '@/types/wreath'

export function ConditionBar({
  event,
  preference,
  withStats,
}: {
  event: EventInfo
  preference: Preference
  withStats: boolean
}) {
  const place = [`${event.sido} ${event.sigungu}`, eventKindLabel(event.kind), event.scheduledAt && formatScheduledAt(event.scheduledAt)]
    .filter(Boolean)
    .join(' · ')
  return (
    <div className="border-b border-gray-100 bg-white px-5 py-2.5 text-xs">
      <p className="flex items-center gap-1.5 font-semibold text-gray-800">
        <MapPin className="size-3.5 shrink-0 text-gray-500" aria-hidden />
        <span className="truncate">{place}</span>
      </p>
      <p className="mt-0.5 truncate text-gray-500">기억하고 있어요 · {conditionSummary(preference, withStats)}</p>
    </div>
  )
}
