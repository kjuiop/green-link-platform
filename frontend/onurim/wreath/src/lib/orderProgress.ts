// 주문 진행 상태 조회(주문번호 + 보내는 분 휴대폰). 주문 조회 API 는 IP당 시간당 30회라(장례식장 와이파이처럼 IP 공유)
// 확인 결과를 10분간 이 탭(sessionStorage)에 저장해 다시 묻지 않는다. 내 주문 목록·채팅 문의가 같이 쓴다.
import { lookupOrder } from '@/lib/api/wreathApi'
import { eventKindLabel } from '@/lib/event'
import { formatCreatedAt } from '@/lib/format'
import type { Order, OrderProgress, OrderStatus } from '@/types/wreath'

const CACHE_TTL_MS = 10 * 60 * 1000
const CACHE_KEY = 'wreath.orderProgress.v2'

type Cached = Record<string, { at: number; order: Order }>

function readCache(): Cached {
  try {
    return JSON.parse(sessionStorage.getItem(CACHE_KEY) ?? '{}') as Cached
  } catch {
    return {}
  }
}

function writeCache(cache: Cached) {
  try {
    sessionStorage.setItem(CACHE_KEY, JSON.stringify(cache))
  } catch {
    // 저장 못 해도 화면은 그대로
  }
}

/** 저장 키: 주문번호 + 휴대폰(숫자만) — 휴대폰이 다르면 저장된 결과를 쓰지 않는다(본인 확인 유지) */
function cacheKey(orderNo: string, phone: string): string {
  return `${orderNo}|${phone.replace(/\D/g, '')}`
}

/** 10분 안에 같은 주문번호·휴대폰으로 확인한 결과(없으면 null) */
function cachedOrder(key: string): Order | null {
  const hit = readCache()[key]
  return hit && Date.now() - hit.at < CACHE_TTL_MS ? hit.order : null
}

/** 서버 주문(S-…)이고 본인 확인용 휴대폰이 저장된 주문만 다시 조회할 수 있다 */
export function refreshable(order: Order): boolean {
  return order.orderNo.startsWith('S-') && !!order.form.senderPhone
}

/** 저장된 결과가 있으면 그대로, 없으면 조회. 찾지 못하면 null, 조회 실패는 예외 */
export async function lookupWithCache(orderNo: string, phone: string): Promise<Order | null> {
  const no = orderNo.trim().toUpperCase()
  const key = cacheKey(no, phone)
  const hit = cachedOrder(key)
  if (hit) return hit
  const found = await lookupOrder(no, phone)
  if (found) rememberOrder(no, phone, found)
  return found
}

/** 직접 조회한 결과도 저장해 내 주문 목록·채팅 문의가 예전 상태를 보여 주지 않게 한다 */
export function rememberOrder(orderNo: string, phone: string, order: Order) {
  const cache = readCache()
  cache[cacheKey(orderNo.trim().toUpperCase(), phone)] = { at: Date.now(), order }
  writeCache(cache)
}

/** 브라우저 사본(연락처·상품)에 서버의 최신 상태·진행만 덮는다 */
export function mergeLatest(order: Order, fresh: Order | null | undefined): Order {
  return fresh
    ? { ...order, status: fresh.status, progress: fresh.progress, acceptedAt: fresh.acceptedAt, completedAt: fresh.completedAt }
    : order
}

/** 채팅 답에 쓰는 문장. 화면 라벨(OrderSummary)은 '결제 대기'처럼 명사형이라 문장 끝에 붙이면 어색하다 */
const PROGRESS_SENTENCE: Record<OrderProgress, string> = {
  PAYMENT_PENDING: '아직 결제 대기 상태예요',
  EXPIRED: '결제 기한이 지났어요',
  PAID: '결제가 끝나 꽃집에 전달하고 있어요',
  WAITING: '꽃집이 주문을 확인하고 있어요',
  PREPARING: '꽃집이 준비하고 있어요',
  DELIVERED: '배송이 끝났어요. 사진은 문자로 보내드렸어요',
  CHECKING: '확인 중이에요, 곧 연락드릴게요',
}

const STATUS_SENTENCE: Record<OrderStatus, string> = {
  PAYMENT_PENDING: PROGRESS_SENTENCE.PAYMENT_PENDING,
  EXPIRED: PROGRESS_SENTENCE.EXPIRED,
  PAID: PROGRESS_SENTENCE.PAID,
  ORDERED: '꽃집에 전달됐어요',
  ORDER_FAILED: PROGRESS_SENTENCE.CHECKING,
}

export function progressSentence(order: Order): string {
  // 탭에 남은 옛 사본(없어진 상태값)은 결제 대기 문장으로
  return order.progress ? PROGRESS_SENTENCE[order.progress] : (STATUS_SENTENCE[order.status] ?? STATUS_SENTENCE.PAYMENT_PENDING)
}

/** 채팅 답 문구: "{장소} {행사} 화환(주문번호)은 {진행 문장}" + 시각 */
export function progressReply(order: Order): string {
  const place = order.form.placeName || order.event.venueName || order.form.address
  const head = `${place ? `${place} ` : ''}${eventKindLabel(order.event.kind)} 화환(${order.orderNo})은`
  const times: string[] = []
  if (order.acceptedAt) times.push(`${formatCreatedAt(order.acceptedAt)} 수락`)
  if (order.progress === 'DELIVERED' && order.completedAt) times.push(`${formatCreatedAt(order.completedAt)} 배송 완료`)
  return `${head} ${progressSentence(order)}${times.length ? ` (${times.join(', ')})` : ''}`
}
