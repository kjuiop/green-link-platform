import type { EventInfo, Member, Order } from '@/types/wreath'

export const MOCK_MEMBER: Member = {
  id: 'member-1',
  nickname: '민수',
  name: '김민수',
  phone: null,
  ribbonLeft: '그린링크 임직원 일동',
}

export const MOCK_POINT_BALANCE = 1200

function event(kind: EventInfo['kind'], venueName: string, sido: string, sigungu: string, scheduledAt: string, targetName: string): EventInfo {
  return {
    kind,
    source: 'MANUAL',
    venueName,
    address: '',
    sido,
    sigungu,
    scheduledAt,
    targetName,
    hostName: '',
    missingFields: [],
    evidence: {},
    scheduleCandidates: [],
  }
}

const PHONE = '010-1234-5678'
const NO_DELIVERY = { placeName: '', address: '', addressDetail: '', deliveryAt: '', receiverName: '', receiverPhone: '' }

export const MOCK_MEMBER_ORDERS: Order[] = [
  {
    orderNo: 'W261112A001',
    createdAt: '2026-11-12T09:20:00',
    event: event('FUNERAL', '서울아산병원 장례식장', '서울', '송파구', '2026-11-13T10:00', '이영희'),
    form: { ribbonLeft: MOCK_MEMBER.ribbonLeft, ribbonRight: '삼가 고인의 명복을 빕니다', senderName: MOCK_MEMBER.name, senderPhone: PHONE, memo: '', ...NO_DELIVERY },
    vendorId: 'v3',
    vendorName: '송파 하늘꽃집',
    vendorPhone: '02-555-0103',
    productId: 'v3-m1',
    productName: '근조 3단 화환',
    amount: 55000,
    status: 'RECEIVED',
    memberId: MOCK_MEMBER.id,
    earnedPoints: 2750,
  },
  {
    orderNo: 'W261020A002',
    createdAt: '2026-10-20T14:05:00',
    event: event('WEDDING', '더채플앤호텔 3층 그랜드홀', '서울', '강남구', '2026-10-24T12:00', '박지훈·최수아'),
    form: { ribbonLeft: MOCK_MEMBER.ribbonLeft, ribbonRight: '축 결혼', senderName: MOCK_MEMBER.name, senderPhone: PHONE, memo: '', ...NO_DELIVERY },
    vendorId: 'v1',
    vendorName: '플로라 강남꽃배달',
    vendorPhone: '02-555-0101',
    productId: 'v1-a1',
    productName: '축하 3단 화환',
    amount: 60000,
    status: 'RECEIVED',
    memberId: MOCK_MEMBER.id,
    earnedPoints: 3000,
  },
]
