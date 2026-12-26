import { EvidenceLine } from './ChatBubble'
import { isFilled, slotsFor, isSenderFilled, slotLabel, slotValue, type SenderField } from '@/lib/conversation'
import { eventKindLabel } from '@/lib/event'
import type { EventInfo, SenderInfo, SlotKey } from '@/types/wreath'

interface EventSummaryCardProps {
  event: EventInfo
  sender: SenderInfo
  onEditSender: (field: SenderField) => void
  onEdit: (slot: SlotKey) => void
  onEditKind: () => void
  onConfirm: () => void
}

function Row({
  label,
  value,
  evidence,
  onEdit,
}: {
  label: string
  value: string
  evidence?: string
  onEdit: () => void
}) {
  return (
    <div className="flex items-start justify-between gap-3 py-3">
      <div className="min-w-0">
        <p className="text-xs text-gray-500">{label}</p>
        <p className={`mt-0.5 break-words text-sm font-medium ${value ? '' : 'text-gray-400'}`}>
          {value || '입력 안 함'}
        </p>
        {evidence && <EvidenceLine text={evidence} />}
      </div>
      <button
        type="button"
        onClick={onEdit}
        aria-label={`${label} 수정`}
        className="shrink-0 rounded-full border border-gray-300 px-3 py-1 text-xs font-medium text-gray-700"
      >
        수정
      </button>
    </div>
  )
}

export function EventSummaryCard({ event, sender, onEditSender, onEdit, onEditKind, onConfirm }: EventSummaryCardProps) {
  const requiredReady =
    slotsFor(event.kind).filter((slot) => slot !== 'targetName').every((slot) => isFilled(slot, event)) && isSenderFilled(sender)

  return (
    <section aria-label="행사 정보 요약" className="rounded-2xl bg-white p-4 shadow-sm">
      <div className="divide-y divide-gray-100">
        <Row label="행사 종류" value={eventKindLabel(event.kind)} onEdit={onEditKind} />
        {slotsFor(event.kind).map((slot) => (
          <Row
            key={slot}
            label={slotLabel(slot, event.kind)}
            value={slotValue(slot, event)}
            evidence={event.evidence[slot]}
            onEdit={() => onEdit(slot)}
          />
        ))}
        <Row label="보내는 분 성함" value={sender.name} onEdit={() => onEditSender('senderName')} />
        <Row label="보내는 분 휴대폰" value={sender.phone} onEdit={() => onEditSender('senderPhone')} />
      </div>
      <button
        type="button"
        disabled={!requiredReady}
        onClick={onConfirm}
        className="mt-3 w-full rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
      >
        맞아요, 꽃집 보러가기
      </button>
    </section>
  )
}
