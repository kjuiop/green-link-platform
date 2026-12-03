import { delay } from './mockDelay'
import { MOCK_REGIONS } from '@/mocks/regions'
import { MOCK_VENDORS } from '@/mocks/vendors'
import { MOCK_MEMBER } from '@/mocks/member'
import { DEMO_SAMPLES } from '@/mocks/samples'
import { BRAND_SLUG } from '@/lib/brand'
import { toReadResult, type ReadEventResponse } from './readEventMapper'
import { parseNaturalDate } from '@/lib/naturalDate'
import { parsePreference, type PreferenceIntent } from '@/lib/preferenceParser'
import { orderStore } from '@/lib/draft/draftStore'
import { authStore } from '@/lib/auth/authStore'
import { samePhone } from '@/lib/format'
import { calcPoints } from '@/lib/points'
import type {
  CreateOrderInput,
  Member,
  Order,
  Product,
  ReadInput,
  ReadResult,
  RegionOption,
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
      headers: { 'Content-Type': 'application/json' },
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

export async function interpretAnswer(slot: 'scheduledAt', text: string): Promise<string | null> {
  await delay(500)
  return slot === 'scheduledAt' ? parseNaturalDate(text) : null
}

export async function interpretPreference(text: string): Promise<PreferenceIntent> {
  await delay(600)
  return parsePreference(text, MOCK_REGIONS)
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
