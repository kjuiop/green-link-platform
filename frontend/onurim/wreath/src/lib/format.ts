export function formatPrice(value: number): string {
  return `${value.toLocaleString('ko-KR')}원`
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

/** 일정 후보 버튼용 짧은 표기: `2026-12-30T08:00` → `12/30(수) 08:00`. 형식이 다르면 원문 그대로. */
export function formatShortSchedule(value: string): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(value)
  if (!m) return value
  const [, y, mo, d, h, mi] = m
  const weekday = WEEKDAYS[new Date(Number(y), Number(mo) - 1, Number(d)).getDay()]
  return `${Number(mo)}/${Number(d)}(${weekday}) ${h}:${mi}`
}

/** 일정 후보 표기: `발인 12/30(수) 08:00` */
export function scheduleCandidateText(candidate: { label: string; value: string }): string {
  return `${candidate.label} ${formatShortSchedule(candidate.value)}`
}

export function formatPhoneInput(value: string): string {
  const d = value.replace(/\D/g, '').slice(0, 11)
  if (d.length <= 3) return d
  if (d.length <= 7) return `${d.slice(0, 3)}-${d.slice(3)}`
  if (d.length <= 10) return `${d.slice(0, 3)}-${d.slice(3, 6)}-${d.slice(6)}`
  return `${d.slice(0, 3)}-${d.slice(3, 7)}-${d.slice(7)}`
}

export function isValidPhone(value: string): boolean {
  return /^01\d-\d{3,4}-\d{4}$/.test(value)
}

export function maskPhone(value: string): string {
  const d = value.replace(/\D/g, '')
  if (d.length < 8) return value
  return `${d.slice(0, 3)}-****-${d.slice(-4)}`
}

export function samePhone(a: string, b: string): boolean {
  return a.replace(/\D/g, '') === b.replace(/\D/g, '')
}

export function formatScheduledAt(value: string): string {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('ko-KR', {
    month: 'long',
    day: 'numeric',
    weekday: 'short',
    hour: 'numeric',
    minute: '2-digit',
  }).format(date)
}

export function formatCreatedAt(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('ko-KR', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(date)
}
