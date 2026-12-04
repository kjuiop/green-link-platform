import { delay } from './mockDelay'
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
import { REGION_TABLE } from '@/lib/regionTable'
import type {
  PlaceOption,
  CreateOrderInput,
  EventKind,
  Member,
  Order,
  Product,
  ProductCategory,
  ReadInput,
  ReadResult,
  RegionOption,
  ScheduleCandidate,
  Vendor,
  VendorStats,
  VendorSummary,
} from '@/types/wreath'

interface RegionResponse {
  sido: string
  whole: boolean
  sigunguList: string[]
}

const SIDO_ORDER = REGION_TABLE.map((r) => r.sido)
/** 상품 노출·꽃집 지역이 바뀌면(동기화 10분 주기) 새로고침 없이도 반영되도록 5분만 보관한다. */
const REGIONS_TTL_MS = 5 * 60_000
let regionsCache: { promise: Promise<RegionOption[]>; at: number } | null = null

/**
 * 주문 가능한 지역(판매 상품이 있는 꽃집의 배송 지역). 5분 동안 재사용하고, 실패하면 다음 호출 때 다시 불러온다.
 * 꽃집이 시도 전체를 배송하면(whole) 그 시도의 시군구를 전국 표에서 모두 채운다.
 */
export function loadRegions(): Promise<RegionOption[]> {
  if (!regionsCache || Date.now() - regionsCache.at > REGIONS_TTL_MS) {
    const promise = fetchRegions().catch((e: unknown) => {
      if (regionsCache?.promise === promise) regionsCache = null
      throw e
    })
    regionsCache = { promise, at: Date.now() }
  }
  return regionsCache.promise
}

/** 지역 목록이 필요한 해석(주소·지역 변경)용. 불러오지 못하면 빈 목록 → 지역을 다시 묻는다. */
async function regionsOrEmpty(): Promise<RegionOption[]> {
  return loadRegions().catch(() => [])
}

async function fetchRegions(): Promise<RegionOption[]> {
  const res = await fetch(`/api/shop/brands/${BRAND_SLUG}/regions`)
  if (!res.ok) throw new ApiError(res.status, null, '지역 목록을 불러오지 못했어요.')
  const data = (await res.json()) as RegionResponse[]
  return data
    .map((r) => {
      const all = REGION_TABLE.find((t) => t.sido === r.sido)?.sigunguList ?? []
      const listed = r.whole ? all : all.filter((name) => r.sigunguList.includes(name))
      // 표에 없는 시군구(온우림에 직접 적힌 이름)도 버리지 않고 뒤에 붙인다
      const extra = r.whole ? [] : r.sigunguList.filter((name) => !all.includes(name))
      return { sido: r.sido, sigunguList: [...listed, ...extra] }
    })
    .filter((r) => r.sigunguList.length > 0)
    .sort((a, b) => sidoRank(a.sido) - sidoRank(b.sido))
}

function sidoRank(sido: string): number {
  const i = SIDO_ORDER.indexOf(sido)
  return i < 0 ? SIDO_ORDER.length : i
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
  return toReadResult((await res.json()) as ReadEventResponse, await regionsOrEmpty())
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
      .map((p) => {
        const sido = normalizeSido(p?.sido ?? '')
        // 세종은 시군구가 없다(서버가 비워 보냄) → 지역 표의 '세종시'
        return { ...p, sido, sigungu: sido === '세종' && !p.sigungu ? '세종시' : p.sigungu }
      })
      .filter((p) => p?.name && p.address && p.sido && p.sigungu)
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
  const ruled = parsePreference(text, await regionsOrEmpty())
  if (!ruled.unrecognized) return ruled
  const res = await postInterpret({ kind: 'PREFERENCE', text: text.trim() })
  if (!res?.understood) return ruled
  const intent = toPreferenceIntent(res)
  return intent.unrecognized ? ruled : intent
}

interface VendorResponse {
  id: number
  name: string
  minPrice: number
  products: { id: number; name: string; category: string | null; salePrice: number }[]
}

/** 화환 사이트라 근조·축하·쌀화환·꽃만 보여 준다(난·관엽 등은 제외). */
const WREATH_CATEGORIES: ProductCategory[] = ['MEMORIAL', 'ANNIVERSARY', 'RICE_WREATH', 'FLOWER']

/** 꽃집별 배송 기록(성적)은 아직 없다. 생기면 서버 응답으로 채운다. */
const NO_STATS: VendorStats = {
  totalDeliveries: 0,
  onTimeRate: null,
  avgAcceptMinutes: null,
  accuracyRate: null,
  minLeadHours: null,
}

function toVendor(v: VendorResponse): Vendor | null {
  const products: Product[] = v.products
    .filter((p) => WREATH_CATEGORIES.includes(p.category as ProductCategory))
    .map((p) => ({
      id: String(p.id),
      name: p.name,
      category: p.category as ProductCategory,
      price: p.salePrice,
      imageUrl: null,
    }))
  if (products.length === 0) return null
  return {
    id: String(v.id),
    name: v.name,
    phone: '',
    regions: [],
    products,
    minPrice: Math.min(...products.map((p) => p.price)),
    stats: NO_STATS,
    recentPhotos: [],
  }
}

/** 그 지역을 배송하는 꽃집(실제 판매 상품·판매가). 오류는 throw → 화면이 "불러오지 못했어요". */
export async function listVendors(sido: string, sigungu: string): Promise<Vendor[]> {
  const query = new URLSearchParams({ sido, sigungu })
  let res: Response
  try {
    res = await fetch(`/api/shop/brands/${BRAND_SLUG}/vendors?${query}`)
  } catch {
    throw new ApiError(0, null, '네트워크 연결을 확인해 주세요.')
  }
  if (!res.ok) throw new ApiError(res.status, null, '꽃집 목록을 불러오지 못했어요.')
  const data = (await res.json()) as VendorResponse[]
  return data
    .map(toVendor)
    .filter((v): v is Vendor => v !== null)
    .sort((a, b) => a.minPrice - b.minPrice || a.name.localeCompare(b.name, 'ko'))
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

/** 이전 주문 다시 담기. 주문 지역의 꽃집 목록에서 같은 꽃집·상품을 찾는다(판매가는 지금 값). */
export async function getVendorProduct(
  vendorId: string,
  productId: string,
  sido: string,
  sigungu: string,
): Promise<{ vendor: VendorSummary; product: Product } | null> {
  const vendor = (await listVendors(sido, sigungu)).find((v) => v.id === vendorId)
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
