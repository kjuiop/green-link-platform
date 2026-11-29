import { emptyEvent } from '@/lib/event'
import type { EventInfo, ReadInput, ReadResult, ReadStatus } from '@/types/wreath'

const FUNERAL_SAMPLE: EventInfo = {
  kind: 'FUNERAL',
  source: 'PASTE',
  venueName: '서울아산병원 장례식장 특실 3호',
  address: '서울 송파구 올림픽로43길 88',
  sido: '서울',
  sigungu: '송파구',
  scheduledAt: '2026-11-30T08:00',
  targetName: '故 김○○',
  hostName: '상주 김○○',
  missingFields: [],
  evidence: {
    venueName: '빈소: 서울아산병원 장례식장 특실 3호',
    region: '장소 이름으로 주소를 찾았어요',
    scheduledAt: '발인: 11월 30일 오전 8시',
    targetName: '故 김○○님 · 상주 김○○',
  },
  scheduleCandidates: [],
}

const WEDDING_SAMPLE: EventInfo = {
  kind: 'WEDDING',
  source: 'PASTE',
  venueName: '더채플앤호텔 3층 그랜드홀',
  address: '서울 강남구 테헤란로 123',
  sido: '서울',
  sigungu: '강남구',
  scheduledAt: '2026-12-06T12:30',
  targetName: '이○○ ♥ 박○○',
  hostName: '혼주 이○○',
  missingFields: [],
  evidence: {
    venueName: '더채플앤호텔 3층 그랜드홀',
    region: '장소 이름으로 주소를 찾았어요',
    scheduledAt: '12월 6일 토요일 낮 12시 30분',
    targetName: '이○○ ♥ 박○○ 결혼합니다',
  },
  scheduleCandidates: [],
}

function statusOf(event: EventInfo): ReadStatus {
  const hasVenue = !!event.venueName.trim()
  const hasRegion = !!event.sido && !!event.sigungu
  const hasSchedule = !!event.scheduledAt
  if (hasVenue && hasRegion && hasSchedule) return 'READ'
  if (hasVenue || hasRegion || hasSchedule || event.scheduleCandidates.length > 0) return 'PARTIAL'
  return 'FAILED'
}

function result(event: EventInfo): ReadResult {
  return { event, status: statusOf(event) }
}

export function readMock(input: ReadInput): ReadResult {
  const text = input.text

  if (input.imageName) {
    return result({
      ...WEDDING_SAMPLE,
      address: '',
      sido: '',
      sigungu: '',
      scheduledAt: '',
      missingFields: ['address', 'scheduledAt'],
      evidence: {
        venueName: '이미지에서 읽음: 더채플앤호텔 3층 그랜드홀',
        targetName: '이미지에서 읽음: 이○○ ♥ 박○○',
      },
    })
  }

  if (/일부/.test(text)) {
    return result({
      ...FUNERAL_SAMPLE,
      address: '',
      sido: '',
      sigungu: '',
      scheduledAt: '',
      missingFields: ['address', 'scheduledAt'],
      evidence: {
        venueName: FUNERAL_SAMPLE.evidence.venueName,
        targetName: FUNERAL_SAMPLE.evidence.targetName,
      },
    })
  }

  if (/입관/.test(text) && /발인/.test(text)) {
    return result({
      ...FUNERAL_SAMPLE,
      scheduledAt: '',
      missingFields: ['scheduledAt'],
      evidence: {
        venueName: FUNERAL_SAMPLE.evidence.venueName,
        region: FUNERAL_SAMPLE.evidence.region,
        targetName: FUNERAL_SAMPLE.evidence.targetName,
      },
      scheduleCandidates: [
        { label: '입관 11월 29일 오후 7시', value: '2026-11-29T19:00', evidence: '입관: 11월 29일 오후 7시' },
        { label: '발인 11월 30일 오전 8시', value: '2026-11-30T08:00', evidence: '발인: 11월 30일 오전 8시' },
      ],
    })
  }

  if (/부고|장례|빈소|발인/.test(text)) return result(FUNERAL_SAMPLE)
  if (/청첩|결혼|예식|웨딩/.test(text)) return result(WEDDING_SAMPLE)
  return { event: emptyEvent('PASTE'), status: 'FAILED' }
}

export const DEMO_SAMPLES: { label: string; text: string }[] = [
  {
    label: '부고 문자',
    text: '[부고] 故 김○○님께서 별세하셨기에 삼가 알려드립니다. 빈소: 서울아산병원 장례식장 특실 3호 / 발인: 11월 30일 오전 8시 / 상주 김○○',
  },
  {
    label: '청첩장 링크',
    text: '[모바일 청첩장] 이○○ ♥ 박○○ 결혼합니다. 12월 6일 토요일 낮 12시 30분 더채플앤호텔 3층 그랜드홀 https://example.com/invite/abc',
  },
  {
    label: '일부만 인식',
    text: '[부고] 故 김○○님 별세, 장소와 일시는 일부 확인이 필요합니다.',
  },
  {
    label: '일정이 둘',
    text: '[부고] 故 김○○님 별세. 빈소: 서울아산병원 장례식장 특실 3호 / 입관: 11월 29일 오후 7시 / 발인: 11월 30일 오전 8시 / 상주 김○○',
  },
  {
    label: '링크만',
    text: 'https://example.com/invite/abc123',
  },
]
