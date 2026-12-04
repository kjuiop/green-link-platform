import { delay } from './mockDelay'
import { MOCK_REGIONS } from '@/mocks/regions'
import { MOCK_VENDORS } from '@/mocks/vendors'
import { MOCK_MEMBER } from '@/mocks/member'
import { DEMO_SAMPLES } from '@/mocks/samples'
import { BRAND_SLUG } from '@/lib/brand'
import { CONVERSATION_HEADER, conversationId } from '@/lib/conversationLog'
import { normalizeSido, toReadResult, type ReadEventResponse } from './readEventMapper'
import { toPreferenceIntent, type InterpretResponse } from './interpretMapper'
import { parseNaturalDate } from '@/lib/naturalDate'
import { parsePreference, type PreferenceIntent } from '@/lib/preferenceParser'
import { orderStore } from '@/lib/draft/draftStore'
import { authStore } from '@/lib/auth/authStore'
import { samePhone } from '@/lib/format'
import { calcPoints } from '@/lib/points'
import type {
  PlaceOption,
  CreateOrderInput,
  EventKind,
  Member,
  Order,
  Product,
  ReadInput,
  ReadResult,
  RegionOption,
  ScheduleCandidate,
  Vendor,
  VendorSummary,
} from '@/types/wreath'

export function getRegionOptions(): RegionOption[] {
  return MOCK_REGIONS
}

export function getDemoSamples(): { label: string; text: string }[] {
  return DEMO_SAMPLES
}

/** 서버 오류. code 는 shop-api 오류 코드(예: SHOP_AI_002 한도 초과), 네트워크 오류는 status 0. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string | null,
    message: string,
  ) {
    super(message)
  }
}

/** 붙여넣은 문구·링크를 shop-api 가 읽는다. 캡처 이미지는 아직 읽지 못해 텍스트만 보낸다(호출부가 이미지 단독 입력을 막는다). */
export async function readEvent(input: ReadInput): Promise<ReadResult> {
  let res: Response
  try {
    res = await fetch(`/api/shop/brands/${BRAND_SLUG}/ai/read-event`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', [CONVERSATION_HEADER]: conversationId() },
      body: JSON.stringify({ text: input.text }),
    })
  } catch {
    throw new ApiError(0, null, '네트워크 연결을 확인해 주세요.')
  }
  if (!res.ok) {
    const body = (await res.json().catch(() => null)) as { code?: string; message?: string } | null
    throw new ApiError(res.status, body?.code ?? null, body?.message ?? '읽는 중 문제가 생겼어요.')
  }
  return toReadResult((await res.json()) as ReadEventResponse, MOCK_REGIONS)
}

const MAX_INTERPRET_TEXT = 300
const MAX_PLACE_QUERY = 100

/**
 * 장소 이름으로 주소 후보를 찾는다(shop-api → 카카오 로컬, 최대 3곳).
 * 키 미설정·장애·한도 초과면 빈 목록 → 고객이 지역을 직접 고른다.
 */
export async function searchPlaces(query: string): Promise<PlaceOption[]> {
  const q = query.trim()
  if (!q || q.length > MAX_PLACE_QUERY) return []
  try {
    const res = await fetch(`/api/shop/brands/${BRAND_SLUG}/places/search`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', [CONVERSATION_HEADER]: conversationId() },
      body: JSON.stringify({ query: q }),
    })
    if (!res.ok) return []
    const data = (await res.json()) as { places?: PlaceOption[] }
    return (data.places ?? [])
      .filter((p) => p?.name && p.address && p.sido && p.sigungu)
      .map((p) => ({ ...p, sido: normalizeSido(p.sido) }))
  } catch {
    return []
  }
}

type InterpretBody =
  | { kind: 'SCHEDULE'; text: string; eventKind: EventKind; knownSchedules: string[] }
  | { kind: 'PREFERENCE'; text: string }

/**
 * 규칙이 못 읽은 한 문장을 shop-api 가 AI 로 해석한다. 키 없음·장애·한도·네트워크 오류는 모두 null 을 돌려
 * 호출부가 지금처럼 되묻기·안내로 이어 가게 한다(고객에게 AI 오류를 따로 보여 주지 않는다).
 */
async function postInterpret(body: InterpretBody): Promise<InterpretResponse | null> {
  if (body.text.length > MAX_INTERPRET_TEXT) return null
  try {
    const res = await fetch(`/api/shop/brands/${BRAND_SLUG}/ai/interpret`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', [CONVERSATION_HEADER]: conversationId() },
      body: JSON.stringify(body),
    })
    if (!res.ok) return null
    return (await res.json()) as InterpretResponse
  } catch {
    return null
  }
}

export interface ScheduleContext {
  eventKind: EventKind
  candidates: ScheduleCandidate[]
}

/** 일시 문장 답변. 규칙(naturalDate)으로 읽으면 AI 를 부르지 않는다. 해석 불가면 null(되묻기). */
export async function interpretAnswer(slot: 'scheduledAt', text: string, context: ScheduleContext): Promise<string | null> {
  if (slot !== 'scheduledAt') return null
  const ruled = parseNaturalDate(text)
  if (ruled) return ruled
  const res = await postInterpret({
    kind: 'SCHEDULE',
    text,
    eventKind: context.eventKind,
    // 서버는 항목마다 100자까지 받는다(넘으면 400 → 해석 없이 되묻기). 값은 yyyy-MM-ddTHH:mm 16자라 라벨을 80자로 자른다.
    knownSchedules: context.candidates.slice(0, 4).map((c) => `${c.label.slice(0, 80)}: ${c.value.slice(0, 16)}`),
  })
  return res?.understood && res.scheduledAt ? res.scheduledAt : null
}

/** 업체 고르기 문장. 규칙(preferenceParser)으로 읽으면 AI 를 부르지 않는다. 해석 불가면 unrecognized(안내 문구). */
export async function interpretPreference(text: string): Promise<PreferenceIntent> {
  const ruled = parsePreference(text, MOCK_REGIONS)
  if (!ruled.unrecognized) return ruled
  const res = await postInterpret({ kind: 'PREFERENCE', text: text.trim() })
  if (!res?.understood) return ruled
  const intent = toPreferenceIntent(res)
  return intent.unrecognized ? ruled : intent
}

export async function listVendors(sido: string, sigungu: string): Promise<Vendor[]> {
  await delay(700)
  return MOCK_VENDORS.filter((v) =>
    v.regions.some((r) => r.sido === sido && (r.sigungu === '전체' || r.sigungu === sigungu)),
  )
}

function newOrderNo(): string {
  const now = new Date()
  const yy = String(now.getFullYear()).slice(2)
  const mm = String(now.getMonth() + 1).padStart(2, '0')
  const dd = String(now.getDate()).padStart(2, '0')
  const seq = String(Math.floor(Math.random() * 10000)).padStart(4, '0')
  return `W${yy}${mm}${dd}${seq}`
}

export async function loginWithKakao(): Promise<Member> {
  await delay(700)
  authStore.set(MOCK_MEMBER)
  return MOCK_MEMBER
}

export async function getVendorProduct(
  vendorId: string,
  productId: string,
): Promise<{ vendor: VendorSummary; product: Product } | null> {
  await delay(300)
  const vendor = MOCK_VENDORS.find((v) => v.id === vendorId)
  const product = vendor?.products.find((p) => p.id === productId)
  if (!vendor || !product) return null
  return { vendor: { id: vendor.id, name: vendor.name, phone: vendor.phone }, product }
}

export function attachOrderToMember(orderNo: string, member: Member) {
  orderStore.set(
    orderStore
      .getSnapshot()
      .map((o) => (o.orderNo === orderNo ? { ...o, memberId: member.id, earnedPoints: calcPoints(o.amount) } : o)),
  )
}

export async function createOrder(input: CreateOrderInput): Promise<Order> {
  await delay(800)
  const member = authStore.getSnapshot()
  const order: Order = {
    orderNo: newOrderNo(),
    createdAt: new Date().toISOString(),
    event: input.event,
    form: input.form,
    vendorId: input.vendor.id,
    vendorName: input.vendor.name,
    vendorPhone: input.vendor.phone,
    productId: input.product.id,
    productName: input.product.name,
    amount: input.product.price,
    status: 'RECEIVED',
    ...(member && { memberId: member.id, earnedPoints: calcPoints(input.product.price) }),
  }
  orderStore.set([order, ...orderStore.getSnapshot()])
  return order
}

export async function lookupOrder(orderNo: string, phone: string): Promise<Order | null> {
  await delay(600)
  const found = orderStore
    .getSnapshot()
    .find((o) => o.orderNo === orderNo.trim().toUpperCase() && samePhone(o.form.senderPhone, phone))
  return found ?? null
}
