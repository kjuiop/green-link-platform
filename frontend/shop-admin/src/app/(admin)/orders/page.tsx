'use client'

import { Suspense, useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'next/navigation'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import { CASH_RECEIPT_TYPE_LABEL } from '@/types/customer'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { fetchBrands } from '@/lib/api/brandApi'
import { ReassignVendor } from '@/components/orders/ReassignVendor'
import { DeliveryPhotos } from '@/components/orders/DeliveryPhotos'
import { ChangeDelivery, canChangeDelivery } from '@/components/orders/ChangeDelivery'
import { PrintHistory } from '@/components/orders/PrintHistory'
import { DispatchDialog } from '@/components/orders/DispatchDialog'
import { OrderDepositSection } from '@/components/orders/OrderDepositSection'
import { OrderPointSection } from '@/components/orders/OrderPointSection'
import { EvidenceBadge, OrderEvidenceSection } from '@/components/orders/OrderEvidenceSection'
import { OrderLedgerLine } from '@/components/orders/OrderLedgerLine'
import { NewOrderDialog, type NewOrderDialogHandle } from '@/components/orders/NewOrderDialog'
import { formatPhone } from '@/lib/phone'
import { changeOrderStatus, checkOrder, fetchOrder, fetchOrderHistory, fetchOrderSummary, fetchOrders, markTestPayment, retryOnurimOrder } from '@/lib/api/orderApi'
import { deliveryPlace } from '@/lib/deliveryPlace'
import { useMediaQuery } from '@/lib/useMediaQuery'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import {
  CUSTOMER_ORDER_STATUS_LABEL,
  ONURIM_PROGRESS_LABEL,
  ORDER_CHANNEL_LABEL,
  ORDER_STATUS_LABEL,
  ORDER_TABS,
  parseOrderTab,
  type OrderChannel,
  type CustomerOrderStatus,
  type OrderHistoryItem,
  type OrderStatusChange,
  type OrderSummary,
  type OrderTab,
  PAYMENT_TERMS_LABEL,
  formatDelivery,
  ORDER_PROGRESS_OPTIONS,
  ORDER_STATUS_OPTIONS,
  parseOrderProgress,
  parseOrderStatus,
  type OrderProgressFilter,
  type AdminOrderDetail,
  type AdminOrderPage,
  type OrderStatusFilter,
} from '@/types/order'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const CUSTOMER_STATUS_TONE: Record<CustomerOrderStatus, string> = {
  RECEIVED: 'bg-blue-50 text-blue-700',
  ON_HOLD: 'bg-amber-100 text-amber-800',
  COMPLETED: 'bg-green-50 text-green-700',
  CANCELLED: 'bg-gray-100 text-gray-500',
}

/** 직원이 발주했는데 온우림에서 취소된 주문(#1109) — 다시 발주·고객 주문 취소 가능(서버 ShopOrder.isOnurimCancelled) */
function isOnurimCancelled(d: AdminOrderDetail): boolean {
  return d.status === 'ORDERED' && d.intake.channel !== 'AI_FLOWER' && d.onurimStatus === 'CANCELLED'
}

/** 지금 상태에서 할 수 있는 상태 변경(서버 ShopOrder.changeStatus 와 같은 규칙) */
function statusActions(d: AdminOrderDetail): { change: OrderStatusChange; label: string }[] {
  if (d.status === 'PAYMENT_PENDING' || d.status === 'EXPIRED') return []
  const canCancel = d.status === 'NOT_DISPATCHED' || isOnurimCancelled(d)
  const canComplete = d.status === 'NOT_DISPATCHED' || d.status === 'ORDERED'
  if (d.orderStatus === 'RECEIVED') {
    return [
      { change: 'HOLD' as const, label: '보류' },
      ...(canComplete ? [{ change: 'COMPLETE' as const, label: '완료' }] : []),
      ...(canCancel ? [{ change: 'CANCEL' as const, label: '취소' }] : []),
    ]
  }
  if (d.orderStatus === 'ON_HOLD') {
    return [
      { change: 'RESUME' as const, label: '접수로 되돌리기' },
      ...(canCancel ? [{ change: 'CANCEL' as const, label: '취소' }] : []),
    ]
  }
  return []
}

/** 접수·보류인데 취소 버튼이 없는 이유 */
function cancelBlockedReason(d: AdminOrderDetail): string | null {
  if (d.orderStatus !== 'RECEIVED' && d.orderStatus !== 'ON_HOLD') return null
  if (d.status === 'ORDERED' && !isOnurimCancelled(d)) {
    return d.intake.channel === 'AI_FLOWER'
      ? '온우림에 발주된 AI flower 주문은 아직 여기서 취소할 수 없어요.'
      : '온우림 발주가 살아 있어요. 온우림에서 먼저 취소하면 여기서 취소할 수 있어요.'
  }
  if (d.status === 'PAID' || d.status === 'ORDER_FAILED') return '결제된 주문은 환불이 필요해 아직 여기서 취소할 수 없어요.'
  return null
}

const SUMMARY_CARDS: { key: keyof OrderSummary; label: string; tone: string }[] = [
  { key: 'todayDelivery', label: '오늘 배송', tone: 'text-blue-600' },
  { key: 'unchecked', label: '미확인', tone: 'text-amber-600' },
  { key: 'notDispatched', label: '미발주', tone: 'text-gray-900' },
  { key: 'attention', label: '온우림 확인 필요', tone: 'text-red-600' },
]
const DATE_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
/** 직원이 고를 수 있는 접수 경로 필터 */
const CHANNEL_OPTIONS: OrderChannel[] = ['PHONE', 'SMS', 'KAKAO', 'SHOP', 'AI_FLOWER', 'OTHER']

function localDate(offsetDays: number): string {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const PAGE_SIZE = 20
const EVENT_KIND_LABEL = { FUNERAL: '근조', WEDDING: '결혼', OTHER: '기타' } as const

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(0, 16)
}

function phone(value: string): string {
  return formatPhone(value)
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

function StatusBadge({ status }: { status: string }) {
  const s = ORDER_STATUS_LABEL[status]
  return (
    <span
      className={`inline-block whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ${
        s?.className ?? 'bg-gray-100 text-gray-700'
      }`}
    >
      {s?.label ?? status}
    </span>
  )
}

function ProgressBadge({ status, delayed }: { status: string | null; delayed: boolean }) {
  const s = status ? ONURIM_PROGRESS_LABEL[status] : null
  return (
    <>
      {s && (
        <span className={`ml-1 inline-block whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ${s.className}`}>
          {s.label}
        </span>
      )}
      {delayed && (
        <span className="ml-1 inline-block whitespace-nowrap rounded-full bg-red-600 px-2 py-0.5 text-xs font-medium text-white">
          지연
        </span>
      )}
    </>
  )
}

function InfoRow({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex gap-3 py-1.5 text-sm">
      <dt className="w-20 shrink-0 text-gray-500">{label}</dt>
      <dd className="min-w-0 flex-1 break-words">{children}</dd>
    </div>
  )
}

/** 온우림에서 수주사를 바꿨는지(거절 후 재발주). 온우림 값을 아직 모르면 false */
function vendorChanged(original: string | null, current: string | null): boolean {
  return !!original && !!current && original.trim() !== current.trim()
}

export default function OrdersPage() {
  return (
    <Suspense>
      <OrdersView />
    </Suspense>
  )
}

/** ?status=·?progress=·?keyword= 로 필터를 걸어 들어올 수 있다(대시보드 카드·고객 관리) */
function OrdersView() {
  const { session } = useSession()
  const searchParams = useSearchParams()

  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandsError, setBrandsError] = useState(false)
  const [brandId, setBrandId] = useState<number | null>(null)

  const [status, setStatus] = useState<OrderStatusFilter>(() => parseOrderStatus(searchParams.get('status')))
  const [progress, setProgress] = useState<OrderProgressFilter>(() => parseOrderProgress(searchParams.get('progress')))
  // ?keyword= 로 들어오면 바로 검색(고객 관리에서 주문번호를 눌렀을 때)
  const [keywordInput, setKeywordInput] = useState(() => searchParams.get('keyword') ?? '')
  const [keyword, setKeyword] = useState(() => searchParams.get('keyword') ?? '')
  // 상태 탭: ?tab= 가 있으면 그것, 대시보드·고객 관리 링크(?status·progress·keyword)로 오면 전체, 아니면 접수
  // ?unchecked=1·?delivery=today 는 대시보드 '처리할 주문' 카드에서(#1089)
  const [tab, setTab] = useState<OrderTab>(() =>
    parseOrderTab(searchParams.get('tab'))
      ?? (searchParams.get('status') || searchParams.get('progress') || searchParams.get('keyword')
        || searchParams.get('unchecked') === '1' ? 'ALL' : 'RECEIVED'))
  const [channel, setChannel] = useState<OrderChannel | 'ALL'>('ALL')
  const [deliveryFrom, setDeliveryFrom] = useState(() => (searchParams.get('delivery') === 'today' ? localDate(0) : ''))
  const [deliveryTo, setDeliveryTo] = useState(() => (searchParams.get('delivery') === 'today' ? localDate(0) : ''))
  const [uncheckedOnly, setUncheckedOnly] = useState(() => searchParams.get('unchecked') === '1')
  // 증빙 미처리만(#1200) — 다른 조건과 함께(AND)
  const [evidencePendingOnly, setEvidencePendingOnly] = useState(false)
  const [summary, setSummary] = useState<OrderSummary | null>(null)
  // 넓은 화면은 상세를 목록 오른쪽 패널로, 좁은 화면은 Sheet 로
  const wide = useMediaQuery('(min-width: 1280px)')
  const [page, setPage] = useState(0)
  /** 목록 다시 읽기: 검색·필터를 같은 값으로 다시 눌러도 목록을 비운 채 두지 않는다 */
  const [listKey, setListKey] = useState(0)

  const [data, setData] = useState<AdminOrderPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [detail, setDetail] = useState<AdminOrderDetail | null>(null)
  const [detailError, setDetailError] = useState('')
  // 꽃집이 수락한 뒤 배송지를 바꾼 주문(#1196) — 전화 안내를 그 주문 상세에서만 보여 준다
  const [callVendorOrderId, setCallVendorOrderId] = useState<number | null>(null)
  const [acting, setActing] = useState(false)
  // 이력은 주문 id 와 함께 둔다 — 다른 주문을 연 직후 이전 주문 이력이 보이지 않게
  const [history, setHistory] = useState<{ orderId: number; items: OrderHistoryItem[] | null; error: boolean } | null>(null)
  const [cancelReason, setCancelReason] = useState<string | null>(null)
  const newOrderRef = useRef<NewOrderDialogHandle>(null)
  const [actionError, setActionError] = useState('')
  const isSuperAdmin = session?.role === 'SUPER_ADMIN'

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchBrands()
      .then((result) => {
        if (cancelled) return
        setBrands(result)
        const wanted = Number(searchParams.get('brandId'))
        const initial = result.find((b) => b.id === wanted)?.id ?? result[0]?.id ?? null
        setBrandId((current) => current ?? initial)
      })
      .catch(() => { if (!cancelled) setBrandsError(true) })
    return () => { cancelled = true }
    // 처음 들어올 때의 brandId 쿼리만 쓴다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [session])

  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchOrders(brandId, { status, progress, keyword, tab, channel, deliveryFrom, deliveryTo, uncheckedOnly, evidencePendingOnly, page, size: PAGE_SIZE })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setLoadError('')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '주문 목록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, status, progress, keyword, tab, channel, deliveryFrom, deliveryTo, uncheckedOnly, evidencePendingOnly, page, reloadKey, listKey])

  // 요약 카드: 브랜드가 바뀌거나 목록을 다시 읽을 때(저장·확인·재발주 후) 같이 갱신
  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchOrderSummary(brandId)
      .then((result) => { if (!cancelled) setSummary(result) })
      .catch(() => { if (!cancelled) setSummary(null) })
    return () => { cancelled = true }
  }, [brandId, reloadKey])

  useEffect(() => {
    if (brandId === null || selectedId === null) return
    let cancelled = false
    fetchOrder(brandId, selectedId)
      .then((result) => { if (!cancelled) setDetail(result) })
      .catch((e) => { if (!cancelled) setDetailError(errorMessage(e, '주문 상세를 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, selectedId])

  // 이력: 상세를 열 때·처리 후(reloadKey) 다시 읽는다
  useEffect(() => {
    if (brandId === null || selectedId === null) return
    let cancelled = false
    fetchOrderHistory(brandId, selectedId)
      .then((items) => { if (!cancelled) setHistory({ orderId: selectedId, items, error: false }) })
      .catch(() => { if (!cancelled) setHistory({ orderId: selectedId, items: null, error: true }) })
    return () => { cancelled = true }
  }, [brandId, selectedId, reloadKey])

  function resetView() {
    setData(null)
    // 조건이 그대로여도 목록을 다시 읽는다(#1204)
    setListKey((k) => k + 1)
    setLoadError('')
  }

  function closeDetail() {
    setSelectedId(null)
    setDetail(null)
    setDetailError('')
    setActionError('')
    setCancelReason(null)
  }

  /** 성공하면 true */
  async function runAction(action: (brandId: number, orderId: number) => Promise<AdminOrderDetail>): Promise<boolean> {
    if (brandId === null || detail === null || acting) return false
    setActing(true)
    setActionError('')
    try {
      setDetail(await action(brandId, detail.id))
      setReloadKey((k) => k + 1)
      return true
    } catch (e) {
      setActionError(errorMessage(e, '처리하지 못했습니다.'))
      return false
    } finally {
      setActing(false)
    }
  }

  /** 신규 주문 저장 → 목록 처음부터 다시 읽고 새 주문 상세 열기. 수정(같은 주문)이면 필터·페이지 그대로 갱신만 */
  function onOrderSaved(saved: AdminOrderDetail) {
    if (saved.id === selectedId) {
      setDetail(saved)
      setActionError('')
      setReloadKey((k) => k + 1)
      return
    }
    setStatus('ALL')
    setProgress('ALL')
    setTab('RECEIVED')
    setChannel('ALL')
    setDeliveryFrom('')
    setDeliveryTo('')
    setUncheckedOnly(false)
    setEvidencePendingOnly(false)
    setKeywordInput('')
    setKeyword('')
    setPage(0)
    setReloadKey((k) => k + 1)
    setActionError('')
    setDetailError('')
    setSelectedId(saved.id)
    setDetail(saved)
  }

  function openDetail(id: number) {
    setCancelReason(null)
    setDetail(null)
    setDetailError('')
    setActionError('')
    setSelectedId(id)
  }

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setStatus('ALL')
    setProgress('ALL')
    setTab('RECEIVED')
    setChannel('ALL')
    setDeliveryFrom('')
    setDeliveryTo('')
    setUncheckedOnly(false)
    setEvidencePendingOnly(false)
    setKeywordInput('')
    setKeyword('')
    setPage(0)
    closeDetail()
    resetView()
  }

  function changeStatus(next: OrderStatusFilter) {
    setStatus(next)
    setPage(0)
    resetView()
  }

  function changeProgress(next: OrderProgressFilter) {
    setProgress(next)
    setPage(0)
    resetView()
  }

  /** 필터 하나 바꾸기: 첫 페이지로 */
  function applyFilter(change: () => void) {
    change()
    setPage(0)
    resetView()
  }

  /** 요약 카드: 다른 조건을 비우고 그 카드의 조건만 건다(카드 숫자 = 목록 건수) */
  function applyCard(card: keyof OrderSummary) {
    applyFilter(() => {
      setStatus(card === 'notDispatched' ? 'NOT_DISPATCHED' : 'ALL')
      setProgress(card === 'attention' ? 'ATTENTION' : 'ALL')
      setKeywordInput('')
      setKeyword('')
      setChannel('ALL')
      setTab(card === 'todayDelivery' || card === 'notDispatched' ? 'RECEIVED' : 'ALL')
      const day = card === 'todayDelivery' ? localDate(0) : ''
      setDeliveryFrom(day)
      setDeliveryTo(day)
      setUncheckedOnly(card === 'unchecked')
      setEvidencePendingOnly(false)
    })
  }

  function setDeliveryDay(day: string) {
    applyFilter(() => {
      setDeliveryFrom(day)
      setDeliveryTo(day)
    })
  }

  async function confirmChecked() {
    await runAction(checkOrder)
  }

  async function openEdit() {
    if (detail === null || !newOrderRef.current) return
    setActionError('')
    try {
      await newOrderRef.current.openEdit(detail.id)
    } catch (e) {
      setActionError(errorMessage(e, '주문을 불러오지 못했습니다.'))
    }
  }

  async function runStatusChange(change: OrderStatusChange) {
    if (change === 'COMPLETE' && !window.confirm('주문을 완료로 바꿀까요? 완료한 주문은 되돌릴 수 없어요.')) return
    await runAction((b, id) => changeOrderStatus(b, id, change))
  }

  async function submitCancel() {
    const reason = (cancelReason ?? '').trim()
    if (!reason) {
      setActionError('취소 사유를 적어 주세요.')
      return
    }
    // 실패하면 적은 사유를 남겨 둔다
    if (await runAction((b, id) => changeOrderStatus(b, id, 'CANCEL', reason))) setCancelReason(null)
  }

  function submitKeyword() {
    setKeyword(keywordInput)
    setPage(0)
    resetView()
  }

  function movePage(delta: number) {
    setPage((p) => p + delta)
    resetView()
  }

  const detailBody = (
    <>
            {detailError ? (
              <p className="py-8 text-center text-sm text-red-500">{detailError}</p>
            ) : detail === null ? (
              <div className="space-y-2">
                <Skeleton className="h-6 w-1/2" />
                <Skeleton className="h-24 w-full" />
                <Skeleton className="h-24 w-full" />
              </div>
            ) : (
              <div className="space-y-5">
                <div className="flex items-center gap-2">
                  <span className="text-base font-semibold">{detail.orderNo}</span>
                  <StatusBadge status={detail.status} />
                </div>

                <div className="space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-sm text-gray-500">주문 상태</span>
                    <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${CUSTOMER_STATUS_TONE[detail.orderStatus]}`}>
                      {CUSTOMER_ORDER_STATUS_LABEL[detail.orderStatus]}
                    </span>
                    <span className="flex-1" />
                    {statusActions(detail).map((a) => (
                      <Button
                        key={a.change}
                        size="sm"
                        variant={a.change === 'CANCEL' ? 'destructive' : 'outline'}
                        disabled={acting}
                        onClick={() => (a.change === 'CANCEL' ? setCancelReason('') : runStatusChange(a.change))}
                      >
                        {a.label}
                      </Button>
                    ))}
                    {detail.status === 'NOT_DISPATCHED' && detail.orderStatus === 'RECEIVED' && brandId !== null && (
                      <DispatchDialog
                        key={`dispatch-${detail.id}`}
                        brandId={brandId}
                        order={detail}
                        onDone={(next) => { setDetail(next); setReloadKey((k) => k + 1) }}
                      />
                    )}
                    {detail.status === 'NOT_DISPATCHED' && (detail.orderStatus === 'RECEIVED' || detail.orderStatus === 'ON_HOLD') && (
                      <Button size="sm" variant="outline" disabled={acting} onClick={openEdit}>수정</Button>
                    )}
                    {detail.status !== 'PAYMENT_PENDING' && detail.status !== 'EXPIRED' && (
                      <Button size="sm" variant="outline" disabled={acting} onClick={() => newOrderRef.current?.openCopy(detail)}>
                        복사
                      </Button>
                    )}
                  </div>
                  {cancelBlockedReason(detail) && (
                    <p className="text-xs text-gray-500">{cancelBlockedReason(detail)}</p>
                  )}
                  {cancelReason !== null && (
                    <div className="space-y-2 rounded-md border border-red-200 bg-red-50 p-3">
                      <label className="block text-xs text-red-800">
                        취소 사유 (필수, 100자 이내)
                        <Input
                          className="mt-1 bg-white"
                          value={cancelReason}
                          maxLength={100}
                          autoFocus
                          onChange={(e) => setCancelReason(e.target.value)}
                          placeholder="예: 고객 요청으로 취소"
                        />
                      </label>
                      <div className="flex justify-end gap-2">
                        <Button size="sm" variant="outline" disabled={acting} onClick={() => setCancelReason(null)}>돌아가기</Button>
                        <Button size="sm" variant="destructive" disabled={acting} onClick={submitCancel}>주문 취소</Button>
                      </div>
                    </div>
                  )}
                </div>

                {detail.unchecked ? (
                  <div className="flex items-center justify-between gap-2 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm">
                    <span className="text-amber-800">아직 아무도 확인하지 않은 주문이에요.</span>
                    <Button size="sm" disabled={acting} onClick={confirmChecked}>확인</Button>
                  </div>
                ) : (
                  detail.checkedAt && detail.intake.channel === 'AI_FLOWER' && (
                    <p className="text-xs text-gray-500">
                      확인 · {detail.checkedByName ?? '이름 없음'} · {dateTime(detail.checkedAt)}
                    </p>
                  )
                )}

                {(detail.status === 'PAID' || detail.status === 'ORDERED' || detail.status === 'ORDER_FAILED') && (
                  <div className="rounded-md border border-gray-100 bg-gray-50 px-3 py-2 text-sm">
                    <p className="font-medium">온우림 발주</p>
                    {detail.status === 'ORDERED' && (
                      <>
                        <p className="mt-1 text-gray-700">온우림 주문번호 {detail.onurimOrderNumber}</p>
                        <p className="mt-1 text-gray-700">
                          진행
                          <ProgressBadge status={detail.onurimStatus ?? 'PENDING'} delayed={detail.delayed} />
                        </p>
                        {detail.onurimVendorName && (
                          <p className="mt-1 text-gray-700">
                            수주사 {detail.onurimVendorName}
                            {vendorChanged(detail.items[0]?.vendorName ?? null, detail.onurimVendorName) && (
                              <span className="ml-1 text-xs text-orange-600">
                                (변경됨 · 처음 {detail.items[0]?.vendorName})
                              </span>
                            )}
                          </p>
                        )}
                        {detail.onurimAcceptedAt && (
                          <p className="mt-1 text-gray-500">수락 {dateTime(detail.onurimAcceptedAt)}</p>
                        )}
                        {detail.onurimCompletedAt && (
                          <p className="mt-1 text-gray-500">
                            {detail.onurimStatus === 'DELIVERED' ? '배송 완료' : '처리'} {dateTime(detail.onurimCompletedAt)}
                          </p>
                        )}
                        {(detail.onurimStatus === 'REJECTED' || detail.onurimStatus === 'CANCELLED') && (
                          <p className="mt-1 text-red-600">
                            고객에게는 &quot;확인 중이에요&quot;로 보여요. 사유는 온우림 주문 화면에서 확인해 주세요.
                          </p>
                        )}
                        {isOnurimCancelled(detail) && detail.orderStatus === 'RECEIVED' && brandId !== null && (
                          <div className="mt-2">
                            <DispatchDialog
                              key={`redispatch-${detail.id}-${detail.version}`}
                              brandId={brandId}
                              order={detail}
                              redispatch
                              onDone={(next) => { setDetail(next); setReloadKey((k) => k + 1) }}
                            />
                          </div>
                        )}
                        {detail.onurimStatus === 'REJECTED' && brandId !== null && (
                          <ReassignVendor
                            key={detail.id}
                            brandId={brandId}
                            orderId={detail.id}
                            onDone={(next) => { setDetail(next); setReloadKey((k) => k + 1) }}
                          />
                        )}
                        <p className="mt-1 text-xs text-gray-400">
                          {detail.onurimCheckedAt ? `온우림 확인 ${dateTime(detail.onurimCheckedAt)}` : '온우림 진행 상태 확인 전'}
                        </p>
                      </>
                    )}
                    {detail.status === 'PAID' && (
                      <p className="mt-1 text-gray-700">
                        보내는 중{detail.orderAttempts > 0 ? ` · ${detail.orderAttempts}번 실패, 다음 시도 ${dateTime(detail.nextAttemptAt ?? '')}` : ''}
                      </p>
                    )}
                    {detail.orderFailReason && detail.status !== 'ORDERED' && (
                      <p className="mt-1 text-red-600">
                        {detail.orderFailReason}
                        {detail.status === 'ORDER_FAILED' ? ` (시도 ${detail.orderAttempts}번)` : ''}
                      </p>
                    )}
                  </div>
                )}

                {isSuperAdmin && detail.status === 'PAYMENT_PENDING' && detail.testPaymentEnabled && (
                  <Button size="sm" variant="outline" disabled={acting} onClick={() => runAction(markTestPayment)}>
                    결제 완료로 처리(테스트) → 온우림 발주
                  </Button>
                )}
                {isSuperAdmin && detail.status === 'ORDER_FAILED' && (
                  <Button size="sm" variant="outline" disabled={acting} onClick={() => runAction(retryOnurimOrder)}>
                    온우림 발주 다시 시도
                  </Button>
                )}
                {actionError && <p className="text-sm text-red-500">{actionError}</p>}

                <dl className="divide-y divide-gray-100">
                  <InfoRow label="접수일시">{dateTime(detail.createdAt)}</InfoRow>
                  {detail.paidAt ? (
                    <>
                      <InfoRow label="결제일시">{dateTime(detail.paidAt)}</InfoRow>
                      <InfoRow label="결제">
                        {detail.payment
                          ? `토스 · ${detail.payment.method ?? '결제수단 미확인'} · ${detail.payment.amount.toLocaleString('ko-KR')}원`
                          : '테스트 결제(실제 결제 없음)'}
                        {detail.payment?.paymentKeyHint && (
                          <span className="ml-2 text-xs text-gray-400">결제 키 {detail.payment.paymentKeyHint}</span>
                        )}
                      </InfoRow>
                    </>
                  ) : (
                    detail.expiresAt && <InfoRow label="결제 만료">{dateTime(detail.expiresAt)}</InfoRow>
                  )}
                  <InfoRow label="배송일시">
                    {formatDelivery(detail.deliveryAt, detail.intake.deliveryTimeType, detail.intake.deliveryTimeCustom)}
                  </InfoRow>
                  <InfoRow label="주문자">{detail.ordererName} · {phone(detail.ordererPhone)}</InfoRow>
                  <InfoRow label="받는 분">
                    {detail.receiverName}
                    {detail.receiverPhone ? ` · ${phone(detail.receiverPhone)}` : ' · 휴대폰 없음'}
                  </InfoRow>
                  {detail.eventKind && <InfoRow label="행사">{EVENT_KIND_LABEL[detail.eventKind]}</InfoRow>}
                  {detail.sido && (
                    <InfoRow label="지역">
                      {detail.sido} {detail.sigungu ?? ''}
                    </InfoRow>
                  )}
                  <InfoRow label="배송지">
                    {[deliveryPlace(detail.placeName, detail.deliveryAddress), detail.deliveryAddressDetail].filter(Boolean).join(' ') || '-'}
                    {brandId !== null && canChangeDelivery(detail) && (
                      <ChangeDelivery
                        key={`delivery-${detail.id}`}
                        brandId={brandId}
                        detail={detail}
                        onDone={(next, vendorAccepted) => {
                          setDetail(next)
                          setCallVendorOrderId(vendorAccepted ? next.id : null)
                          setReloadKey((k) => k + 1)
                        }}
                      />
                    )}
                    {callVendorOrderId === detail.id && (
                      <p role="status" className="mt-1 rounded-md bg-amber-50 px-2 py-1 text-xs text-amber-800">
                        배송지를 바꿨어요. 꽃집이 이미 수락한 주문이라 온우림이 주문서 팩스를 다시 보냈어요 —
                        <strong className="font-semibold"> 꽃집에 전화로도 꼭 알려 주세요.</strong>
                      </p>
                    )}
                  </InfoRow>
                  <InfoRow label="리본 왼쪽">{detail.ribbonLeft || '-'}</InfoRow>
                  <InfoRow label="리본 오른쪽">{detail.ribbonRight || '-'}</InfoRow>
                  {detail.memo && <InfoRow label="요청 사항">{detail.memo}</InfoRow>}
                  {detail.intake.channel !== 'AI_FLOWER' && (
                    <InfoRow label="접수">
                      {ORDER_CHANNEL_LABEL[detail.intake.channel]}
                      {detail.intake.receivedByName ? ` · ${detail.intake.receivedByName}` : ''}
                    </InfoRow>
                  )}
                  {/* 예식·행사는 배송 시각이 곧 행사 시각(#1152) — 따로 보이는 건 예전 '예식 일시' 칸 값만 */}
                  {detail.intake.eventAt && detail.intake.deliveryTimeType !== 'CEREMONY' && detail.intake.deliveryTimeType !== 'EVENT' && (
                    <InfoRow label="행사 일시">{dateTime(detail.intake.eventAt)}</InfoRow>
                  )}
                  {detail.intake.cardMessage && <InfoRow label="카드 문구">{detail.intake.cardMessage}</InfoRow>}
                  {detail.intake.vendorMemo && <InfoRow label="수주사 메모">{detail.intake.vendorMemo}</InfoRow>}
                  {detail.intake.internalMemo && (
                    <InfoRow label="내부메모">
                      {detail.intake.internalMemo}
                      <span className="ml-1 text-xs text-gray-400">(온우림에 보내지 않음)</span>
                    </InfoRow>
                  )}
                  {detail.intake.paymentTerms && (
                    <InfoRow label="결제조건">
                      {PAYMENT_TERMS_LABEL[detail.intake.paymentTerms]}
                      {detail.intake.paymentTerms === 'CASH_RECEIPT' && detail.intake.cashReceiptType && (
                        <span className="ml-1 text-gray-500">
                          · {CASH_RECEIPT_TYPE_LABEL[detail.intake.cashReceiptType]}
                          {detail.intake.cashReceiptNumber && ` ${detail.intake.cashReceiptType === 'INCOME_DEDUCTION'
                            ? phone(detail.intake.cashReceiptNumber) : detail.intake.cashReceiptNumber}`}
                        </span>
                      )}
                    </InfoRow>
                  )}
                </dl>

                <div>
                  <p className="mb-2 text-sm font-medium">주문 상품</p>
                  <div className="overflow-x-auto rounded-md border border-gray-100">
                    <Table>
                      <TableHeader>
                        <TableRow>
                          <TableHead>상품</TableHead>
                          <TableHead className="text-right">수량</TableHead>
                          <TableHead className="text-right">판매금액</TableHead>
                          <TableHead className="text-right">온우림 금액</TableHead>
                          <TableHead className="text-right">합계</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {detail.items.map((it, idx) => (
                          <TableRow key={idx}>
                            <TableCell>
                              <div className="font-medium">
                                {it.ownProductId != null && (
                                  <span className="mr-1 rounded bg-violet-100 px-1.5 py-0.5 text-[11px] font-medium text-violet-700">자체</span>
                                )}
                                {it.name}
                                {it.spec ? ` (${it.spec})` : ''}
                              </div>
                              {it.vendorName && <div className="text-xs text-gray-400">{it.vendorName}</div>}
                            </TableCell>
                            <TableCell className="text-right">{it.quantity}</TableCell>
                            <TableCell className="whitespace-nowrap text-right">{won(it.unitPrice)}</TableCell>
                            <TableCell className="whitespace-nowrap text-right">{it.onurimPrice == null ? '-' : won(it.onurimPrice)}</TableCell>
                            <TableCell className="whitespace-nowrap text-right">{won(it.lineAmount)}</TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </div>
                  {detail.intake.adjustmentAmount !== 0 && (
                    <p className="mt-2 text-right text-xs text-gray-500">
                      상품 {won(detail.totalAmount - detail.intake.adjustmentAmount)} · 조정{' '}
                      {detail.intake.adjustmentAmount > 0 ? '+' : '−'}
                      {won(Math.abs(detail.intake.adjustmentAmount))}
                      {detail.intake.adjustmentReason ? `(${detail.intake.adjustmentReason})` : ''}
                    </p>
                  )}
                  <p className="mt-2 text-right text-sm font-semibold">총 {won(detail.totalAmount)}</p>
                  {brandId !== null && <OrderLedgerLine brandId={brandId} orderId={detail.id} version={detail.version} />}
                  {brandId !== null && (
                    <OrderDepositSection
                      brandId={brandId}
                      orderId={detail.id}
                      orderNo={detail.orderNo}
                      createdAt={detail.createdAt}
                      ordererName={detail.ordererName}
                      customer={detail.customerId === null ? null : { id: detail.customerId, name: detail.ordererName }}
                      version={detail.version}
                    />
                  )}
                </div>

                {brandId !== null && (
                  <OrderPointSection
                    key={`points-${detail.id}`}
                    brandId={brandId}
                    orderId={detail.id}
                    version={detail.version}
                    cancelled={detail.orderStatus === 'CANCELLED'}
                  />
                )}

                {brandId !== null && (
                  <OrderEvidenceSection
                    key={`evidence-${detail.id}`}
                    brandId={brandId}
                    orderId={detail.id}
                    version={detail.version}
                    onChanged={() => setReloadKey((k) => k + 1)}
                  />
                )}

                {brandId !== null && (
                  <DeliveryPhotos
                    brandId={brandId}
                    orderId={detail.id}
                    refreshKey={`${detail.version}-${detail.onurimStatus ?? ''}-${detail.onurimCheckedAt ?? ''}`}
                  />
                )}

                {brandId !== null && <PrintHistory key={`print-${detail.id}-${detail.version}`} brandId={brandId} orderId={detail.id} />}

                <div>
                  <p className="mb-2 text-sm font-medium">이력</p>
                  {history?.orderId !== detail.id ? (
                    <Skeleton className="h-12 w-full" />
                  ) : history.error ? (
                    <p className="text-xs text-red-500">이력을 불러오지 못했습니다.</p>
                  ) : history.items && history.items.length > 0 ? (
                    <ol className="space-y-1.5 border-l border-gray-200 pl-3">
                      {history.items.map((h, i) => (
                        <li key={i} className="text-xs">
                          <span className="text-gray-400">{dateTime(h.at)}</span>
                          <span className="ml-2 font-medium text-gray-700">{h.actionLabel}</span>
                          {h.actorName && <span className="ml-1 text-gray-500">· {h.actorName}</span>}
                          {h.summary && <p className="text-gray-500">{h.summary}</p>}
                        </li>
                      ))}
                    </ol>
                  ) : (
                    <p className="text-xs text-gray-400">기록이 없어요.</p>
                  )}
                </div>
              </div>
            )}
    </>
  )

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <h1 className="text-xl font-bold">주문 관리</h1>
          {brandId !== null && <NewOrderDialog ref={newOrderRef} brandId={brandId} onSaved={onOrderSaved} />}
        </div>
        {brands && brands.length > 0 && (
          <select
            aria-label="브랜드 선택"
            className={SELECT_CLASS}
            value={brandId ?? ''}
            onChange={(e) => changeBrand(e.target.value)}
          >
            {brands.map((b) => (
              <option key={b.id} value={b.id}>{b.name}</option>
            ))}
          </select>
        )}
      </div>

      {brandsError ? (
        <p className="py-8 text-center text-sm text-red-500">브랜드 목록을 불러오지 못했습니다.</p>
      ) : brands === null ? (
        <Skeleton className="h-24 w-full" />
      ) : brands.length === 0 ? (
        <Card>
          <CardContent>
            <p className="py-8 text-center text-sm text-gray-400">
              브랜드가 없습니다. 브랜드 관리에서 브랜드를 먼저 만드세요.
            </p>
          </CardContent>
        </Card>
      ) : (
        <div className="xl:flex xl:items-start xl:gap-4">
         <div className="min-w-0 flex-1 space-y-4">
          <div className="grid grid-cols-2 gap-2 lg:grid-cols-4">
            {SUMMARY_CARDS.map((c) => {
              const n = summary?.[c.key]
              return (
                <button
                  key={c.key}
                  type="button"
                  onClick={() => applyCard(c.key)}
                  className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-left transition-colors hover:bg-gray-50"
                >
                  <span className="block text-xs text-gray-500">{c.label}</span>
                  <span className={`text-xl font-bold ${n ? c.tone : 'text-gray-300'}`}>{n ?? '-'}</span>
                  <span className="ml-0.5 text-xs text-gray-400">건</span>
                </button>
              )
            })}
          </div>
          <Card>
            <CardContent className="space-y-3">
              <div className="flex flex-wrap items-center gap-1 border-b border-gray-100 pb-2" role="tablist" aria-label="주문 상태 탭">
                {ORDER_TABS.map((t) => (
                  <button
                    key={t.value}
                    type="button"
                    role="tab"
                    aria-selected={tab === t.value}
                    onClick={() => applyFilter(() => setTab(t.value))}
                    className={`rounded-md px-3 py-1.5 text-sm ${
                      tab === t.value ? 'bg-gray-900 font-medium text-white' : 'text-gray-600 hover:bg-gray-100'
                    }`}
                  >
                    {t.label}
                  </button>
                ))}
              </div>
              <div className="flex flex-wrap items-center gap-2">
                <select
                  aria-label="접수 경로 필터"
                  className={SELECT_CLASS}
                  value={channel}
                  onChange={(e) => applyFilter(() => setChannel(e.target.value as OrderChannel | 'ALL'))}
                >
                  <option value="ALL">전체 경로</option>
                  {CHANNEL_OPTIONS.map((c) => (
                    <option key={c} value={c}>{ORDER_CHANNEL_LABEL[c]}</option>
                  ))}
                </select>
                <span className="text-xs text-gray-500">배송일</span>
                <Button size="sm" variant={deliveryFrom === localDate(0) && deliveryTo === localDate(0) ? 'default' : 'outline'} onClick={() => setDeliveryDay(localDate(0))}>오늘</Button>
                <Button size="sm" variant={deliveryFrom === localDate(1) && deliveryTo === localDate(1) ? 'default' : 'outline'} onClick={() => setDeliveryDay(localDate(1))}>내일</Button>
                <input
                  type="date"
                  aria-label="배송일 시작"
                  className={DATE_CLASS}
                  value={deliveryFrom}
                  onChange={(e) => applyFilter(() => setDeliveryFrom(e.target.value))}
                />
                <span className="text-gray-400">~</span>
                <input
                  type="date"
                  aria-label="배송일 끝"
                  className={DATE_CLASS}
                  value={deliveryTo}
                  onChange={(e) => applyFilter(() => setDeliveryTo(e.target.value))}
                />
                {(deliveryFrom || deliveryTo) && (
                  <Button size="sm" variant="ghost" onClick={() => applyFilter(() => { setDeliveryFrom(''); setDeliveryTo('') })}>
                    날짜 지우기
                  </Button>
                )}
                <label className="ml-1 flex items-center gap-1 text-xs text-gray-600">
                  <input
                    type="checkbox"
                    checked={evidencePendingOnly}
                    onChange={(e) => applyFilter(() => setEvidencePendingOnly(e.target.checked))}
                  />
                  증빙 미처리만 보기
                </label>
              </div>
              <div className="flex flex-wrap items-center gap-2">
                <select
                  aria-label="상태 필터"
                  className={SELECT_CLASS}
                  value={status}
                  onChange={(e) => changeStatus(e.target.value as OrderStatusFilter)}
                >
                  {ORDER_STATUS_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>{o.label}</option>
                  ))}
                </select>
                <select
                  aria-label="진행 필터"
                  className={SELECT_CLASS}
                  value={progress}
                  onChange={(e) => changeProgress(e.target.value as OrderProgressFilter)}
                >
                  {ORDER_PROGRESS_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>{o.label}</option>
                  ))}
                </select>
                <Input
                  className="min-w-40 flex-1 sm:max-w-72"
                  placeholder="주문번호·주문자·받는 분·장소·전화 검색"
                  aria-label="주문 검색"
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && submitKeyword()}
                />
                <Button size="sm" variant="outline" onClick={submitKeyword}>검색</Button>
                <Button
                  size="sm"
                  variant="outline"
                  className="ml-auto"
                  onClick={() => { resetView(); setReloadKey((k) => k + 1) }}
                >
                  새로고침
                </Button>
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardContent>
              {loadError ? (
                <p className="py-8 text-center text-sm text-red-500">{loadError}</p>
              ) : data === null ? (
                <div className="space-y-2">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : items.length === 0 ? (
                <p className="py-8 text-center text-sm text-gray-400">
                  {data.total === 0 && !keyword && status === 'ALL' && tab === 'ALL'
                    ? '접수된 주문이 없습니다.'
                    : '조건에 맞는 주문이 없습니다.'}
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <p className="mb-2 text-sm text-gray-600">
                    {data.total.toLocaleString('ko-KR')}건 · 합계 <span className="font-semibold">{won(data.totalAmount)}</span>
                  </p>
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>주문번호</TableHead>
                        <TableHead>상태</TableHead>
                        <TableHead>접수일시</TableHead>
                        <TableHead>배송일시</TableHead>
                        <TableHead>주문자</TableHead>
                        <TableHead>받는 분</TableHead>
                        <TableHead>상품</TableHead>
                        <TableHead>수주사</TableHead>
                        <TableHead className="text-right">금액</TableHead>
                        <TableHead>증빙</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {items.map((o) => (
                        <TableRow
                          key={o.id}
                          className={`cursor-pointer ${
                            selectedId === o.id ? 'bg-gray-100' : o.unchecked ? 'bg-amber-50 hover:bg-amber-100' : 'hover:bg-gray-50'
                          }`}
                          tabIndex={0}
                          onClick={() => openDetail(o.id)}
                          onKeyDown={(e) => e.key === 'Enter' && openDetail(o.id)}
                        >
                          <TableCell className="whitespace-nowrap font-medium">
                            {o.orderNo}
                            {o.unchecked && (
                              <span className="ml-1 rounded bg-amber-500 px-1.5 py-0.5 text-[11px] font-medium text-white">미확인</span>
                            )}
                          </TableCell>
                          <TableCell>
                            <StatusBadge status={o.status} />
                            {o.status === 'ORDERED' && <ProgressBadge status={o.onurimStatus} delayed={o.delayed} />}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">{dateTime(o.createdAt)}</TableCell>
                          <TableCell className="whitespace-nowrap">{formatDelivery(o.deliveryAt, o.deliveryTimeType, o.deliveryTimeCustom)}</TableCell>
                          <TableCell className="whitespace-nowrap">
                            {o.ordererName}
                            {o.channel !== 'AI_FLOWER' && (
                              <span className="ml-1 text-xs text-gray-400">{ORDER_CHANNEL_LABEL[o.channel]}</span>
                            )}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">{o.receiverName}</TableCell>
                          <TableCell>{o.itemSummary}</TableCell>
                          <TableCell className="whitespace-nowrap">
                            {o.onurimVendorName ?? o.vendorName ?? '-'}
                            {vendorChanged(o.vendorName, o.onurimVendorName) && (
                              <span className="ml-1 text-xs text-orange-600">변경</span>
                            )}
                          </TableCell>
                          <TableCell className="whitespace-nowrap text-right">{won(o.totalAmount)}</TableCell>
                          <TableCell><EvidenceBadge status={o.evidenceStatus} /></TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              )}

              {data && data.total > 0 && (
                <div className="mt-3 flex items-center justify-between text-xs text-gray-500">
                  <span>총 {data.total.toLocaleString('ko-KR')}건</span>
                  <div className="flex items-center gap-2">
                    <Button size="sm" variant="outline" disabled={page === 0} onClick={() => movePage(-1)}>
                      이전
                    </Button>
                    <span>{page + 1} / {totalPages}</span>
                    <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => movePage(1)}>
                      다음
                    </Button>
                  </div>
                </div>
              )}
            </CardContent>
          </Card>
         </div>
          {wide && selectedId !== null && (
            <aside
              aria-label="주문 상세"
              className="sticky top-4 max-h-[calc(100vh-2rem)] w-[30rem] shrink-0 overflow-y-auto rounded-lg border border-gray-200 bg-white px-4 pb-6"
            >
              <div className="sticky top-0 z-10 -mx-4 mb-2 flex items-center justify-between border-b border-gray-100 bg-white px-4 py-3">
                <span className="text-sm font-semibold">주문 상세</span>
                <Button size="sm" variant="ghost" onClick={closeDetail}>닫기</Button>
              </div>
              {detailBody}
            </aside>
          )}
        </div>
      )}

      <Sheet open={selectedId !== null && !wide} onOpenChange={(open) => { if (!open) closeDetail() }}>
        <SheetContent className="overflow-y-auto data-[side=right]:sm:max-w-lg">
          <SheetHeader>
            <SheetTitle>주문 상세</SheetTitle>
          </SheetHeader>
          <div className="px-4 pb-6">
            {detailBody}
          </div>
        </SheetContent>
      </Sheet>
    </div>
  )
}
