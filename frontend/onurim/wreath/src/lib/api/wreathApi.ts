import { DEMO_SAMPLES } from '@/mocks/samples'
import { BRAND_SLUG } from '@/lib/brand'
import { CONVERSATION_HEADER, conversationId } from '@/lib/conversationLog'
import { normalizeSido, toReadResult, type ReadEventResponse } from './readEventMapper'
import { toPreferenceIntent, type InterpretResponse } from './interpretMapper'
import { parseNaturalDate } from '@/lib/naturalDate'
import { parsePreference, type PreferenceIntent } from '@/lib/preferenceParser'
import { orderStore } from '@/lib/draft/draftStore'
import { authStore } from '@/lib/auth/authStore'
import { calcPoints } from '@/lib/points'
import { emptyEvent } from '@/lib/event'
import { REGION_TABLE } from '@/lib/regionTable'
import { formatPhoneInput } from '@/lib/format'
import type { OrderProgress,
  PointSummary,
  PlaceOption,
  CreateOrderInput,
  EventKind,
  Gender,
  Member,
  Order,
  OrderStatus,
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

/** 붙여넣은 문구·링크를 shop-api 가 읽는다. */
export async function readEvent(input: ReadInput): Promise<ReadResult> {
  return postRead('read-event', { text: input.text })
}

/** 캡처 이미지(줄인 JPEG 의 base64)를 함께 보낸 문구와 같이 shop-api 가 읽는다. 이미지는 저장되지 않는다. */
export async function readEventImage(image: string, text: string): Promise<ReadResult> {
  return postRead('read-event-image', { image, text: text || undefined })
}

async function postRead(path: string, body: object): Promise<ReadResult> {
  let res: Response
  try {
    res = await fetch(`/api/shop/brands/${BRAND_SLUG}/ai/${path}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', [CONVERSATION_HEADER]: conversationId() },
      body: JSON.stringify(body),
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

/** 결제창(토스 결제위젯)을 띄울 클라이언트 키. 결제 준비 전이면 null */
export async function fetchPaymentClientKey(): Promise<string | null> {
  try {
    const res = await fetch(`/api/shop/brands/${BRAND_SLUG}/payment-config`)
    if (!res.ok) return null
    return ((await res.json()) as { clientKey?: string }).clientKey ?? null
  } catch {
    return null
  }
}

/**
 * 토스 결제 승인(서버가 금액·기한 확인 후 승인). 성공하면 브라우저 주문 사본도 결제 완료로 바꾼다.
 * 같은 결제를 다시 보내도(새로고침) 서버가 한 번만 처리한다.
 */
export async function confirmPayment(orderNo: string, paymentKey: string, amount: number): Promise<void> {
  const res = await postOrderApi(`orders/${encodeURIComponent(orderNo)}/payment/confirm`, { paymentKey, amount })
  if (!res.ok) throw await orderError(res, '결제를 승인하지 못했어요. 잠시 후 다시 시도해 주세요.')
  const saved = (await res.json()) as OrderResponse
  orderStore.set(
    orderStore
      .getSnapshot()
      .map((o) => (o.orderNo === saved.orderNo ? { ...o, status: toOrderStatus(saved.status), expiresAt: saved.expiresAt } : o)),
  )
}

export function attachOrderToMember(orderNo: string, member: Member) {
  orderStore.set(
    orderStore
      .getSnapshot()
      .map((o) => (o.orderNo === orderNo ? { ...o, memberId: member.id, earnedPoints: calcPoints(o.amount) } : o)),
  )
}

interface OrderResponse {
  orderNo: string
  status: string
  progress?: OrderProgress
  acceptedAt?: string | null
  completedAt?: string | null
  totalAmount: number
  expiresAt: string
  createdAt: string
  deliveryAt: string
  receiverName: string
  deliveryAddress: string
  deliveryAddressDetail: string | null
  ribbonLeft: string | null
  ribbonRight: string | null
  ordererName: string
  placeName: string | null
  sido: string | null
  sigungu: string | null
  eventKind: string | null
  memo: string | null
  items: { name: string; vendorName: string; quantity: number; unitPrice: number; lineAmount: number }[]
}

/** shop 주문 오류 코드 → 고객 문구. 모르는 코드는 서버 메시지 */
const ORDER_ERRORS: Record<string, string> = {
  SHOP_ORDER_001: '장소 이름·주소·받는 분·보내는 분 정보를 확인해 주세요.',
  SHOP_ORDER_003: '이 상품은 지금 주문할 수 없어요. 꽃집을 다시 골라 주세요.',
  SHOP_ORDER_005: '배송 일시를 지금부터 3시간 이후로 골라 주세요.',
  SHOP_ORDER_006: '요청이 너무 많아요. 잠시 후 다시 시도해 주세요.',
  SHOP_ORDER_008: '주문을 찾지 못했어요. 주문 조회에서 확인해 주세요.',
}

const ORDER_STATUSES: OrderStatus[] = ['PAYMENT_PENDING', 'EXPIRED', 'PAID', 'ORDERED', 'ORDER_FAILED']
const toOrderStatus = (status: string): OrderStatus =>
  ORDER_STATUSES.find((s) => s === status) ?? 'PAYMENT_PENDING'

async function postOrderApi(path: string, body: unknown): Promise<Response> {
  try {
    return await fetch(`/api/shop/brands/${BRAND_SLUG}/${path}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', [CONVERSATION_HEADER]: conversationId() },
      body: JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, null, '네트워크 연결을 확인해 주세요.')
  }
}

async function orderError(res: Response, fallback: string): Promise<ApiError> {
  const body = (await res.json().catch(() => null)) as { code?: string; message?: string } | null
  const code = body?.code ?? null
  return new ApiError(res.status, code, (code && ORDER_ERRORS[code]) || body?.message || fallback)
}

/** 휴대폰 인증번호 문자를 보낸다(1분 간격, 하루 10회). 번호는 하이픈이 있어도 된다. */
export async function sendPhoneVerification(phone: string): Promise<void> {
  const res = await postOrderApi('phone-verifications', { phone })
  if (!res.ok) throw await orderError(res, '인증번호를 보내지 못했어요. 잠시 후 다시 시도해 주세요.')
}

/** 인증번호를 확인하고 가입에 함께 보낼 1회용 인증 토큰(10분)을 받는다. */
export async function confirmPhoneVerification(phone: string, code: string): Promise<string> {
  const res = await postOrderApi('phone-verifications/confirm', { phone, code })
  if (!res.ok) throw await orderError(res, '인증하지 못했어요. 잠시 후 다시 시도해 주세요.')
  const body = (await res.json()) as { verificationToken: string }
  return body.verificationToken
}

/** shop-api 회원 정보(본인). 토큰은 프록시가 httpOnly 쿠키로 두고 화면에는 오지 않는다. */
interface MemberResponse {
  id: number
  loginId: string | null
  name: string
  phone: string
  gender: Gender | null
  ageRange: string | null
  birthday: string | null
  birthyear: string | null
  marketingAgreed: boolean
  hasPassword: boolean
  optionalAgreed: boolean
  marketingAgreedAt: string | null
}

function toMember(m: MemberResponse): Member {
  return {
    id: String(m.id),
    // 카카오가 이름을 주지 않아 이름 없이 가입된 회원(#1038 이전)은 '회원'으로 부른다
    nickname: m.loginId ?? (m.name?.trim() || '회원'),
    name: m.name,
    phone: formatPhoneInput(m.phone),
    ribbonLeft: '',
    gender: m.gender ?? undefined,
    ageRange: m.ageRange ?? undefined,
    birthday: m.birthday ?? undefined,
    birthyear: m.birthyear ?? undefined,
    marketingAgreed: m.marketingAgreed,
    marketingAgreedAt: m.marketingAgreedAt ?? undefined,
    optionalAgreed: m.optionalAgreed,
    hasPassword: m.hasPassword,
  }
}

const MEMBER_ERRORS: Record<string, string> = {
  SHOP_MEMBER_001: '가입 정보를 다시 확인해 주세요.',
  SHOP_MEMBER_002: '이미 사용 중인 아이디예요. 다른 아이디를 입력해 주세요.',
  SHOP_MEMBER_003: '이미 가입된 휴대폰 번호예요. 로그인해 주세요.',
  SHOP_PHONE_009: '휴대폰 인증 시간이 지났어요. 인증번호를 다시 받아 주세요.',
  SHOP_MEMBER_018: '지금 쓰는 번호예요. 다른 번호를 입력해 주세요.',
  SHOP_MEMBER_019: '이미 다른 계정에서 쓰는 번호예요.',
  SHOP_MEMBER_012: '이 휴대폰 번호는 다른 카카오 계정과 연결되어 있어요. 아이디로 로그인해 주세요.',
  SHOP_MEMBER_022: '이름을 1~50자로 입력해 주세요.',
  SHOP_MEMBER_020: '카카오 가입 시간이 지났어요. 카카오 로그인을 다시 해 주세요.',
}

async function memberApi(method: 'GET' | 'POST' | 'PATCH', path: string, body?: unknown): Promise<Response> {
  try {
    return await fetch(`/api/shop/brands/${BRAND_SLUG}/${path}`, {
      method,
      headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, null, '네트워크 연결을 확인해 주세요.')
  }
}

async function memberError(res: Response, fallback: string): Promise<ApiError> {
  const body = (await res.json().catch(() => null)) as { code?: string; message?: string } | null
  const code = body?.code ?? null
  return new ApiError(res.status, code, (code && MEMBER_ERRORS[code]) || body?.message || fallback)
}

async function signedIn(res: Response): Promise<Member> {
  const data = (await res.json()) as { member: MemberResponse }
  const member = toMember(data.member)
  authStore.set(member)
  return member
}

interface MemberOrderResponse {
  order: OrderResponse
  ordererPhone: string
}

export interface SignupInput {
  loginId: string
  password: string
  name: string
  phone: string
  verificationToken: string
  age14Agreed: boolean
  termsAgreed: boolean
  privacyAgreed: boolean
  optionalAgreed: boolean
  marketingAgreed: boolean
  termsVersion: string
  privacyVersion: string
  gender?: string
  ageRange?: string
  birthday?: string
  birthyear?: string
}

/** 일반 회원가입. 성공하면 바로 로그인 상태가 된다(회원 쿠키). */
export async function signup(input: SignupInput): Promise<Member> {
  const res = await memberApi('POST', 'customers/signup', input)
  if (!res.ok) throw await memberError(res, '가입하지 못했어요. 잠시 후 다시 시도해 주세요.')
  return signedIn(res)
}

/** 카카오 가입 마치기: 카카오가 주지 않은 이름·번호(문자 인증)를 받아 가입한다(가입 대기표는 서버 쿠키) */
export async function completeKakaoSignup(input: {
  name?: string
  phone?: string
  verificationToken?: string
}): Promise<Member> {
  let res: Response
  try {
    res = await fetch('/api/auth/kakao/complete', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(input),
    })
  } catch {
    throw new ApiError(0, null, '네트워크 연결을 확인해 주세요.')
  }
  if (!res.ok) throw await memberError(res, '가입하지 못했어요. 잠시 후 다시 시도해 주세요.')
  return signedIn(res)
}

/** 아이디·비밀번호 로그인 */
export async function loginWithPassword(loginId: string, password: string): Promise<Member> {
  if (!loginId.trim() || !password) throw new ApiError(400, null, '아이디와 비밀번호를 입력해 주세요.')
  const res = await memberApi('POST', 'customers/login', { loginId: loginId.trim(), password })
  if (!res.ok) throw await memberError(res, '로그인하지 못했어요. 잠시 후 다시 시도해 주세요.')
  return signedIn(res)
}

/** 휴대폰 인증 토큰으로 비밀번호를 새로 정한다. 로그인은 하지 않고 아이디를 돌려준다. */
export async function resetPassword(phone: string, verificationToken: string, newPassword: string): Promise<string> {
  const res = await memberApi('POST', 'customers/password-reset', {
    phone: phone.replace(/\D/g, ''),
    verificationToken,
    newPassword,
  })
  if (!res.ok) throw await memberError(res, '비밀번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.')
  return ((await res.json()) as { loginId: string }).loginId
}

export interface ProfileUpdateInput {
  name: string
  optionalAgreed: boolean
  gender?: string
  ageRange?: string
  birthday?: string
  birthyear?: string
  marketingAgreed: boolean
}

/** 내 정보 수정(이름·선택 정보 동의/철회·광고 수신 동의/철회). 화면 회원 정보도 갱신한다. */
export async function updateMe(input: ProfileUpdateInput): Promise<Member> {
  const res = await memberApi('PATCH', 'customers/me', input)
  if (!res.ok) throw await memberError(res, '저장하지 못했어요. 잠시 후 다시 시도해 주세요.')
  const member = toMember((await res.json()) as MemberResponse)
  authStore.set(member)
  return member
}

/** 비밀번호 변경. 다른 기기 로그인은 끊기고, 지금 기기의 회원 쿠키는 프록시가 새 토큰으로 바꾼다. */
export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  const res = await memberApi('POST', 'customers/me/password', { currentPassword, newPassword })
  if (!res.ok) throw await memberError(res, '비밀번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.')
}

/**
 * 휴대폰 번호 변경(새 번호 문자 인증 토큰 + 비밀번호가 있는 회원은 현재 비밀번호).
 * 같은 번호 비회원 주문은 내 주문으로 합쳐지고, 다른 기기 로그인은 끊긴다(지금 기기 쿠키는 프록시가 교체).
 */
export async function changePhone(phone: string, verificationToken: string, password: string | null): Promise<Member> {
  const res = await memberApi('POST', 'customers/me/phone', {
    phone: phone.replace(/\D/g, ''),
    verificationToken,
    ...(password ? { password } : {}),
  })
  if (!res.ok) throw await memberError(res, '휴대폰 번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.')
  return signedIn(res)
}

/** 회원 탈퇴. 성공하면 서버(프록시)가 회원 쿠키를 지우고 화면 상태도 비운다. */
export async function withdrawMember(password: string | null): Promise<void> {
  const res = await memberApi('POST', 'customers/me/withdraw', password ? { password } : {})
  if (!res.ok) throw await memberError(res, '탈퇴하지 못했어요. 잠시 후 다시 시도해 주세요.')
  authStore.reset()
}

/** 회원 쿠키로 내 정보. 로그인하지 않았거나 만료면 null, 서버·네트워크 오류는 예외. */
export async function fetchMe(): Promise<Member | null> {
  const res = await memberApi('GET', 'customers/me')
  // 204: 로그인 쿠키가 없어 프록시가 바로 비회원으로 답함
  if (res.status === 204 || res.status === 401 || res.status === 403) return null
  if (!res.ok) throw await memberError(res, '회원 정보를 불러오지 못했어요.')
  return toMember((await res.json()) as MemberResponse)
}

/** 내 포인트(잔액·적립 예정·최근 50건). 로그인하지 않았으면 null. */
export async function fetchMyPoints(): Promise<PointSummary | null> {
  const res = await memberApi('GET', 'customers/me/points')
  if (res.status === 401 || res.status === 403) return null
  if (!res.ok) throw await memberError(res, '포인트를 불러오지 못했어요.')
  return (await res.json()) as PointSummary
}

/** 보내는 분 추천 한 줄(#1142·#1144). phone 은 숫자만. PRIMARY: 계정 대표번호, CONTACT: 꽃집이 등록한 연락처, ORDER: 지난 주문 */
export interface SenderSuggestion {
  name: string
  phone: string
  source: 'PRIMARY' | 'CONTACT' | 'ORDER'
}

/** 회사 공용 계정 주문용 보내는 분 추천(#1142). 로그인하지 않았거나 불러오지 못하면 빈 목록(주문은 직접 입력으로 계속) */
export async function fetchMySenders(): Promise<SenderSuggestion[]> {
  try {
    const res = await memberApi('GET', 'customers/me/senders')
    if (!res.ok) return []
    return (await res.json()) as SenderSuggestion[]
  } catch {
    return []
  }
}

/** 회원 주문(최근 50건). 로그인하지 않았으면 빈 목록. */
export async function fetchMyOrders(): Promise<Order[]> {
  const res = await memberApi('GET', 'customers/me/orders')
  if (res.status === 401 || res.status === 403) return []
  if (!res.ok) throw await memberError(res, '주문을 불러오지 못했어요.')
  return ((await res.json()) as MemberOrderResponse[]).map((m) => {
    // 본인 주문: 내 주문 화면이 진행 상태를 최신으로 다시 조회(주문번호+휴대폰)할 수 있게 휴대폰을 채운다
    const order = fromOrderResponse(m.order)
    return { ...order, form: { ...order.form, senderPhone: formatPhoneInput(m.ordererPhone) } }
  })
}

/**
 * shop 에 주문을 저장한다(결제 대기, 결제 연동 전). 완료 화면·내 주문용으로 브라우저에도 사본을 둔다.
 * 배송 완료 사진은 보내는 분(주문자) 휴대폰으로 간다. 받는 분 휴대폰은 선택.
 */
export async function createOrder(input: CreateOrderInput): Promise<Order> {
  const { event, form, vendor, product } = input
  const res = await postOrderApi('orders', {
    ordererName: form.senderName.trim(),
    ordererPhone: form.senderPhone,
    receiverName: form.receiverName.trim(),
    receiverPhone: form.receiverPhone.trim() || null,
    deliveryAddress: form.address.trim(),
    deliveryAddressDetail: form.addressDetail.trim() || null,
    deliveryAt: `${form.deliveryAt.slice(0, 16)}:00`,
    ribbonLeft: form.ribbonLeft.trim() || form.senderName.trim(),
    ribbonRight: form.ribbonRight.trim(),
    placeName: form.placeName.trim() || null,
    sido: event.sido || null,
    sigungu: event.sigungu || null,
    eventKind: event.kind,
    memo: form.memo.trim() || null,
    items: [{ productId: Number(product.id), quantity: 1 }],
  })
  if (!res.ok) throw await orderError(res, '주문을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.')
  const saved = (await res.json()) as OrderResponse
  const member = authStore.getSnapshot()
  const order: Order = {
    orderNo: saved.orderNo,
    createdAt: saved.createdAt,
    event,
    form,
    vendorId: vendor.id,
    vendorName: vendor.name,
    vendorPhone: vendor.phone,
    productId: product.id,
    productName: product.name,
    amount: saved.totalAmount,
    status: toOrderStatus(saved.status),
    expiresAt: saved.expiresAt,
    ...(member && { memberId: member.id, earnedPoints: calcPoints(saved.totalAmount) }),
  }
  orderStore.set([order, ...orderStore.getSnapshot()])
  return order
}

/** 서버 주문 → 화면용. 조회 응답에는 휴대폰·꽃집 ID 가 없다(개인정보·내부 정보) */
function fromOrderResponse(o: OrderResponse): Order {
  const item = o.items[0]
  const kind: EventKind = o.eventKind === 'FUNERAL' || o.eventKind === 'WEDDING' ? o.eventKind : 'OTHER'
  return {
    orderNo: o.orderNo,
    createdAt: o.createdAt,
    event: {
      ...emptyEvent('MANUAL'),
      kind,
      venueName: o.placeName ?? '',
      address: o.deliveryAddress,
      sido: o.sido ?? '',
      sigungu: o.sigungu ?? '',
      scheduledAt: '',
    },
    form: {
      ribbonLeft: o.ribbonLeft ?? '',
      ribbonRight: o.ribbonRight ?? '',
      senderName: o.ordererName,
      senderPhone: '',
      memo: o.memo ?? '',
      placeName: o.placeName ?? '',
      address: o.deliveryAddress,
      addressDetail: o.deliveryAddressDetail ?? '',
      deliveryAt: o.deliveryAt.slice(0, 16),
      receiverName: o.receiverName,
      receiverPhone: '',
    },
    vendorId: '',
    vendorName: item?.vendorName ?? '',
    vendorPhone: '',
    productId: '',
    productName: item?.name ?? '',
    amount: o.totalAmount,
    status: toOrderStatus(o.status),
    expiresAt: o.expiresAt,
    progress: o.progress,
    acceptedAt: o.acceptedAt ?? null,
    completedAt: o.completedAt ?? null,
  }
}

/** 주문번호 + 주문자 휴대폰으로 shop 주문을 찾는다. 없으면 null */
export async function lookupOrder(orderNo: string, phone: string): Promise<Order | null> {
  const res = await postOrderApi('orders/lookup', { orderNo: orderNo.trim().toUpperCase(), phone })
  if (res.status === 404) return null
  if (!res.ok) throw await orderError(res, '주문을 조회하지 못했어요. 잠시 후 다시 시도해 주세요.')
  return fromOrderResponse((await res.json()) as OrderResponse)
}
