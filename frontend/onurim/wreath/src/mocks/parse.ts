import type { EventInfo } from '@/types/wreath'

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
}

export function parseMock(input: string): EventInfo | null {
  if (/일부/.test(input)) {
    return {
      ...FUNERAL_SAMPLE,
      address: '',
      sido: '',
      sigungu: '',
      scheduledAt: '',
      missingFields: ['address', 'scheduledAt'],
    }
  }
  if (/부고|장례|빈소|발인/.test(input)) return FUNERAL_SAMPLE
  if (/청첩|결혼|예식|웨딩/.test(input)) return WEDDING_SAMPLE
  return null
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
    label: '인식 실패',
    text: '안녕하세요, 내용을 복사해 왔어요.',
  },
]
