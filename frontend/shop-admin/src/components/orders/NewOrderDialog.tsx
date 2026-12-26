'use client'

import { useEffect, useImperativeHandle, useMemo, useRef, useState, type Ref } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { ProductPhoto } from '@/components/products/ProductPhoto'
import { SigunguCombobox } from '@/components/orders/SigunguCombobox'
import { RibbonPhraseChips } from '@/components/orders/RibbonPhraseChips'
import { SIDO, sigunguOptions } from '@/data/regions'
import { ApiError } from '@/lib/api/client'
import { fetchIntakeCustomerContext, fetchOrder, receiveOrder, reviseOrder, searchIntakeCustomers, searchIntakeOwnProducts, searchIntakeProducts } from '@/lib/api/orderApi'
import { previewOrderPoints } from '@/lib/api/pointApi'
import { deliveryPlace } from '@/lib/deliveryPlace'
import { sourceText, type PointPlan } from '@/types/point'
import { formatPhone, formatPhoneInput } from '@/lib/phone'
import { CASH_RECEIPT_TYPE_LABEL, type CashReceiptType } from '@/types/customer'
import {
  CUSTOMER_ORDER_STATUS_LABEL,
  DELIVERY_TIME_CUSTOM_MAX,
  DELIVERY_TIME_TYPE_LABEL,
  DELIVERY_TIME_TYPES,
  DUPLICATE_FIELD_LABEL,
  formatDelivery,
  hasDeliveryTime,
  ORDER_CHANNEL_LABEL,
  PAYMENT_TERMS_LABEL,
  SELECTABLE_PAYMENT_TERMS,
  type AdminOrderDetail,
  type DeliveryTimeType,
  type DuplicateCandidate,
  type DuplicateField,
  type EventKind,
  type IntakeCustomer,
  type IntakeCustomerContext,
  type SenderSuggestion,
  type IntakeOwnProduct,
  type IntakeProduct,
  type OrderChannel,
  type PaymentTerms,
  type ReceiveOrderBody,
} from '@/types/order'

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`
// 화원(FLORIST)은 #1138 에서 없어졌다 — 1138 SQL 전 남은 값은 기업으로 보여 준다
/** 주문자 추천 출처 표시(#1142·#1144) */
const SENDER_SOURCE_SUFFIX: Record<SenderSuggestion['source'], string> = { PRIMARY: ' · 대표', CONTACT: ' · 연락처', ORDER: '' }

const SEGMENT_LABEL: Record<IntakeCustomerContext['segment'], string> = { PERSONAL: '개인', BUSINESS: '기업', FLORIST: '기업' }

/** 직원이 고를 수 있는 접수 경로(AI flower 는 고객이 직접 주문) */
const CHANNELS: OrderChannel[] = ['PHONE', 'SMS', 'KAKAO', 'SHOP', 'OTHER']
const EVENT_KINDS: { value: EventKind; label: string; receiver: string; receiverHint: string }[] = [
  { value: 'FUNERAL', label: '장례식', receiver: '상주', receiverHint: '예: 김현우 상주' },
  { value: 'WEDDING', label: '결혼식', receiver: '신랑·신부', receiverHint: '예: 박상민 ♥ 이수민' },
  { value: 'OTHER', label: '기타', receiver: '받는 분', receiverHint: '받는 분 이름' },
]
const HOURS = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, '0'))
const MINUTES = ['00', '10', '20', '30', '40', '50']
/** 서버와 같은 한도(ReceiveOrderRequest.items @Size(max = 10)) */
const MAX_LINES = 10
const SELECT_CLASS = 'h-9 rounded-md border border-input bg-white px-2 text-sm'
const TEXTAREA_CLASS = 'w-full rounded-md border border-input px-3 py-2 text-sm outline-none focus:border-gray-400'

interface Line {
  key: string
  saleSettingId: number | null
  /** 자체 상품(#1099): 상품명·규격은 상품 값 그대로(고칠 수 없음), 단가만 바꾼다 */
  ownProductId: number | null
  name: string
  spec: string
  quantity: string
  unitPrice: string
  vendorName: string | null
  onurimPrice: number | null
}

type Field = 'ordererName' | 'ordererPhone' | 'receiverName' | 'deliveryDate' | 'deliveryTime' | 'place' | 'items' | 'receiverPhone'
  | 'cashReceipt'

const CASH_RECEIPT_TYPES: CashReceiptType[] = ['INCOME_DEDUCTION', 'EXPENSE_PROOF']
const RECEIPT_MOBILE_RE = /^01\d{8,9}$/

function formatBizNo(v: string | null): string {
  if (!v) return ''
  const m = v.match(/^(\d{3})(\d{2})(\d{5})$/)
  return m ? `${m[1]}-${m[2]}-${m[3]}` : v
}

/** 현금영수증 번호 표시 — 소득공제는 휴대폰, 지출증빙은 사업자번호 모양 */
function formatReceiptNumber(type: CashReceiptType | null, v: string | null): string {
  if (!v) return ''
  return type === 'EXPENSE_PROOF' ? formatBizNo(v) : formatPhone(v)
}

function localDate(offsetDays: number): string {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** [오늘]: 다음 정각(23시 이후면 23:50) */
function nextHour(): { hour: string; minute: string } {
  const h = new Date().getHours() + 1
  return h > 23 ? { hour: '23', minute: '50' } : { hour: String(h).padStart(2, '0'), minute: '00' }
}

/** 오늘 날짜인데 이미 지난 시각인지 */
function isPastToday(date: string, hour: string, minute: string): boolean {
  if (date !== localDate(0)) return false
  const at = new Date()
  at.setHours(Number(hour), Number(minute), 0, 0)
  return at.getTime() < Date.now()
}

function digits(v: string) {
  return v.replace(/\D/g, '')
}

function toNumber(v: string): number | null {
  if (v.trim() === '' || v.trim() === '-') return null
  const n = Number(v.replace(/,/g, ''))
  return Number.isFinite(n) ? Math.trunc(n) : null
}

function newKey() {
  return typeof crypto !== 'undefined' && 'randomUUID' in crypto
    ? crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function blankLine(): Line {
  return { key: newKey(), saleSettingId: null, ownProductId: null, name: '', spec: '', quantity: '1', unitPrice: '', vendorName: null, onurimPrice: null }
}

function Section({ title, children, hint }: { title: string; children: React.ReactNode; hint?: string }) {
  return (
    <section className="space-y-2 border-t border-gray-100 pt-3 first:border-t-0 first:pt-0">
      <h3 className="text-sm font-semibold">
        {title}
        {hint && <span className="ml-2 text-xs font-normal text-gray-400">{hint}</span>}
      </h3>
      {children}
    </section>
  )
}

function FieldLabel({ label, required, children }: { label: string; required?: boolean; children: React.ReactNode }) {
  return (
    <label className="block space-y-1">
      <span className="text-xs text-gray-500">
        {label}
        {required && <span className="ml-0.5 text-red-500">*</span>}
      </span>
      {children}
    </label>
  )
}

function Chip({ active, onClick, children }: { active: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`rounded-full border px-3 py-1 text-sm ${
        active ? 'border-gray-900 bg-gray-900 text-white' : 'border-gray-200 bg-white text-gray-700 hover:bg-gray-50'
      }`}
    >
      {children}
    </button>
  )
}

/**
 * 신규 주문 팝업(#1081). 직원이 전화·문자·카톡 등으로 받은 주문을 입력해 저장한다. 온우림으로는 보내지 않는다.
 * 저장 고유키는 팝업을 열 때 만들고 저장에 성공할 때까지 같은 값을 쓴다(두 번 눌러도 주문 1건).
 */
/** 바깥에서 팝업을 여는 손잡이(#1091 복사) */
export interface NewOrderDialogHandle {
  /** 고객·상품·장소·받는 분·리본·카드 문구를 채워 연다. 배송일·메모·조정·결제 조건은 비운다 */
  openCopy: (source: AdminOrderDetail) => void
  /** 주문 수정(#1093): 서버에서 최신 주문을 다시 읽어 모든 값을 채워 연다 */
  openEdit: (orderId: number) => Promise<void>
}

export function NewOrderDialog({
  brandId,
  onSaved,
  ref,
}: {
  brandId: number
  onSaved: (detail: AdminOrderDetail) => void
  ref?: Ref<NewOrderDialogHandle>
}) {
  const [open, setOpen] = useState(false)
  // 수정 중인 주문(#1093). null 이면 신규 접수
  const [editing, setEditing] = useState<{ id: number; orderNo: string; version: number; deliveryAt: string } | null>(null)
  const [idempotencyKey, setIdempotencyKey] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [invalid, setInvalid] = useState<Set<Field>>(new Set())
  const [duplicates, setDuplicates] = useState<DuplicateCandidate[] | null>(null)

  const [channel, setChannel] = useState<OrderChannel>('PHONE')
  const [eventKind, setEventKind] = useState<EventKind>('FUNERAL')

  const [customer, setCustomer] = useState<IntakeCustomer | null>(null)
  /** 고른 고객의 거래 정보(#1097). 늦게 온 응답은 지금 고른 고객 것이 아니면 버린다 */
  const [context, setContext] = useState<IntakeCustomerContext | null>(null)
  const [contextOpen, setContextOpen] = useState(false)
  const contextRequest = useRef(0)
  const [customerQuery, setCustomerQuery] = useState('')
  const [customerResults, setCustomerResults] = useState<IntakeCustomer[] | null>(null)
  const [ordererName, setOrdererName] = useState('')
  const [ordererPhone, setOrdererPhone] = useState('')

  const [productQuery, setProductQuery] = useState('')
  const [productResults, setProductResults] = useState<IntakeProduct[] | null>(null)
  const [ownResults, setOwnResults] = useState<IntakeOwnProduct[]>([])
  const [productError, setProductError] = useState('')
  const [lines, setLines] = useState<Line[]>([])
  const [adjustment, setAdjustment] = useState('')
  const [adjustmentReason, setAdjustmentReason] = useState('')

  const [deliveryDate, setDeliveryDate] = useState('')
  const [hour, setHour] = useState('10')
  const [minute, setMinute] = useState('00')
  /** 배송시간 형식(#1152, 온우림과 같은 5가지). 3시간이내·직접입력은 시·분 없이 배송일만 */
  const [timeType, setTimeType] = useState<DeliveryTimeType>('BY')
  const [timeCustom, setTimeCustom] = useState('')
  /** 배송지 한 칸(#1192). 주소 칸에 저장한다(장소명 칸은 비움) */
  const [address, setAddress] = useState('')
  const [addressDetail, setAddressDetail] = useState('')
  const [sido, setSido] = useState('')
  const [sigungu, setSigungu] = useState('')

  const [receiverName, setReceiverName] = useState('')
  const [receiverPhone, setReceiverPhone] = useState('')
  const [ribbonLeft, setRibbonLeft] = useState('')
  const [ribbonRight, setRibbonRight] = useState('')
  const [cardMessage, setCardMessage] = useState('')
  const [memo, setMemo] = useState('')
  const [vendorMemo, setVendorMemo] = useState('')
  const [internalMemo, setInternalMemo] = useState('')
  const [paymentTerms, setPaymentTerms] = useState<PaymentTerms | ''>('')
  /** 수정 중인 주문에 저장돼 있던 이전 결제조건(즉시결제·기타). 그대로 둘 수 있게 칩을 하나 더 보여 준다(#1138) */
  const [legacyTerms, setLegacyTerms] = useState<PaymentTerms | null>(null)
  /** 결제조건이 현금영수증일 때(#1152) — 고객 기본값을 제안, 발급 연동 없음 */
  const [cashReceiptType, setCashReceiptType] = useState<CashReceiptType | null>(null)
  const [cashReceiptNumber, setCashReceiptNumber] = useState('')

  const event = EVENT_KINDS.find((e) => e.value === eventKind) ?? EVENT_KINDS[0]
  /** 결혼식은 온우림에 사진 예약 문자 시각이 필수 — 시각 없는 형식은 못 고른다(#1152) */
  const weddingNeedsTime = eventKind === 'WEDDING' && !hasDeliveryTime(timeType)
  /** 주소에 같은 시·도의 다른 시군구 이름이 보이면 그 이름(확인 안내만, 바꾸지 않는다 — #1154) */
  const regionMismatch = useMemo(() => {
    if (!sido || !sigungu || !address.trim()) return null
    const words = address.split(/\s+/)
    if (words.includes(sigungu)) return null
    return sigunguOptions(sido).find((o) => o !== sigungu && words.includes(o)) ?? null
  }, [sido, sigungu, address])
  const lineTotal = useMemo(
    () => lines.reduce((sum, l) => sum + (toNumber(l.unitPrice) ?? 0) * (toNumber(l.quantity) ?? 0), 0),
    [lines],
  )
  const adjustmentAmount = toNumber(adjustment) ?? 0
  const total = lineTotal + adjustmentAmount

  // 예상 적립 포인트(#1207) — 고객·상품·금액이 바뀌면 400ms 뒤 서버 계산(저장하지 않음). 줄 순서는 그대로 돌아온다
  const [pointResult, setPointResult] = useState<{ key: string; plan: PointPlan | null } | null>(null)
  const pointKey = JSON.stringify([
    customer?.id ?? null,
    editing?.id ?? null,
    adjustmentAmount,
    lines.map((l) => [l.ownProductId, l.saleSettingId, l.name.trim(), l.spec.trim(),
      (toNumber(l.unitPrice) ?? 0) * (toNumber(l.quantity) ?? 0)]),
  ])
  useEffect(() => {
    if (!open || lines.length === 0) return
    let cancelled = false
    const timer = setTimeout(() => {
      previewOrderPoints(brandId, {
        customerId: customer?.id ?? null,
        orderId: editing?.id ?? null,
        adjustmentAmount,
        lines: lines.map((l) => ({
          ownProductId: l.ownProductId,
          saleSettingId: l.saleSettingId,
          name: l.name.trim(),
          spec: l.spec.trim() || null,
          lineAmount: (toNumber(l.unitPrice) ?? 0) * (toNumber(l.quantity) ?? 0),
        })),
      })
        .then((p) => !cancelled && setPointResult({ key: pointKey, plan: p }))
        .catch(() => !cancelled && setPointResult({ key: pointKey, plan: null }))
    }, 400)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
    // pointKey 가 입력 전체를 담는다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, brandId, pointKey])
  /** 지금 입력과 같은 계산 결과만 보인다(바뀐 직후엔 '계산 중') */
  const pointPlan = open && lines.length > 0 && pointResult?.key === pointKey ? pointResult.plan : null
  const pointPending = open && lines.length > 0 && pointResult?.key !== pointKey
  const linePoints = pointPlan && pointPlan.lines.length === lines.length ? pointPlan.lines : null

  const dirty =
    !!customer || lines.length > 0 ||
    [ordererName, ordererPhone, deliveryDate, address, addressDetail, receiverName, receiverPhone, ribbonLeft,
      ribbonRight, cardMessage, memo, vendorMemo, internalMemo, adjustment].some((v) => v.trim() !== '')

  // 고객 검색(2자 이상, 입력 멈춘 뒤 300ms)
  useEffect(() => {
    if (!open) return
    const q = customerQuery.trim()
    if (q.length < 2) return
    let cancelled = false
    const t = setTimeout(() => {
      searchIntakeCustomers(brandId, q)
        .then((r) => { if (!cancelled) setCustomerResults(r) })
        .catch(() => { if (!cancelled) setCustomerResults([]) })
    }, 300)
    return () => { cancelled = true; clearTimeout(t) }
  }, [open, brandId, customerQuery])

  // 판매 상품·자체 상품 검색(비워도 처음 30개씩). 자체 상품을 못 불러와도 판매 상품은 쓴다
  useEffect(() => {
    if (!open) return
    let cancelled = false
    const t = setTimeout(() => {
      searchIntakeProducts(brandId, productQuery.trim())
        .then((r) => { if (!cancelled) { setProductResults(r); setProductError('') } })
        .catch((e) => { if (!cancelled) setProductError(e instanceof Error ? e.message : '상품을 불러오지 못했습니다.') })
      searchIntakeOwnProducts(brandId, productQuery.trim())
        .then((r) => { if (!cancelled) setOwnResults(r) })
        .catch(() => { if (!cancelled) setOwnResults([]) })
    }, 300)
    return () => { cancelled = true; clearTimeout(t) }
  }, [open, brandId, productQuery])

  function reset() {
    setError('')
    setDuplicates(null)
    setInvalid(new Set())
    setChannel('PHONE')
    setEventKind('FUNERAL')
    linkCustomer(null)
    setCustomerQuery('')
    setCustomerResults(null)
    setOrdererName('')
    setOrdererPhone('')
    setProductQuery('')
    setProductResults(null)
    setLines([])
    setAdjustment('')
    setAdjustmentReason('')
    setDeliveryDate('')
    setHour('10')
    setMinute('00')
    setTimeType('BY')
    setTimeCustom('')
    setAddress('')
    setAddressDetail('')
    setSido('')
    setSigungu('')
    setReceiverName('')
    setReceiverPhone('')
    setRibbonLeft('')
    setRibbonRight('')
    setCardMessage('')
    setMemo('')
    setVendorMemo('')
    setInternalMemo('')
    setPaymentTerms('')
    setLegacyTerms(null)
    setCashReceiptType(null)
    setCashReceiptNumber('')
  }

  function openDialog() {
    reset()
    setEditing(null)
    setIdempotencyKey(newKey())
    setOpen(true)
  }

  /** 상세 값으로 칸을 채운다. full: 수정 — 배송일·메모·조정·결제 조건까지, 아니면 복사 */
  function fill(src: AdminOrderDetail, full: boolean) {
    reset()
    // AI flower 주문을 복사하면 직원 접수로 받는다 — 경로는 전화로 두고 직원이 고른다
    setChannel(src.intake.channel === 'AI_FLOWER' ? 'PHONE' : src.intake.channel)
    setEventKind(src.eventKind ?? 'OTHER')
    if (src.customerId != null) {
      // 수정은 결제조건을 그대로 둔다. 복사는 결제조건을 안 가져오니 고객 기본값으로 채운다
      // 이름은 거래 정보(고객 이름)를 불러와서 보여 준다 — 주문자 이름은 공용 계정 직원일 수 있다(#1144)
      linkCustomer({ id: src.customerId, name: '', phone: digits(src.ordererPhone), type: 'GUEST', lastOrderAt: null, segment: 'PERSONAL', companyName: null }, !full)
    }
    setOrdererName(src.ordererName)
    setOrdererPhone(formatPhone(src.ordererPhone))
    setLines(src.items.slice(0, MAX_LINES).map((i) => ({
      key: newKey(),
      saleSettingId: i.direct ? null : i.saleSettingId,
      ownProductId: i.ownProductId ?? null,
      name: i.name,
      spec: i.spec ?? '',
      quantity: String(i.quantity),
      unitPrice: String(i.unitPrice),
      vendorName: i.vendorName,
      onurimPrice: i.onurimPrice,
    })))
    // 예전 주문은 장소명·주소를 이어 한 칸에 보여 준다. 저장하면 이 한 칸 값으로 정리된다
    setAddress(deliveryPlace(src.placeName, src.deliveryAddress))
    setAddressDetail(src.deliveryAddressDetail ?? '')
    setSido(src.sido ?? '')
    setSigungu(src.sigungu ?? '')
    setReceiverName(src.receiverName)
    setReceiverPhone(src.receiverPhone ? formatPhone(src.receiverPhone) : '')
    setRibbonLeft(src.ribbonLeft ?? '')
    setRibbonRight(src.ribbonRight ?? '')
    setCardMessage(src.intake.cardMessage ?? '')
    if (full) {
      setDeliveryDate(src.deliveryAt.slice(0, 10))
      setHour(src.deliveryAt.slice(11, 13))
      setMinute(src.deliveryAt.slice(14, 16))
      setTimeType(src.intake.deliveryTimeType ?? 'BY')
      setTimeCustom(src.intake.deliveryTimeCustom ?? '')
      setCashReceiptType(src.intake.cashReceiptType)
      setCashReceiptNumber(formatReceiptNumber(src.intake.cashReceiptType, src.intake.cashReceiptNumber))
      setMemo(src.memo ?? '')
      setVendorMemo(src.intake.vendorMemo ?? '')
      setInternalMemo(src.intake.internalMemo ?? '')
      setPaymentTerms(src.intake.paymentTerms ?? '')
      const saved = src.intake.paymentTerms
      setLegacyTerms(saved && !SELECTABLE_PAYMENT_TERMS.includes(saved) ? saved : null)
      setAdjustment(src.intake.adjustmentAmount ? String(src.intake.adjustmentAmount) : '')
      setAdjustmentReason(src.intake.adjustmentReason ?? '')
    }
  }

  function openCopy(src: AdminOrderDetail) {
    fill(src, false)
    setEditing(null)
    setIdempotencyKey(newKey())
    setOpen(true)
  }

  /** 수정: 상세 화면 값은 오래됐을 수 있어(버전) 늘 다시 읽는다 */
  async function openEdit(orderId: number) {
    const latest = await fetchOrder(brandId, orderId)
    fill(latest, true)
    setEditing({ id: latest.id, orderNo: latest.orderNo, version: latest.version, deliveryAt: latest.deliveryAt.slice(0, 16) })
    setOpen(true)
  }

  useImperativeHandle(ref, () => ({ openCopy, openEdit }))

  function requestClose() {
    if (busy) return
    if (editing ? !window.confirm('수정을 그만둘까요? 저장하지 않은 내용은 사라져요.')
      : dirty && !window.confirm('입력한 내용이 사라져요. 닫을까요?')) return
    setOpen(false)
  }

  /** 현금영수증 구분·번호가 비어 있을 때만 고객 기본값으로 채운다 */
  function fillCashReceipt(ctx: IntakeCustomerContext | null) {
    if (!ctx?.cashReceiptType) return
    const type = ctx.cashReceiptType
    setCashReceiptType((cur) => cur ?? type)
    setCashReceiptNumber((cur) => cur || formatReceiptNumber(type, ctx.cashReceiptNumber))
  }

  /**
   * 고객 연결을 바꾸고 그 고객의 거래 정보를 불러온다. fillTerms: 결제조건이 비어 있으면 고객 기본값으로.
   * 핸들러에서만 부른다(이펙트 안 setState 금지).
   */
  function linkCustomer(c: IntakeCustomer | null, fillTerms = false) {
    setCustomer(c)
    setContext(null)
    setContextOpen(false)
    const req = ++contextRequest.current
    if (!c) return
    fetchIntakeCustomerContext(brandId, c.id)
      .then((ctx) => {
        if (contextRequest.current !== req) return
        setContext(ctx)
        const terms = ctx.paymentTerms
        if (fillTerms && terms && SELECTABLE_PAYMENT_TERMS.includes(terms)) setPaymentTerms((cur) => cur || terms)
        if (fillTerms && ctx.cashReceiptType) fillCashReceipt(ctx)
      })
      .catch(() => { /* 참고 정보라 못 불러와도 접수는 계속 */ })
  }

  function choosePaymentTerms(p: PaymentTerms) {
    const next = paymentTerms === p ? '' : p
    setPaymentTerms(next)
    if (next === 'CASH_RECEIPT') fillCashReceipt(context)
  }

  /** 현금영수증 구분을 바꾸면 번호를 비운다 */
  function chooseCashReceipt(t: CashReceiptType) {
    if (cashReceiptType === t) return
    setCashReceiptType(t)
    setCashReceiptNumber('')
  }

  /** 시·도를 바꾸면 시군구를 비운다. 세종은 시군구가 '세종시' 하나(온우림 목록) */
  function changeSido(next: string) {
    setSido(next)
    const options = sigunguOptions(next)
    setSigungu(options.length === 1 ? options[0] : '')
  }

  /** 저장할 배송 일시 — 시각 없는 형식은 그날 00:00(서버와 같음) */
  function deliveryAtValue(): string {
    return hasDeliveryTime(timeType) ? `${deliveryDate}T${hour}:${minute}` : `${deliveryDate}T00:00`
  }

  /** 상품 줄과 같은 묶음의 최근 판매가(판매 상품은 판매설정, 자체 상품은 상품 id, 직접 입력은 이름+규격) */
  function recentPriceOf(l: Line) {
    if (!context) return undefined
    if (l.saleSettingId != null) return context.recentPrices.find((p) => p.saleSettingId === l.saleSettingId)
    if (l.ownProductId != null) return context.recentPrices.find((p) => p.ownProductId === l.ownProductId)
    const name = l.name.trim()
    if (!name) return undefined
    const spec = l.spec.trim()
    return context.recentPrices.find(
      (p) => p.saleSettingId == null && p.ownProductId == null && p.name === name && (p.spec ?? '') === spec,
    )
  }

  function chooseCustomer(c: IntakeCustomer) {
    linkCustomer(c, !editing)
    setOrdererName(c.name)
    setOrdererPhone(formatPhone(c.phone))
    setCustomerQuery('')
    setCustomerResults(null)
  }

  /**
   * 연결된 고객 이름. 검색으로 고른 고객은 그 이름, 복사·수정으로 연 주문은 주문자 이름이 직원일 수 있어
   * 거래 정보의 고객 이름을 쓰고 불러오기 전엔 '고객'(#1144)
   */
  const customerLabel = context && customer && context.customerId === customer.id
    ? context.customerName
    : customer?.name || '고객'

  /** 주문자 추천(#1142)에서 고르면 주문자 칸을 채운다. 같은 고객(회사 공용 계정)의 직원이라 고객 연결은 그대로 둔다 */
  function pickSender(phone: string) {
    const picked = context?.senders.find((s) => s.phone === phone)
    if (!picked) return
    setOrdererName(picked.name)
    setOrdererPhone(formatPhone(picked.phone))
  }

  function changeOrdererPhone(v: string) {
    const next = formatPhoneInput(v)
    setOrdererPhone(next)
    // 번호를 바꿔도 고른 고객은 그대로(#1144) — 공용 계정은 주문마다 주문자 번호가 다르다. 다른 고객은 다시 골라야 바뀐다
  }

  function addProduct(p: IntakeProduct) {
    setLines((ls) => [
      ...ls,
      {
        key: newKey(),
        saleSettingId: p.saleSettingId,
        ownProductId: null,
        name: p.name,
        spec: '',
        quantity: '1',
        unitPrice: p.salePrice != null ? String(p.salePrice) : '',
        vendorName: p.vendorName,
        onurimPrice: p.onurimPrice,
      },
    ])
  }

  /** 자체 상품(#1099). 같은 상품은 한 줄만(수량으로) */
  function addOwnProduct(p: IntakeOwnProduct) {
    setLines((ls) => [
      ...ls,
      {
        key: newKey(),
        saleSettingId: null,
        ownProductId: p.ownProductId,
        name: p.name,
        spec: p.spec ?? '',
        quantity: '1',
        unitPrice: String(p.salePrice),
        vendorName: null,
        onurimPrice: null,
      },
    ])
  }

  function updateLine(key: string, patch: Partial<Line>) {
    setLines((ls) => ls.map((l) => (l.key === key ? { ...l, ...patch } : l)))
  }

  /** 수정 중이고 배송 일시를 원래 값 그대로 뒀는지 — 서버도 이때는 지난 날짜를 허용한다(#1093) */
  function isDeliveryKept() {
    return editing !== null && deliveryAtValue() === editing.deliveryAt
  }

  function validate(): Set<Field> {
    const bad = new Set<Field>()
    if (!ordererName.trim()) bad.add('ordererName')
    const op = digits(ordererPhone)
    if (op.length < 8 || op.length > 11) bad.add('ordererPhone')
    const rp = digits(receiverPhone)
    if (rp && (rp.length < 8 || rp.length > 11)) bad.add('receiverPhone')
    if (!receiverName.trim()) bad.add('receiverName')
    if (!deliveryDate || (deliveryDate < localDate(0) && !isDeliveryKept())) bad.add('deliveryDate')
    if (timeType === 'CUSTOM' && (!timeCustom.trim() || timeCustom.trim().length > DELIVERY_TIME_CUSTOM_MAX)) bad.add('deliveryTime')
    if (weddingNeedsTime) bad.add('deliveryTime')
    if (paymentTerms === 'CASH_RECEIPT') {
      const n = digits(cashReceiptNumber)
      if (n && (!cashReceiptType || !(cashReceiptType === 'INCOME_DEDUCTION' ? RECEIPT_MOBILE_RE : /^\d{10}$/).test(n))) {
        bad.add('cashReceipt')
      }
    }
    if (!address.trim()) bad.add('place')
    const itemsOk =
      lines.length > 0 &&
      lines.every((l) => {
        const q = toNumber(l.quantity)
        const p = toNumber(l.unitPrice)
        return (l.saleSettingId != null || l.ownProductId != null || l.name.trim() !== '') && q != null && q >= 1 && q <= 99 && p != null && p >= 0
      }) &&
      total >= 0
    if (!itemsOk) bad.add('items')
    return bad
  }

  function pickToday() {
    const t = nextHour()
    setDeliveryDate(localDate(0))
    setHour(t.hour)
    setMinute(t.minute)
  }

  /** acknowledged: 비슷한 주문 비교창에서 [확인하고 계속 접수]를 눌렀다 */
  async function save(acknowledged = false) {
    if (busy) return
    const bad = validate()
    setInvalid(bad)
    if (bad.size > 0) {
      setError('빨간 칸을 확인해 주세요.')
      return
    }
    // 수정에서 배송일을 그대로 두면 지난 시각이어도 묻지 않는다
    const keptDelivery = isDeliveryKept()
    if (!acknowledged && !keptDelivery && hasDeliveryTime(timeType) && isPastToday(deliveryDate, hour, minute)
      && !window.confirm(`지난 시각(${hour}:${minute})이에요. 그대로 저장할까요?`)) return
    const body: ReceiveOrderBody = {
      channel,
      customerId: customer?.id ?? null,
      ordererName: ordererName.trim(),
      ordererPhone: digits(ordererPhone),
      eventKind,
      deliveryAt: `${deliveryAtValue()}:00`,
      deliveryTimeType: timeType,
      deliveryTimeCustom: timeType === 'CUSTOM' ? timeCustom.trim() : null,
      placeName: null,
      deliveryAddress: address.trim() || null,
      deliveryAddressDetail: addressDetail.trim() || null,
      sido: sido || null,
      sigungu: sigungu.trim() || null,
      receiverName: receiverName.trim(),
      receiverPhone: digits(receiverPhone) || null,
      ribbonLeft: ribbonLeft.trim() || null,
      ribbonRight: ribbonRight.trim() || null,
      cardMessage: cardMessage.trim() || null,
      memo: memo.trim() || null,
      vendorMemo: vendorMemo.trim() || null,
      internalMemo: internalMemo.trim() || null,
      paymentTerms: paymentTerms || null,
      cashReceiptType: paymentTerms === 'CASH_RECEIPT' ? cashReceiptType : null,
      cashReceiptNumber: paymentTerms === 'CASH_RECEIPT' ? digits(cashReceiptNumber) || null : null,
      adjustmentAmount,
      adjustmentReason: adjustmentAmount !== 0 ? adjustmentReason.trim() || null : null,
      items: lines.map((l) => ({
        saleSettingId: l.saleSettingId,
        ownProductId: l.ownProductId,
        // 판매 설정·자체 상품은 서버가 상품 값으로 채운다
        name: l.saleSettingId == null && l.ownProductId == null ? l.name.trim() : null,
        spec: l.saleSettingId == null && l.ownProductId == null ? l.spec.trim() || null : null,
        quantity: toNumber(l.quantity) ?? 1,
        unitPrice: toNumber(l.unitPrice),
      })),
      duplicateAcknowledged: acknowledged,
    }
    setBusy(true)
    setError('')
    try {
      const saved = editing
        ? await reviseOrder(brandId, editing.id, { ...body, duplicateAcknowledged: false, version: editing.version })
        : await receiveOrder(brandId, body, idempotencyKey)
      setOpen(false)
      onSaved(saved)
    } catch (e) {
      if (editing && e instanceof ApiError && e.code === 'SHOP_ORDER_027') {
        // 다른 관리자가 먼저 고쳤다 — 덮어쓰지 않고 새로 불러온다(입력한 내용은 버린다)
        if (window.confirm('다른 관리자가 먼저 수정했어요. 새로 불러올까요?\n지금 입력한 내용은 사라져요.')) {
          try {
            await openEdit(editing.id)
          } catch {
            setError('주문을 다시 불러오지 못했습니다.')
          }
        } else {
          setError('다른 관리자가 먼저 수정했어요. 새로 불러온 뒤 다시 고쳐 주세요.')
        }
        return
      }
      if (e instanceof ApiError && e.code === 'SHOP_ORDER_020') {
        const candidates = (e.data as { candidates?: DuplicateCandidate[] } | undefined)?.candidates ?? []
        setDuplicates(candidates)
        setError('비슷한 주문이 있어요. 비교해 보고 계속할지 정해 주세요.')
        return
      }
      // 입력은 그대로 두고, 같은 고유키로 다시 저장할 수 있게 한다
      setError(e instanceof Error ? e.message : '저장하지 못했습니다.')
    } finally {
      setBusy(false)
    }
  }

  const bad = (f: Field) => (invalid.has(f) ? 'border-red-400 focus-visible:border-red-400' : '')

  return (
    <>
      <Button size="sm" onClick={openDialog}>신규 주문</Button>
      <Dialog.Root open={open} onOpenChange={(next) => { if (!next) requestClose() }}>
        <Dialog.Portal>
          <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
          <Dialog.Popup className="fixed inset-0 z-[60] flex flex-col bg-white shadow-xl sm:inset-auto sm:top-1/2 sm:left-1/2 sm:max-h-[92vh] sm:w-[calc(100%-2rem)] sm:max-w-3xl sm:-translate-x-1/2 sm:-translate-y-1/2 sm:rounded-lg">
            <div className="flex items-center justify-between border-b border-gray-100 px-4 py-3">
              <Dialog.Title className="text-base font-semibold">{editing ? `주문 수정 · ${editing.orderNo}` : '신규 주문 접수'}</Dialog.Title>
              <Dialog.Description className="text-xs text-gray-400">저장해도 온우림으로 발주되지 않아요</Dialog.Description>
            </div>

            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto px-4 py-3">
              <Section title="접수">
                <div className="flex flex-wrap gap-1.5">
                  {CHANNELS.map((c) => (
                    <Chip key={c} active={channel === c} onClick={() => setChannel(c)}>{ORDER_CHANNEL_LABEL[c]}</Chip>
                  ))}
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {EVENT_KINDS.map((e) => (
                    <Chip key={e.value} active={eventKind === e.value} onClick={() => setEventKind(e.value)}>{e.label}</Chip>
                  ))}
                </div>
              </Section>

              <Section title="고객" hint={customer ? `${customerLabel} 고객에 연결됨` : '찾아서 골라야 고객에 연결돼요'}>
                <div className="relative">
                  <Input
                    aria-label="고객 검색"
                    placeholder="이름·회사명·전화번호로 기존 고객 찾기"
                    value={customerQuery}
                    onChange={(e) => {
                      setCustomerQuery(e.target.value)
                      if (e.target.value.trim().length < 2) setCustomerResults(null)
                    }}
                  />
                  {customerResults !== null && customerQuery.trim().length >= 2 && (
                    <div className="absolute inset-x-0 top-full z-10 mt-1 max-h-56 overflow-y-auto rounded-md border border-gray-200 bg-white shadow">
                      {customerResults.length === 0 ? (
                        <p className="px-3 py-2 text-sm text-gray-400">찾는 고객이 없어요. 아래에 바로 입력하세요.</p>
                      ) : (
                        customerResults.map((c) => (
                          <button
                            key={c.id}
                            type="button"
                            className="flex w-full items-center justify-between px-3 py-2 text-left text-sm hover:bg-gray-50"
                            onClick={() => chooseCustomer(c)}
                          >
                            <span>
                              {c.name}
                              {c.companyName && c.companyName !== c.name && (
                                <span className="ml-1 text-xs text-gray-500">{c.companyName}</span>
                              )}
                              {c.segment !== 'PERSONAL' && <span className="ml-1 text-xs text-blue-600">기업</span>}
                            </span>
                            <span className="text-gray-500">{formatPhone(c.phone)}</span>
                          </button>
                        ))
                      )}
                    </div>
                  )}
                </div>
                {context && customer && context.customerId === customer.id && (
                  <div className="rounded-md bg-gray-50 px-3 py-2 text-xs text-gray-600">
                    <div className="flex flex-wrap items-center gap-x-1.5">
                      <span>{SEGMENT_LABEL[context.segment]}</span>
                      {context.companyName && <span>· {context.companyName}</span>}
                      {context.paymentTerms && <span>· {PAYMENT_TERMS_LABEL[context.paymentTerms]}</span>}
                      <span>· 최근 주문 {context.recentOrders.length}건</span>
                      {(context.recentOrders.length > 0 || context.memo) && (
                        <button type="button" className="ml-auto text-green-700 hover:underline" onClick={() => setContextOpen((v) => !v)}>
                          {contextOpen ? '접기' : '펼치기'}
                        </button>
                      )}
                    </div>
                    {contextOpen && (
                      <div className="mt-2 space-y-2">
                        {context.memo && <p className="whitespace-pre-wrap rounded bg-amber-50 px-2 py-1 text-amber-800">메모 · {context.memo}</p>}
                        {context.recentOrders.length > 0 && (
                          <ul className="divide-y divide-gray-200">
                            {context.recentOrders.map((o) => (
                              <li key={o.id} className="flex items-center justify-between gap-2 py-1">
                                <span className="min-w-0 truncate">
                                  {o.createdAt.slice(5, 10)} · {o.itemSummary}
                                </span>
                                <span className="shrink-0 text-gray-500">
                                  {won(o.totalAmount)}
                                  {o.orderStatus && ` · ${CUSTOMER_ORDER_STATUS_LABEL[o.orderStatus]}`}
                                </span>
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    )}
                  </div>
                )}
                {context && customer && context.customerId === customer.id && context.senders.length > 0 && (
                  <FieldLabel label="주문자 추천 (등록 연락처·지난 주문)">
                    <select
                      aria-label="주문자 추천"
                      className="h-9 w-full rounded-md border border-gray-200 bg-white px-2 text-sm"
                      value={
                        context.senders.find((s) => s.name === ordererName.trim() && s.phone === digits(ordererPhone))?.phone ?? ''
                      }
                      onChange={(e) => pickSender(e.target.value)}
                    >
                      <option value="">직접 입력</option>
                      {context.senders.map((s) => (
                        <option key={s.phone} value={s.phone}>
                          {s.name} {formatPhone(s.phone)}{SENDER_SOURCE_SUFFIX[s.source]}
                        </option>
                      ))}
                    </select>
                  </FieldLabel>
                )}
                <div className="grid gap-2 sm:grid-cols-2">
                  <FieldLabel label="주문자 / 거래처명" required>
                    <Input aria-label="주문자" className={bad('ordererName')} value={ordererName} onChange={(e) => setOrdererName(e.target.value)} />
                  </FieldLabel>
                  <FieldLabel label="연락처" required>
                    <Input
                      aria-label="주문자 연락처"
                      inputMode="tel"
                      className={bad('ordererPhone')}
                      placeholder="010-0000-0000 / 02-000-0000"
                      value={ordererPhone}
                      onChange={(e) => changeOrdererPhone(e.target.value)}
                    />
                  </FieldLabel>
                </div>
              </Section>

              <Section title="상품" hint="자체·판매 상품을 고르거나 직접 입력">
                <Input
                  aria-label="상품 검색"
                  placeholder="상품명·분류·수주사·상품코드로 찾기"
                  value={productQuery}
                  onChange={(e) => setProductQuery(e.target.value)}
                />
                {productError && <p className="text-xs text-red-600">{productError}</p>}
                <div className="max-h-48 overflow-y-auto rounded-md border border-gray-100">
                  {ownResults.map((p) => {
                    const added = lines.some((l) => l.ownProductId === p.ownProductId)
                    return (
                      <div key={`own-${p.ownProductId}`} className="flex items-center justify-between gap-2 border-b border-gray-50 px-3 py-1.5 text-sm">
                        <div className="flex min-w-0 items-center gap-2">
                        <ProductPhoto url={p.photoUrl} alt="" className="size-8" />
                        <div className="min-w-0">
                          <span className="mr-1 rounded bg-violet-100 px-1.5 py-0.5 text-[11px] font-medium text-violet-700">자체</span>
                          <span className="font-medium">{p.name}</span>
                          {p.spec && <span className="ml-1 text-xs text-gray-500">{p.spec}</span>}
                          <div className="truncate text-xs text-gray-400">{[p.category, p.code].filter(Boolean).join(' · ')}</div>
                        </div>
                        </div>
                        <div className="flex shrink-0 items-center gap-2">
                          <span className="text-gray-600">{won(p.salePrice)}</span>
                          <Button size="sm" variant="outline" disabled={added || lines.length >= MAX_LINES} onClick={() => addOwnProduct(p)}>
                            {added ? '추가됨' : '추가'}
                          </Button>
                        </div>
                      </div>
                    )
                  })}
                  {productResults === null ? (
                    <p className="px-3 py-2 text-sm text-gray-400">불러오는 중…</p>
                  ) : productResults.length === 0 ? (
                    ownResults.length === 0 && (
                      <p className="px-3 py-2 text-sm text-gray-400">맞는 상품이 없어요. [직접 입력 추가]를 쓰세요.</p>
                    )
                  ) : (
                    productResults.map((p) => (
                      <div key={p.saleSettingId} className="flex items-center justify-between gap-2 border-t border-gray-50 px-3 py-1.5 text-sm first:border-t-0">
                        <div className="min-w-0">
                          <span className="font-medium">{p.name}</span>
                          {!p.displayed && <span className="ml-1 text-xs text-gray-400">(숨김)</span>}
                          <div className="truncate text-xs text-gray-400">
                            {[p.category, p.vendorName].filter(Boolean).join(' · ')}
                          </div>
                        </div>
                        <div className="flex shrink-0 items-center gap-2">
                          <span className="text-gray-600">{p.salePrice != null ? won(p.salePrice) : '판매가 없음'}</span>
                          <Button size="sm" variant="outline" disabled={lines.length >= MAX_LINES} onClick={() => addProduct(p)}>추가</Button>
                        </div>
                      </div>
                    ))
                  )}
                </div>
                <div className={`space-y-2 rounded-md ${invalid.has('items') ? 'ring-1 ring-red-400' : ''}`}>
                  {lines.map((l) => (
                    <div key={l.key} className="rounded-md border border-gray-200 p-2">
                      <div className="grid grid-cols-[1fr_auto] gap-2">
                        {l.saleSettingId != null ? (
                          <div className="min-w-0 text-sm">
                            <div className="font-medium">{l.name}</div>
                            <div className="text-xs text-gray-400">
                              참고 발주가 {l.onurimPrice != null ? won(l.onurimPrice) : '-'}
                              {l.vendorName ? ` · ${l.vendorName}` : ''}
                            </div>
                          </div>
                        ) : l.ownProductId != null ? (
                          <div className="min-w-0 text-sm">
                            <div className="font-medium">
                              <span className="mr-1 rounded bg-violet-100 px-1.5 py-0.5 text-[11px] font-medium text-violet-700">자체</span>
                              {l.name}
                              {l.spec && <span className="ml-1 text-xs font-normal text-gray-500">{l.spec}</span>}
                            </div>
                            <div className="text-xs text-gray-400">상품명·규격은 접수 때 값으로 남아요</div>
                          </div>
                        ) : (
                          <div className="grid grid-cols-[1fr_6rem] gap-2">
                            <Input aria-label="상품명" placeholder="상품명" value={l.name} onChange={(e) => updateLine(l.key, { name: e.target.value })} />
                            <Input aria-label="규격" placeholder="규격" value={l.spec} onChange={(e) => updateLine(l.key, { spec: e.target.value })} />
                          </div>
                        )}
                        <button
                          type="button"
                          aria-label="상품 줄 삭제"
                          className="self-start px-1 text-gray-400 hover:text-red-500"
                          onClick={() => setLines((ls) => ls.filter((x) => x.key !== l.key))}
                        >
                          ✕
                        </button>
                      </div>
                      <div className="mt-2 flex flex-wrap items-center gap-2 text-sm">
                        <Input
                          aria-label="수량"
                          className="w-16"
                          inputMode="numeric"
                          value={l.quantity}
                          onChange={(e) => updateLine(l.key, { quantity: digits(e.target.value) })}
                        />
                        <span className="text-gray-400">×</span>
                        <Input
                          aria-label="판매단가"
                          className="w-28"
                          inputMode="numeric"
                          placeholder="판매단가"
                          value={l.unitPrice}
                          onChange={(e) => updateLine(l.key, { unitPrice: digits(e.target.value) })}
                        />
                        <span className="ml-auto text-right">
                          <span className="font-medium">{won((toNumber(l.unitPrice) ?? 0) * (toNumber(l.quantity) ?? 0))}</span>
                          {linePoints && customer && (() => {
                            const p = linePoints[lines.indexOf(l)]
                            return p ? (
                              <span className="block text-xs text-gray-500">
                                {sourceText(p.source, p.rate)} · 예상 {p.points.toLocaleString('ko-KR')}P
                              </span>
                            ) : null
                          })()}
                        </span>
                      </div>
                      {(() => {
                        const recent = recentPriceOf(l)
                        if (!recent) return null
                        const same = toNumber(l.unitPrice) === recent.unitPrice
                        return (
                          <div className="mt-1 flex items-center gap-2 text-xs text-gray-500">
                            <span>최근 {won(recent.unitPrice)} ({recent.orderedAt.slice(5, 10)})</span>
                            {!same && (
                              <button
                                type="button"
                                className="text-green-700 hover:underline"
                                onClick={() => updateLine(l.key, { unitPrice: String(recent.unitPrice) })}
                              >
                                적용
                              </button>
                            )}
                          </div>
                        )
                      })()}
                    </div>
                  ))}
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={lines.length >= MAX_LINES}
                    onClick={() => setLines((ls) => [...ls, blankLine()])}
                  >
                    직접 입력 추가
                  </Button>
                  {lines.length >= MAX_LINES && <span className="ml-2 text-xs text-gray-400">상품은 {MAX_LINES}줄까지예요</span>}
                </div>
                <div className="grid gap-2 sm:grid-cols-[8rem_1fr]">
                  <FieldLabel label="조정금액(할인은 -)">
                    <Input
                      aria-label="조정금액"
                      inputMode="numeric"
                      value={adjustment}
                      onChange={(e) => setAdjustment(e.target.value.replace(/[^\d-]/g, '').replace(/(?!^)-/g, ''))}
                    />
                  </FieldLabel>
                  <FieldLabel label="조정 사유">
                    <Input aria-label="조정 사유" value={adjustmentReason} onChange={(e) => setAdjustmentReason(e.target.value)} />
                  </FieldLabel>
                </div>
                <div className="flex items-baseline justify-end gap-2 text-sm">
                  {adjustmentAmount !== 0 && (
                    <span className="text-gray-500">
                      상품 {won(lineTotal)} · 조정 {adjustmentAmount > 0 ? '+' : '−'}{won(Math.abs(adjustmentAmount))}
                    </span>
                  )}
                  <span className="text-base font-bold">합계 {won(total)}</span>
                </div>
                {lines.length > 0 && (
                  <p className="text-right text-xs text-gray-500">
                    {!customer
                      ? '고객을 고르지 않으면 포인트가 적립되지 않아요.'
                      : pointPlan
                        ? `예상 적립 ${pointPlan.expectedPoints.toLocaleString('ko-KR')}P · 전액 입금되면 적립돼요`
                        : pointPending
                          ? '예상 적립 계산 중…'
                          : '예상 적립을 계산하지 못했어요.'}
                  </p>
                )}
              </Section>

              <Section title="배송">
                <div className="flex flex-wrap items-end gap-2">
                  <FieldLabel label="배송일" required>
                    <Input
                      aria-label="배송일"
                      type="date"
                      className={`w-40 ${bad('deliveryDate')}`}
                      min={localDate(0)}
                      value={deliveryDate}
                      onChange={(e) => setDeliveryDate(e.target.value)}
                    />
                  </FieldLabel>
                  <Button size="sm" variant="outline" onClick={pickToday}>오늘</Button>
                  <Button size="sm" variant="outline" onClick={() => setDeliveryDate(localDate(1))}>내일</Button>
                  <FieldLabel label="시각">
                    <span className="flex flex-wrap items-center gap-1">
                      {hasDeliveryTime(timeType) && (
                        <>
                          <select aria-label="배송 시" className={SELECT_CLASS} value={hour} onChange={(e) => setHour(e.target.value)}>
                            {HOURS.map((h) => <option key={h} value={h}>{h}시</option>)}
                          </select>
                          <select aria-label="배송 분" className={SELECT_CLASS} value={minute} onChange={(e) => setMinute(e.target.value)}>
                            {MINUTES.map((m) => <option key={m} value={m}>{m}분</option>)}
                          </select>
                        </>
                      )}
                      <select
                        aria-label="배송시간 형식"
                        className={`${SELECT_CLASS} ${weddingNeedsTime ? 'border-red-400' : ''}`}
                        value={timeType}
                        onChange={(e) => setTimeType(e.target.value as DeliveryTimeType)}
                      >
                        {DELIVERY_TIME_TYPES.map((t) => <option key={t} value={t}>{DELIVERY_TIME_TYPE_LABEL[t]}</option>)}
                      </select>
                    </span>
                  </FieldLabel>
                </div>
                {timeType === 'CUSTOM' && (
                  <Input
                    aria-label="배송시간 직접입력"
                    className={bad('deliveryTime')}
                    placeholder="예: 오후 3시 전 도착"
                    maxLength={DELIVERY_TIME_CUSTOM_MAX}
                    value={timeCustom}
                    onChange={(e) => setTimeCustom(e.target.value)}
                  />
                )}
                {weddingNeedsTime ? (
                  <p className="text-xs text-red-600">결혼식은 사진 예약 문자 시각이 필요해요. 까지·예식·행사 중에 골라 주세요.</p>
                ) : timeType === 'CEREMONY' ? (
                  <p className="text-xs text-gray-500">예식 시작 시각이에요. 온우림이 예식 1시간 전에 배송 사진 문자를 보내요.</p>
                ) : timeType === 'WITHIN_3H' ? (
                  <p className="text-xs text-gray-500">수주사가 수주를 승인한 뒤 3시간 이내 배송이에요(온우림 기준).</p>
                ) : null}
                <div className="grid gap-2 sm:grid-cols-[2fr_1fr]">
                  <FieldLabel label="배송지" required>
                    <Input
                      aria-label="배송지"
                      className={bad('place')}
                      maxLength={200}
                      placeholder={eventKind === 'FUNERAL' ? '예: 서울 강남구 성모병원 장례식장' : eventKind === 'WEDDING' ? '예: 더채플앳청담' : '예: 판교 사무실 또는 도로명 주소'}
                      value={address}
                      onChange={(e) => setAddress(e.target.value)}
                    />
                  </FieldLabel>
                  <FieldLabel label={eventKind === 'FUNERAL' ? '빈소·호실' : eventKind === 'WEDDING' ? '홀·층' : '상세 위치'}>
                    <Input aria-label="상세 위치" value={addressDetail} onChange={(e) => setAddressDetail(e.target.value)} />
                  </FieldLabel>
                </div>
                <div className="flex flex-wrap items-end gap-2">
                  <FieldLabel label="지역(선택 · 발주 때 필요)">
                    <select aria-label="시도" className={SELECT_CLASS} value={sido} onChange={(e) => changeSido(e.target.value)}>
                      <option value="">시도</option>
                      {SIDO.map((s) => <option key={s} value={s}>{s}</option>)}
                    </select>
                  </FieldLabel>
                  <SigunguCombobox sido={sido} value={sigungu} onChange={setSigungu} />
                </div>
                {regionMismatch && (
                  <p className="text-xs text-amber-700">
                    주소의 지역({regionMismatch})과 고른 지역({sigungu})이 달라요. 맞는지 확인해 주세요.
                  </p>
                )}
              </Section>

              <Section title={event.receiver}>
                <div className="grid gap-2 sm:grid-cols-2">
                  <FieldLabel label={event.receiver} required>
                    <Input aria-label="받는 분" className={bad('receiverName')} placeholder={event.receiverHint} value={receiverName} onChange={(e) => setReceiverName(e.target.value)} />
                  </FieldLabel>
                  <FieldLabel label="연락처(선택)">
                    <Input
                      aria-label="받는 분 연락처"
                      inputMode="tel"
                      className={bad('receiverPhone')}
                      value={receiverPhone}
                      onChange={(e) => setReceiverPhone(formatPhoneInput(e.target.value))}
                    />
                  </FieldLabel>
                </div>
              </Section>

              <Section title="리본·카드">
                <FieldLabel label="경조문구(리본 오른쪽)">
                  <Input
                    aria-label="경조문구"
                    placeholder={eventKind === 'FUNERAL' ? '삼가 고인의 명복을 빕니다' : eventKind === 'WEDDING' ? '祝 結婚' : ''}
                    value={ribbonRight}
                    onChange={(e) => setRibbonRight(e.target.value)}
                  />
                </FieldLabel>
                <RibbonPhraseChips value={ribbonRight} onPick={setRibbonRight} />
                <FieldLabel label="보내는 이(리본 왼쪽)">
                  <Input aria-label="보내는 이" value={ribbonLeft} onChange={(e) => setRibbonLeft(e.target.value)} />
                </FieldLabel>
                <FieldLabel label="카드 문구">
                  <textarea aria-label="카드 문구" rows={2} className={TEXTAREA_CLASS} value={cardMessage} onChange={(e) => setCardMessage(e.target.value)} />
                </FieldLabel>
              </Section>

              <Section title="메모·결제">
                <FieldLabel label="고객 요청사항">
                  <textarea aria-label="고객 요청사항" rows={2} className={TEXTAREA_CLASS} value={memo} onChange={(e) => setMemo(e.target.value)} />
                </FieldLabel>
                <div className="grid gap-2 sm:grid-cols-2">
                  <FieldLabel label="수주사 전달메모(발주 때 꽃집에 보여요)">
                    <textarea aria-label="수주사 전달메모" rows={2} className={TEXTAREA_CLASS} value={vendorMemo} onChange={(e) => setVendorMemo(e.target.value)} />
                  </FieldLabel>
                  <FieldLabel label="내부메모(온우림·꽃집에 보내지 않아요)">
                    <textarea aria-label="내부메모" rows={2} className={TEXTAREA_CLASS} value={internalMemo} onChange={(e) => setInternalMemo(e.target.value)} />
                  </FieldLabel>
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {(legacyTerms ? [...SELECTABLE_PAYMENT_TERMS, legacyTerms] : SELECTABLE_PAYMENT_TERMS).map((p) => (
                    <Chip key={p} active={paymentTerms === p} onClick={() => choosePaymentTerms(p)}>
                      {PAYMENT_TERMS_LABEL[p]}
                    </Chip>
                  ))}
                </div>
                {paymentTerms === 'CASH_RECEIPT' && (
                  <div className="flex flex-wrap items-center gap-2">
                    <div className="flex gap-1.5" role="radiogroup" aria-label="현금영수증 구분">
                      {CASH_RECEIPT_TYPES.map((t) => (
                        <Chip key={t} active={cashReceiptType === t} onClick={() => chooseCashReceipt(t)}>
                          {CASH_RECEIPT_TYPE_LABEL[t]}
                        </Chip>
                      ))}
                    </div>
                    {cashReceiptType && (
                      <Input
                        aria-label="현금영수증 번호"
                        inputMode="numeric"
                        className={`w-44 ${bad('cashReceipt')}`}
                        placeholder={cashReceiptType === 'INCOME_DEDUCTION' ? '휴대폰 010-0000-0000' : '사업자번호 000-00-00000'}
                        value={cashReceiptNumber}
                        onChange={(e) => setCashReceiptNumber(cashReceiptType === 'INCOME_DEDUCTION'
                          ? formatPhoneInput(e.target.value) : e.target.value)}
                      />
                    )}
                    <span className="text-xs text-gray-400">발급은 아직 자동으로 되지 않아요.</span>
                  </div>
                )}
                {!customer && (paymentTerms === 'MONTHLY' || paymentTerms === 'TAX_INVOICE') && (
                  <p className="text-xs text-amber-700">고객을 고르지 않으면 고객 장부·미수에 잡히지 않아요. 위 고객 검색에서 거래처를 골라 주세요.</p>
                )}
              </Section>
            </div>

            <div className="flex items-center gap-2 border-t border-gray-100 px-4 py-3">
              <p className="min-w-0 flex-1 text-sm text-red-600" role="alert">{error}</p>
              <Button variant="outline" disabled={busy} onClick={requestClose}>취소</Button>
              <Button disabled={busy} onClick={() => save()}>{busy ? '저장 중…' : editing ? '수정 저장' : '주문 저장'}</Button>
            </div>
            <DuplicateCompare
              candidates={duplicates}
              busy={busy}
              current={{
                ordererName: ordererName.trim(),
                ordererPhone,
                receiverName: receiverName.trim(),
                receiverPhone,
                place: address.trim(),
                deliveryAt: deliveryDate ? formatDelivery(deliveryAtValue(), timeType, timeCustom.trim()) : '',
                items: lines.map((l) => l.name.trim()).filter(Boolean).join(', '),
                ribbonRight: ribbonRight.trim(),
                total,
              }}
              onBack={() => setDuplicates(null)}
              onContinue={async () => {
                await save(true)
              }}
            />
          </Dialog.Popup>
        </Dialog.Portal>
      </Dialog.Root>
    </>
  )
}

interface CurrentOrder {
  ordererName: string
  ordererPhone: string
  receiverName: string
  receiverPhone: string
  place: string
  deliveryAt: string
  items: string
  ribbonRight: string
  total: number
}

const COMPARE_ROWS: { label: string; field: DuplicateField | null; old: (c: DuplicateCandidate) => string; now: (o: CurrentOrder) => string }[] = [
  { label: '배송일시', field: null, old: (c) => c.deliveryAt.replace('T', ' ').slice(0, 16), now: (o) => o.deliveryAt },
  {
    label: '받는 분',
    field: 'RECIPIENT',
    old: (c) => [c.receiverName, formatPhone(c.receiverPhone)].filter(Boolean).join(' · '),
    now: (o) => [o.receiverName, o.receiverPhone].filter(Boolean).join(' · '),
  },
  {
    label: '주문자',
    field: 'ORDERER_PHONE',
    old: (c) => `${c.ordererName} · ${formatPhone(c.ordererPhone)}`,
    now: (o) => `${o.ordererName} · ${o.ordererPhone}`,
  },
  { label: '배송지', field: 'PLACE', old: (c) => deliveryPlace(c.placeName, c.deliveryAddress), now: (o) => o.place },
  { label: '상품', field: 'PRODUCT', old: (c) => c.itemSummary, now: (o) => o.items },
  { label: '리본 문구', field: 'RIBBON', old: (c) => c.ribbonRight ?? '', now: (o) => o.ribbonRight },
  { label: '금액', field: null, old: (c) => won(c.totalAmount), now: (o) => won(o.total) },
]

/** 비슷한 주문 비교창(#1083). 기존 주문 | 새 주문, 일치 항목 강조 */
function DuplicateCompare({ candidates, current, busy, onBack, onContinue }: {
  candidates: DuplicateCandidate[] | null
  current: CurrentOrder
  busy: boolean
  onBack: () => void
  onContinue: () => void
}) {
  return (
    <Dialog.Root open={candidates !== null} onOpenChange={(next) => { if (!next && !busy) onBack() }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-[70] bg-black/40" />
        <Dialog.Popup className="fixed top-1/2 left-1/2 z-[70] flex max-h-[90vh] w-[calc(100%-1rem)] max-w-2xl -translate-x-1/2 -translate-y-1/2 flex-col rounded-lg bg-white shadow-xl">
          <div className="border-b border-gray-100 px-4 py-3">
            <Dialog.Title className="text-base font-semibold">비슷한 주문이 있어요</Dialog.Title>
            <Dialog.Description className="mt-1 text-xs text-gray-500">
              같은 날 배송되는 주문 중 받는 분·주문자·배송지·상품·리본이 여러 개 같아요. 같은 주문을 두 번 넣는 건 아닌지 확인해 주세요.
            </Dialog.Description>
          </div>
          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto px-4 py-3">
            {(candidates ?? []).map((c) => (
              <div key={c.orderId} className="rounded-md border border-amber-200">
                <div className="flex flex-wrap items-center justify-between gap-2 bg-amber-50 px-3 py-2 text-sm">
                  <span>
                    <span className="font-medium">{c.orderNo}</span>
                    <span className="ml-2 text-xs text-gray-500">{ORDER_CHANNEL_LABEL[c.channel] ?? c.channel}</span>
                  </span>
                  <span className="text-xs text-amber-700">
                    {c.matched.map((m) => DUPLICATE_FIELD_LABEL[m]).join('·')} 일치
                  </span>
                </div>
                <table className="w-full table-fixed text-sm">
                  <thead>
                    <tr className="text-left text-xs text-gray-400">
                      <th className="w-20 px-3 py-1.5 font-normal" />
                      <th className="px-2 py-1.5 font-normal">기존 주문</th>
                      <th className="px-2 py-1.5 font-normal">새 주문</th>
                    </tr>
                  </thead>
                  <tbody>
                    {COMPARE_ROWS.map((r) => {
                      const hit = r.field !== null && c.matched.includes(r.field)
                      return (
                        <tr key={r.label} className={`border-t border-gray-100 ${hit ? 'bg-yellow-50' : ''}`}>
                          <td className="px-3 py-1.5 text-xs text-gray-500">{r.label}</td>
                          <td className="break-words px-2 py-1.5">{r.old(c) || '-'}</td>
                          <td className="break-words px-2 py-1.5">{r.now(current) || '-'}</td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
                <div className="border-t border-gray-100 px-3 py-2 text-right">
                  <a
                    className="text-xs text-blue-600 underline"
                    href={`/orders?keyword=${encodeURIComponent(c.orderNo)}`}
                    target="_blank"
                    rel="noreferrer"
                  >
                    기존 주문 보기(새 탭)
                  </a>
                </div>
              </div>
            ))}
          </div>
          <div className="flex flex-wrap items-center justify-end gap-2 border-t border-gray-100 px-4 py-3">
            <Button variant="outline" disabled={busy} onClick={onBack}>돌아가서 수정</Button>
            <Button disabled={busy} onClick={onContinue}>{busy ? '저장 중…' : '확인하고 계속 접수'}</Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
