import { delay } from './mockDelay'
import { MOCK_REGIONS } from '@/mocks/regions'
import { MOCK_VENDORS } from '@/mocks/vendors'
import { MOCK_MEMBER } from '@/mocks/member'
import { DEMO_SAMPLES, readMock } from '@/mocks/parse'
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

export async function readEvent(input: ReadInput): Promise<ReadResult> {
  await delay(1400)
  return readMock(input)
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
