import type {
  EventInfo,
  EventKind,
  MissingField,
  ReadFailure,
  ReadResult,
  ReadStatus,
  RegionOption,
  ScheduleCandidate,
  SlotKey,
} from '@/types/wreath'

/** shop-api POST /api/shop/brands/{slug}/ai/read-event(-image) 응답 */
export interface ReadEventResponse {
  status: ReadStatus
  source: 'TEXT' | 'PARSER' | 'AI' | 'IMAGE'
  failureReason: ReadFailure | null
  event: {
    kind: EventKind
    venueName: string
    address: string
    scheduledAt: string
    targetName: string
    hostName: string
    missingFields: MissingField[]
    evidence: Partial<Record<'venueName' | 'scheduledAt' | 'targetName', string>>
    scheduleCandidates: ScheduleCandidate[]
  }
}

/** 주소 첫 토큰의 정식 명칭 → 지역 목록의 약칭. 목록에 약칭으로 들어 있다(예: 서울, 경기). */
const SIDO_ALIASES: Record<string, string> = {
  서울특별시: '서울',
  서울시: '서울',
  부산광역시: '부산',
  대구광역시: '대구',
  인천광역시: '인천',
  광주광역시: '광주',
  대전광역시: '대전',
  울산광역시: '울산',
  세종특별자치시: '세종',
  경기도: '경기',
  강원도: '강원',
  강원특별자치도: '강원',
  충청북도: '충북',
  충청남도: '충남',
  전라북도: '전북',
  전북특별자치도: '전북',
  전라남도: '전남',
  경상북도: '경북',
  경상남도: '경남',
  제주특별자치도: '제주',
  제주도: '제주',
}

/**
 * 주소에서 시도·시군구를 찾는다. 둘 다 지역 목록에 있을 때만 채우고, 아니면 둘 다 비워 대화에서 지역을 묻는다.
 * 예) "경기 수원시 권선구 세화로 116" → 경기 / 수원시
 */
/** 주소의 시도 표기(정식 명칭 포함)를 지역 목록의 약칭으로 바꾼다. 예) 서울특별시 → 서울 */
export function normalizeSido(sido: string): string {
  const trimmed = sido.trim()
  return SIDO_ALIASES[trimmed] ?? trimmed
}

export function deriveRegion(address: string, regions: RegionOption[]): { sido: string; sigungu: string } {
  const [first = '', second = ''] = address.trim().split(/\s+/)
  const sido = SIDO_ALIASES[first] ?? first
  const option = regions.find((r) => r.sido === sido)
  // 세종 주소는 시군구 없이 도로명이 바로 온다(세종특별자치시 한누리대로 …) → 지역 표의 '세종시'
  const sigungu = sido === '세종' ? '세종시' : second
  if (!option || !option.sigunguList.includes(sigungu)) return { sido: '', sigungu: '' }
  return { sido, sigungu }
}

const KINDS: EventKind[] = ['FUNERAL', 'WEDDING', 'OTHER']
const STATUSES: ReadStatus[] = ['READ', 'PARTIAL', 'FAILED']

export function toReadResult(res: ReadEventResponse, regions: RegionOption[]): ReadResult {
  const e = res.event
  const address = e.address ?? ''
  const evidence: Partial<Record<SlotKey, string>> = {}
  for (const key of ['venueName', 'scheduledAt', 'targetName'] as const) {
    if (e.evidence?.[key]) evidence[key] = e.evidence[key]
  }
  const event: EventInfo = {
    kind: KINDS.includes(e.kind) ? e.kind : 'OTHER',
    source: 'PASTE',
    venueName: e.venueName ?? '',
    address,
    ...deriveRegion(address, regions),
    scheduledAt: e.scheduledAt ?? '',
    targetName: e.targetName ?? '',
    hostName: e.hostName ?? '',
    missingFields: e.missingFields ?? [],
    evidence,
    scheduleCandidates: e.scheduleCandidates ?? [],
  }
  return {
    event,
    status: STATUSES.includes(res.status) ? res.status : 'FAILED',
    failureReason: res.failureReason ?? null,
  }
}
