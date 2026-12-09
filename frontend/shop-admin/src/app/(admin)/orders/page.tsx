'use client'

import { Suspense, useEffect, useState } from 'react'
import { useSearchParams } from 'next/navigation'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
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
import { NewOrderDialog } from '@/components/orders/NewOrderDialog'
import { formatPhone } from '@/lib/phone'
import { fetchOrder, fetchOrders, markTestPayment, retryOnurimOrder } from '@/lib/api/orderApi'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import {
  ONURIM_PROGRESS_LABEL,
  ORDER_CHANNEL_LABEL,
  ORDER_STATUS_LABEL,
  PAYMENT_TERMS_LABEL,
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
  const [page, setPage] = useState(0)

  const [data, setData] = useState<AdminOrderPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [detail, setDetail] = useState<AdminOrderDetail | null>(null)
  const [detailError, setDetailError] = useState('')
  const [acting, setActing] = useState(false)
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
    fetchOrders(brandId, { status, progress, keyword, page, size: PAGE_SIZE })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setLoadError('')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '주문 목록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, status, progress, keyword, page, reloadKey])

  useEffect(() => {
    if (brandId === null || selectedId === null) return
    let cancelled = false
    fetchOrder(brandId, selectedId)
      .then((result) => { if (!cancelled) setDetail(result) })
      .catch((e) => { if (!cancelled) setDetailError(errorMessage(e, '주문 상세를 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, selectedId])

  function resetView() {
    setData(null)
    setLoadError('')
  }

  function closeDetail() {
    setSelectedId(null)
    setDetail(null)
    setDetailError('')
    setActionError('')
  }

  async function runAction(action: (brandId: number, orderId: number) => Promise<AdminOrderDetail>) {
    if (brandId === null || detail === null || acting) return
    setActing(true)
    setActionError('')
    try {
      setDetail(await action(brandId, detail.id))
      setReloadKey((k) => k + 1)
    } catch (e) {
      setActionError(errorMessage(e, '처리하지 못했습니다.'))
    } finally {
      setActing(false)
    }
  }

  /** 신규 주문 저장 → 목록 처음부터 다시 읽고 새 주문 상세 열기 */
  function onOrderSaved(saved: AdminOrderDetail) {
    setStatus('ALL')
    setProgress('ALL')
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
    setDetail(null)
    setDetailError('')
    setActionError('')
    setSelectedId(id)
  }

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setStatus('ALL')
    setProgress('ALL')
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

  function submitKeyword() {
    setKeyword(keywordInput)
    setPage(0)
    resetView()
  }

  function movePage(delta: number) {
    setPage((p) => p + delta)
    resetView()
  }

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <h1 className="text-xl font-bold">주문 관리</h1>
          {brandId !== null && <NewOrderDialog brandId={brandId} onSaved={onOrderSaved} />}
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
        <>
          <Card>
            <CardContent className="space-y-3">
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
                  placeholder="주문번호·주문자명·휴대폰 검색"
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
                  {data.total === 0 && !keyword && status === 'ALL'
                    ? '접수된 주문이 없습니다.'
                    : '조건에 맞는 주문이 없습니다.'}
                </p>
              ) : (
                <div className="overflow-x-auto">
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
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {items.map((o) => (
                        <TableRow
                          key={o.id}
                          className="cursor-pointer hover:bg-gray-50"
                          tabIndex={0}
                          onClick={() => openDetail(o.id)}
                          onKeyDown={(e) => e.key === 'Enter' && openDetail(o.id)}
                        >
                          <TableCell className="whitespace-nowrap font-medium">{o.orderNo}</TableCell>
                          <TableCell>
                            <StatusBadge status={o.status} />
                            {o.status === 'ORDERED' && <ProgressBadge status={o.onurimStatus} delayed={o.delayed} />}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">{dateTime(o.createdAt)}</TableCell>
                          <TableCell className="whitespace-nowrap">{dateTime(o.deliveryAt)}</TableCell>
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
        </>
      )}

      <Sheet open={selectedId !== null} onOpenChange={(open) => { if (!open) closeDetail() }}>
        <SheetContent className="overflow-y-auto data-[side=right]:sm:max-w-lg">
          <SheetHeader>
            <SheetTitle>주문 상세</SheetTitle>
          </SheetHeader>
          <div className="px-4 pb-6">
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
                  <InfoRow label="배송일시">{dateTime(detail.deliveryAt)}</InfoRow>
                  <InfoRow label="주문자">{detail.ordererName} · {phone(detail.ordererPhone)}</InfoRow>
                  <InfoRow label="받는 분">
                    {detail.receiverName}
                    {detail.receiverPhone ? ` · ${phone(detail.receiverPhone)}` : ' · 휴대폰 없음'}
                  </InfoRow>
                  {detail.eventKind && <InfoRow label="행사">{EVENT_KIND_LABEL[detail.eventKind]}</InfoRow>}
                  {detail.placeName && <InfoRow label="장소">{detail.placeName}</InfoRow>}
                  {detail.sido && (
                    <InfoRow label="지역">
                      {detail.sido} {detail.sigungu ?? ''}
                    </InfoRow>
                  )}
                  <InfoRow label="배송지">
                    {[detail.deliveryAddress, detail.deliveryAddressDetail].filter(Boolean).join(' ') || '-'}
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
                  {detail.intake.eventAt && <InfoRow label="행사 일시">{dateTime(detail.intake.eventAt)}</InfoRow>}
                  {detail.intake.cardMessage && <InfoRow label="카드 문구">{detail.intake.cardMessage}</InfoRow>}
                  {detail.intake.vendorMemo && <InfoRow label="수주사 메모">{detail.intake.vendorMemo}</InfoRow>}
                  {detail.intake.internalMemo && (
                    <InfoRow label="내부메모">
                      {detail.intake.internalMemo}
                      <span className="ml-1 text-xs text-gray-400">(온우림에 보내지 않음)</span>
                    </InfoRow>
                  )}
                  {detail.intake.paymentTerms && (
                    <InfoRow label="결제조건">{PAYMENT_TERMS_LABEL[detail.intake.paymentTerms]}</InfoRow>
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
                </div>
              </div>
            )}
          </div>
        </SheetContent>
      </Sheet>
    </div>
  )
}
