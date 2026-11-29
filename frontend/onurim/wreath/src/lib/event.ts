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

export function eventKindLabel(kind: EventKind): string {
  return EVENT_KINDS.find((k) => k.value === kind)?.label ?? kind
}
