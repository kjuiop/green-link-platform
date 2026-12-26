import { formatPrice } from '@/lib/format'
import type { EventKind, ProductCategory } from '@/types/wreath'

/**
 * 검색 유입용 지역×행사 페이지의 주소 표. 1단계는 서울 25개 구(기획서 진행 순서).
 * 구 이름은 온우림 지역 목록(src/lib/regionTable.ts)과 같은 글자를 쓴다(vendors API 조회값).
 */
export interface District {
  slug: string
  name: string
}

export interface SidoPage {
  slug: string
  /** vendors API 의 시도 값(약칭) */
  name: string
  /** 화면·제목용 */
  label: string
  districts: District[]
}

export const SIDO_PAGES: SidoPage[] = [
  {
    slug: 'seoul',
    name: '서울',
    label: '서울',
    districts: [
      { slug: 'gangnam', name: '강남구' },
      { slug: 'gangdong', name: '강동구' },
      { slug: 'gangbuk', name: '강북구' },
      { slug: 'gangseo', name: '강서구' },
      { slug: 'gwanak', name: '관악구' },
      { slug: 'gwangjin', name: '광진구' },
      { slug: 'guro', name: '구로구' },
      { slug: 'geumcheon', name: '금천구' },
      { slug: 'nowon', name: '노원구' },
      { slug: 'dobong', name: '도봉구' },
      { slug: 'dongdaemun', name: '동대문구' },
      { slug: 'dongjak', name: '동작구' },
      { slug: 'mapo', name: '마포구' },
      { slug: 'seodaemun', name: '서대문구' },
      { slug: 'seocho', name: '서초구' },
      { slug: 'seongdong', name: '성동구' },
      { slug: 'seongbuk', name: '성북구' },
      { slug: 'songpa', name: '송파구' },
      { slug: 'yangcheon', name: '양천구' },
      { slug: 'yeongdeungpo', name: '영등포구' },
      { slug: 'yongsan', name: '용산구' },
      { slug: 'eunpyeong', name: '은평구' },
      { slug: 'jongno', name: '종로구' },
      { slug: 'jung', name: '중구' },
      { slug: 'jungnang', name: '중랑구' },
    ],
  },
]

export interface EventPage {
  slug: string
  kind: EventKind
  category: ProductCategory
  /** 근조화환 / 축하화환 */
  noun: string
  /** 근조 / 결혼 축하 */
  label: string
  /** 화환을 받는 곳 */
  place: string
}

export const EVENT_PAGES: EventPage[] = [
  { slug: 'geunjo', kind: 'FUNERAL', category: 'MEMORIAL', noun: '근조화환', label: '근조', place: '장례식장' },
  { slug: 'chukha', kind: 'WEDDING', category: 'ANNIVERSARY', noun: '축하화환', label: '결혼 축하', place: '예식장' },
]

export function findSido(slug: string): SidoPage | undefined {
  return SIDO_PAGES.find((s) => s.slug === slug)
}

export function findDistrict(sido: SidoPage, slug: string): District | undefined {
  return sido.districts.find((d) => d.slug === slug)
}

export function findEvent(slug: string): EventPage | undefined {
  return EVENT_PAGES.find((e) => e.slug === slug)
}

export function regionPagePath(sido: SidoPage, district: District, event: EventPage): string {
  return `/${sido.slug}/${district.slug}/${event.slug}`
}

/** 지역 찾기 화면을 이 지역·행사로 미리 채워 여는 주소. */
export function regionPickerHref(sido: SidoPage, district: District, event: EventPage): string {
  const query = new URLSearchParams({ kind: event.kind, sido: sido.name, sigungu: district.name })
  return `/region?${query}`
}

export interface Faq {
  question: string
  answer: string
}

/** 화면과 FAQPage 구조화 데이터에 같이 쓴다. 근거 없는 약속(당일배송·마감 시각 등)은 넣지 않는다. */
export function regionFaqs(place: string, event: EventPage, minPrice: number | null): Faq[] {
  const faqs: Faq[] = []
  if (event.kind === 'FUNERAL') {
    faqs.push({
      question: `${place} 장례식장으로 근조화환을 보내려면 어떻게 하나요?`,
      answer:
        '부고 문자나 부고 링크를 붙여넣으면 장례식장과 일정을 읽어 그 지역에서 주문을 받는 꽃집을 골라 드려요. 부고가 없으면 지역으로 꽃집을 찾은 뒤 장례식장 이름과 주소를 직접 적어도 돼요.',
    })
  } else {
    faqs.push({
      question: `${place} 예식장으로 결혼 축하화환을 보내려면 어떻게 하나요?`,
      answer:
        '모바일 청첩장 링크나 청첩 문자를 붙여넣으면 예식장과 예식 일시를 읽어 그 지역에서 주문을 받는 꽃집을 골라 드려요. 지역으로 꽃집을 찾은 뒤 예식장 이름과 주소를 직접 적어도 돼요.',
    })
  }
  if (minPrice !== null) {
    faqs.push({
      question: `${place} ${event.noun} 가격은 얼마인가요?`,
      answer: `지금 ${place}에서 주문할 수 있는 ${event.noun}은 ${formatPrice(minPrice)}부터예요. 꽃집과 상품에 따라 가격이 달라요.`,
    })
  }
  if (event.kind === 'FUNERAL') {
    faqs.push(
      {
        question: '근조화환은 언제까지 보내야 하나요?',
        answer:
          '보통 발인 전에 도착하도록 보내고, 조문이 많은 빈소를 차린 첫날·둘째 날에 많이 보내요. 주문서에는 가장 빠른 배송 시간이 미리 채워지고, 필요하면 바꿀 수 있어요.',
      },
      {
        question: '근조화환 리본에는 뭐라고 쓰나요?',
        answer:
          "한쪽 리본에는 '謹弔'나 '삼가 故人의 冥福을 빕니다' 같은 추모 문구를, 다른 쪽 리본에는 보내는 분 이름이나 회사·단체 이름을 써요.",
      },
    )
  } else {
    faqs.push(
      {
        question: '결혼 축하화환은 언제 도착해야 하나요?',
        answer: '보통 예식이 시작되기 전에 도착하도록 보내요. 주문할 때 예식 일시를 함께 알려 주세요.',
      },
      {
        question: '결혼 축하화환 리본에는 뭐라고 쓰나요?',
        answer:
          "한쪽 리본에는 '祝 結婚'이나 '결혼을 진심으로 축하합니다' 같은 축하 문구를, 다른 쪽 리본에는 보내는 분 이름이나 회사·단체 이름을 써요.",
      },
    )
  }
  faqs.push({
    question: '주문한 화환은 어떻게 확인하나요?',
    answer: '주문 조회에서 주문번호와 주문하신 분 휴대폰 번호를 넣으면 진행 상태를 볼 수 있어요.',
  })
  return faqs
}
