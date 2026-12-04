import type { EventInfo, EventKind, EventSource, MissingField } from '@/types/wreath'

export const EVENT_KINDS: { value: EventKind; label: string }[] = [
  { value: 'FUNERAL', label: '근조' },
  { value: 'WEDDING', label: '축하(결혼)' },
  { value: 'OTHER', label: '기타 축하' },
]

export const ALL_MISSING: MissingField[] = ['venueName', 'address', 'scheduledAt', 'targetName']

export function emptyEvent(source: EventSource): EventInfo {
  return {
    kind: 'FUNERAL',
    source,
    venueName: '',
    address: '',
    sido: '',
    sigungu: '',
    scheduledAt: '',
    targetName: '',
    hostName: '',
    missingFields: source === 'REGION' ? [] : ALL_MISSING,
    evidence: {},
    scheduleCandidates: [],
  }
}

export function computeMissing(event: EventInfo): MissingField[] {
  const missing: MissingField[] = []
  if (!event.venueName.trim()) missing.push('venueName')
  if (!event.address.trim()) missing.push('address')
  if (!event.scheduledAt) missing.push('scheduledAt')
  if (!event.targetName.trim()) missing.push('targetName')
  return missing
}

/**
 * 받는 분 후보: 근조는 상주, 결혼은 혼주(없으면 신랑·신부), 그 외는 대상. 모르면 빈 값 — 대화에서 묻는다.
 * '유족' 같은 대체값은 넣지 않는다(온우림 발주는 받는 분 성함 직접 입력).
 */
export function suggestedReceiver(event: EventInfo): string {
  const host = event.hostName.trim()
  const target = event.targetName.trim()
  if (event.kind === 'FUNERAL') return host
  if (event.kind === 'WEDDING') return host || target
  return target || host
}

export function eventKindLabel(kind: EventKind): string {
  return EVENT_KINDS.find((k) => k.value === kind)?.label ?? kind
}
