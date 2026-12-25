'use client'

import { useState, useEffect, useRef } from 'react'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { AcceptOrderBadge, AcceptOrderButton, RejectOrderButton, OrderStatusBadge, AdjustmentRequestBadge } from '@/components/common/StatusBadge'
import { ClickableMessageBadge } from '@/components/common/DeliveryPhotoCell'
import { canOrder, canReceive, isSuperAdmin as sessionIsSuperAdmin } from '@/lib/session'
import { fetchOrdersPaged, downloadOrdersExcel, updateOrderStatus, OrderSearchParams } from '@/lib/api/orderApi'
import { PageResult } from '@/types/page'
import { Pagination } from '@/components/ui/Pagination'
import { useOrderUpdatedListener } from '@/components/common/useOrderSync'
import { getDeliveryDateRowBg, getDeliveryDateTextStyle, formatDeliveryShort, splitOrderNumber, openOrderWindow } from '@/lib/utils'
import { OrderStatus, Order } from '@/types/order'
import { Download } from 'lucide-react'
import { ReferencePhotoIcon } from '@/components/common/ReferencePhotoViewer'
import { ReceiptConfirmButton } from '@/components/common/ReceiptConfirmDialog'
import { OrderDetailPopup } from '@/components/common/OrderDetailPopup'
import { highlightGrade } from '@/lib/utils/productName'
import { orderTotalOf } from '@/lib/utils/orderAmount'
import { fmtMinute } from '@/lib/utils/formatDateTime'
import { useIsClient } from '@/hooks/use-is-client'

type SearchField = '발주사명' | '수주사명' | '주문일' | '배송일' | '주문자' | '받는분' | '배달장소' | '보내는분' | '인수자' | '주문번호'
type DeletedFilter = '정상' | '삭제' | '전체'

const SEARCH_FIELDS: SearchField[] = ['발주사명', '수주사명', '주문일', '배송일', '주문자', '받는분', '배달장소', '보내는분', '인수자', '주문번호']

const STATUS_TO_API: Partial<Record<OrderStatus, string>> = {
  '발주대기': 'PENDING',
  '수주완료': 'ACCEPTED',
  '배송완료': 'DELIVERED',
  '수주거절': 'REJECTED',
  '주문취소': 'CANCELLED',
}

type StringOrderSearchKey = Exclude<{ [K in keyof OrderSearchParams]: OrderSearchParams[K] extends string | undefined ? K : never }[keyof OrderSearchParams], 'view'>
const SERVER_FIELD_MAP: Partial<Record<SearchField, StringOrderSearchKey>> = {
  '주문번호': 'orderNumber',
  '주문자': 'ordererName',
  '보내는분': 'ribbonLeft',
  '인수자': 'receiverName',
  '배달장소': 'address',
  '받는분': 'recipientName',
  '수주사명': 'vendorName',
  '발주사명': 'orderingCompanyName',
}

const MSG_STATUS_FILTERS: { label: string; value: string }[] = [
  { label: '전체', value: 'ALL' },
  { label: '미발송', value: 'NONE' },
  { label: '발송', value: 'SENT' },
  { label: '실패', value: 'FAIL' },
]

function matchField(o: Order, field: SearchField, value: string): boolean {
  if (!value.trim()) return true
  const v = value.trim()
  switch (field) {
    case '발주사명': return (o.orderingCompanyName ?? '').includes(v)
    case '수주사명': return o.vendorName.includes(v)
    case '주문일':   return o.orderedAt.includes(v)
    case '배송일':   return o.deliveryAt.includes(v)
    case '주문자':   return o.ordererName.includes(v)
    case '받는분':   return (o.recipientName ?? '').includes(v)
    case '배달장소': return `${o.placeName} ${o.roomName} ${o.address}`.includes(v)
    case '보내는분': return o.ribbonLeft.includes(v)
    case '인수자':   return true  // server-side
    case '주문번호': return o.orderNumber.includes(v)
  }
}

const STATUS_FILTERS: { label: string; value: OrderStatus | 'ALL' }[] = [
  { label: '전체', value: 'ALL' },
  { label: '발주대기', value: '발주대기' },
  { label: '수주완료', value: '수주완료' },
  { label: '배송완료', value: '배송완료' },
  { label: '수주거절', value: '수주거절' },
  { label: '주문취소', value: '주문취소' },
]

const PAGE_SIZE_OPTIONS = [10, 50, 100, 200, 300, 500]
const THIS_YEAR = new Date().getFullYear()
const YEAR_OPTIONS = [THIS_YEAR + 1, THIS_YEAR, THIS_YEAR - 1]

function getMonthRange(year: number, month: number): { from: string; to: string } {
  const m = String(month).padStart(2, '0')
  const lastDay = new Date(year, month, 0).getDate()
  return { from: `${year}-${m}-01`, to: `${year}-${m}-${String(lastDay).padStart(2, '0')}` }
}

function formatDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

export default function ReceivedOrdersPage() {
  const today = new Date()
  const initYear = today.getFullYear()
  const initMonth = today.getMonth() + 1
  const initRange = getMonthRange(initYear, initMonth)

  const [result, setResult] = useState<PageResult<Order> | null>(null)
  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(10)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set())
  const [excelLoading, setExcelLoading] = useState(false)

  const [statusFilter, setStatusFilter] = useState<OrderStatus | 'ALL'>('ALL')
  const [msgStatusFilter, setMsgStatusFilter] = useState('ALL')
  const [deletedFilter, setDeletedFilter] = useState<DeletedFilter>('정상')
  const [selectedYear, setSelectedYear] = useState(initYear)
  const [selectedMonth, setSelectedMonth] = useState(initMonth)
  const [dateFrom, setDateFrom] = useState(initRange.from)
  const [dateTo, setDateTo] = useState(initRange.to)
  const [search1Field, setSearch1Field] = useState<SearchField>('주문번호')
  const [search1Value, setSearch1Value] = useState('')
  const [search2Field, setSearch2Field] = useState<SearchField>('수주사명')
  const [search2Value, setSearch2Value] = useState('')

  const [appliedDeletedFilter, setAppliedDeletedFilter] = useState<DeletedFilter>('정상')
  const [applied1Field, setApplied1Field] = useState<SearchField>('주문번호')
  const [applied1Value, setApplied1Value] = useState('')
  const [applied2Field, setApplied2Field] = useState<SearchField>('수주사명')
  const [applied2Value, setApplied2Value] = useState('')
  const [completedAtFrom, setCompletedAtFrom] = useState('')
  const [completedAtTo, setCompletedAtTo] = useState('')

  const isClient = useIsClient()
  const isSuperAdmin = isClient && sessionIsSuperAdmin()
  const canSeeMsgTime = isSuperAdmin || (isClient && canOrder() && !canReceive())

  const [msgTimeSortDir, setMsgTimeSortDir] = useState<'asc' | 'desc' | null>(null)

  const [popups, setPopups] = useState<Array<{ id: string; zIndex: number }>>([])
  const nextZ = useRef(1000)
  const isUserInteracting = useRef(false)

  function openPopup(orderId: string) {
    isUserInteracting.current = true
    setPopups((prev) => {
      const existing = prev.find((p) => p.id === orderId)
      if (existing) {
        return prev.map((p) => p.id === orderId ? { ...p, zIndex: ++nextZ.current } : p)
      }
      return [...prev, { id: orderId, zIndex: ++nextZ.current }]
    })
  }

  function closePopup(orderId: string) {
    setPopups((prev) => {
      const next = prev.filter((p) => p.id !== orderId)
      if (next.length === 0) isUserInteracting.current = false
      return next
    })
  }

  function focusPopup(orderId: string) {
    setPopups((prev) => prev.map((p) => p.id === orderId ? { ...p, zIndex: ++nextZ.current } : p))
  }

  function buildServerParams(fromDate = dateFrom, toDate = dateTo): OrderSearchParams {
    const params: OrderSearchParams = { view: 'VENDOR' }
    if (statusFilter !== 'ALL') params.status = STATUS_TO_API[statusFilter]
    if (msgStatusFilter !== 'ALL') params.messageStatus = msgStatusFilter
    if (fromDate) params.deliveryDateFrom = fromDate
    if (toDate) params.deliveryDateTo = toDate
    const key1 = SERVER_FIELD_MAP[search1Field]
    if (key1 && search1Value) params[key1] = search1Value
    const key2 = SERVER_FIELD_MAP[search2Field]
    if (key2 && search2Value) params[key2] = search2Value
    if (isSuperAdmin && deletedFilter === '삭제') params.deleted = true
    if (isSuperAdmin && completedAtFrom) params.completedAtFrom = completedAtFrom
    if (isSuperAdmin && completedAtTo) params.completedAtTo = completedAtTo
    if (msgTimeSortDir) { params.sortBy = 'messageSentAt'; params.sortDir = msgTimeSortDir }
    return params
  }

  function loadOrders(params: OrderSearchParams = {}, p = 0, size = pageSize, opts: { silent?: boolean } = {}) {
    const silent = opts.silent ?? false
    if (!silent) { setLoading(true); setLoadError(null) }
    fetchOrdersPaged(params, p, size)
      .then((r) => { setResult(r); if (silent) setLoadError(null) })
      .catch(() => { if (!silent) setLoadError('수주 목록을 불러오지 못했습니다.') })
      .finally(() => { if (!silent) setLoading(false) })
  }

  useEffect(() => { loadOrders(buildServerParams(initRange.from, initRange.to)) }, [])
  useOrderUpdatedListener(() => loadOrders(buildServerParams(), page, pageSize, { silent: true }))

  const buildServerParamsRef = useRef(buildServerParams)
  buildServerParamsRef.current = buildServerParams

  const loadOrdersRef = useRef(loadOrders)
  loadOrdersRef.current = loadOrders

  useEffect(() => {
    const timer = setInterval(() => {
      if (isUserInteracting.current) return
      if (document.visibilityState !== 'visible') return
      loadOrdersRef.current(buildServerParamsRef.current(), page, undefined, { silent: true })
    }, 300_000)
    return () => clearInterval(timer)
  }, [page])

  function selectMonth(year: number, month: number) {
    setSelectedYear(year)
    setSelectedMonth(month)
    const from = month === 0 ? `${year}-01-01` : getMonthRange(year, month).from
    const to = month === 0 ? `${year}-12-31` : getMonthRange(year, month).to
    setDateFrom(from)
    setDateTo(to)
    setPage(0)
    setSelectedIds(new Set())
    loadOrders(buildServerParams(from, to), 0)
  }

  function selectDate(d: Date) {
    const s = formatDate(d)
    setDateFrom(s)
    setDateTo(s)
    setSelectedMonth(0)
    setPage(0)
    setSelectedIds(new Set())
    loadOrders(buildServerParams(s, s), 0)
  }

  const handleSearch = () => {
    setAppliedDeletedFilter(deletedFilter)
    setApplied1Field(search1Field)
    setApplied1Value(SERVER_FIELD_MAP[search1Field] ? '' : search1Value)
    setApplied2Field(search2Field)
    setApplied2Value(SERVER_FIELD_MAP[search2Field] ? '' : search2Value)
    setPage(0)
    setSelectedIds(new Set())
    loadOrders(buildServerParams(), 0)
  }

  const handleReset = () => {
    const r = getMonthRange(initYear, initMonth)
    setStatusFilter('ALL'); setMsgStatusFilter('ALL'); setDeletedFilter('정상')
    setSelectedYear(initYear); setSelectedMonth(initMonth)
    setDateFrom(r.from); setDateTo(r.to)
    setSearch1Field('주문번호'); setSearch1Value('')
    setSearch2Field('수주사명'); setSearch2Value('')
    setAppliedDeletedFilter('정상')
    setApplied1Field('주문번호'); setApplied1Value('')
    setApplied2Field('수주사명'); setApplied2Value('')
    setCompletedAtFrom(''); setCompletedAtTo('')
    setMsgTimeSortDir(null)
    setPage(0)
    setSelectedIds(new Set())
    loadOrders({ deliveryDateFrom: r.from, deliveryDateTo: r.to }, 0)
  }

  const handlePageChange = (p: number) => {
    setPage(p)
    setSelectedIds(new Set())
    loadOrders(buildServerParams(), p)
  }

  const handlePageSizeChange = (size: number) => {
    setPageSize(size)
    setPage(0)
    setSelectedIds(new Set())
    loadOrders(buildServerParams(), 0, size)
  }

  const orders = result?.content ?? []
  const filtered = orders.filter((o) => {
    const matchDeleted =
      appliedDeletedFilter === '전체' ||
      (appliedDeletedFilter === '정상' && !o.isDeleted) ||
      (appliedDeletedFilter === '삭제' && !!o.isDeleted)
    const match1 = !SERVER_FIELD_MAP[applied1Field] ? matchField(o, applied1Field, applied1Value) : true
    const match2 = !SERVER_FIELD_MAP[applied2Field] ? matchField(o, applied2Field, applied2Value) : true
    return matchDeleted && match1 && match2
  })

  const allSelected = filtered.length > 0 && filtered.every((o) => selectedIds.has(o.id))
  const toggleAll = () => setSelectedIds((prev) => {
    const next = new Set(prev)
    if (allSelected) filtered.forEach((o) => next.delete(o.id))
    else filtered.forEach((o) => next.add(o.id))
    return next
  })
  const toggleOne = (id: string) => setSelectedIds((prev) => {
    const next = new Set(prev)
    if (next.has(id)) next.delete(id); else next.add(id)
    return next
  })

  const handleExcelDownload = async () => {
    if (selectedIds.size === 0) return
    setExcelLoading(true)
    try { await downloadOrdersExcel(Array.from(selectedIds)) }
    catch { alert('엑셀 다운로드에 실패했습니다. 잠시 후 다시 시도해 주세요.') }
    finally { setExcelLoading(false) }
  }

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-bold">수주 목록</h1>

      {loadError && (
        <div className="rounded-md border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-600">
          {loadError}
        </div>
      )}

      {/* 검색 영역 */}
      <div className="rounded-lg border bg-white p-4">
        <div className="flex flex-wrap items-center gap-3">
          <span className="w-14 shrink-0 text-xs font-medium text-gray-500">주문 상태</span>
          {STATUS_FILTERS.map(({ label, value }) => (
            <label key={value} className="flex cursor-pointer items-center gap-1.5">
              <input
                type="radio"
                name="statusFilter"
                checked={statusFilter === value}
                onChange={() => setStatusFilter(value)}
                className="accent-green-700"
              />
              <span className="text-sm text-gray-700">{label}</span>
            </label>
          ))}
        </div>

        <div className="mt-2 flex flex-wrap items-center gap-3">
          <span className="w-14 shrink-0 text-xs font-medium text-gray-500">문자현황</span>
          {MSG_STATUS_FILTERS.map(({ label, value }) => (
            <label key={value} className="flex cursor-pointer items-center gap-1.5">
              <input
                type="radio"
                name="msgStatusFilter"
                checked={msgStatusFilter === value}
                onChange={() => setMsgStatusFilter(value)}
                className="accent-green-700"
              />
              <span className="text-sm text-gray-700">{label}</span>
            </label>
          ))}
        </div>

        {/* 배송월 */}
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <span className="w-14 shrink-0 text-xs font-medium text-gray-500">배송월</span>
          <select
            value={selectedYear}
            onChange={(e) => selectMonth(Number(e.target.value), selectedMonth)}
            className="rounded-md border px-2 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
          >
            {YEAR_OPTIONS.map((y) => <option key={y} value={y}>{y}년</option>)}
          </select>
          <div className="flex flex-wrap gap-1">
            {[{ label: '전체', value: 0 }, ...Array.from({ length: 12 }, (_, i) => ({ label: `${i + 1}월`, value: i + 1 }))].map(({ label, value }) => (
              <button
                key={value}
                type="button"
                onClick={() => selectMonth(selectedYear, value)}
                className={`rounded px-2.5 py-1 text-xs font-medium transition-colors ${
                  selectedMonth === value ? 'bg-green-700 text-white' : 'bg-gray-100 text-gray-600 hover:bg-gray-200'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        {/* 배송날짜 + 정상/삭제 */}
        <div className="mt-2 flex flex-wrap items-center gap-2">
          <span className="w-14 shrink-0 text-xs font-medium text-gray-500">배송날짜</span>
          <input
            type="date"
            value={dateFrom}
            onChange={(e) => { setDateFrom(e.target.value); setSelectedMonth(0) }}
            className="rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
          />
          <span className="text-sm text-gray-400">~</span>
          <input
            type="date"
            value={dateTo}
            onChange={(e) => { setDateTo(e.target.value); setSelectedMonth(0) }}
            className="rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
          />
          <button type="button" onClick={() => selectDate(today)}
            className="rounded px-2.5 py-1.5 text-xs font-medium bg-gray-100 text-gray-600 hover:bg-gray-200">
            금일
          </button>
          <button type="button" onClick={() => { const d = new Date(today); d.setDate(d.getDate() + 1); selectDate(d) }}
            className="rounded px-2.5 py-1.5 text-xs font-medium bg-gray-100 text-gray-600 hover:bg-gray-200">
            익일
          </button>
          {isSuperAdmin && (
            <select
              value={deletedFilter}
              onChange={(e) => setDeletedFilter(e.target.value as DeletedFilter)}
              className="rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
            >
              <option value="정상">정상</option>
              <option value="삭제">삭제</option>
            </select>
          )}
        </div>

        {/* 배송완료 일시 (슈퍼관리자 전용) */}
        {isSuperAdmin && (
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <span className="w-14 shrink-0 text-xs font-medium text-gray-500">완료일시</span>
            <input
              type="date"
              value={completedAtFrom}
              onChange={(e) => setCompletedAtFrom(e.target.value)}
              className="rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
            />
            <span className="text-sm text-gray-400">~</span>
            <input
              type="date"
              value={completedAtTo}
              onChange={(e) => setCompletedAtTo(e.target.value)}
              className="rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
            />
          </div>
        )}

        {/* 검색 조건 2쌍 */}
        <div className="mt-2 flex flex-wrap gap-2">
          <div className="flex min-w-0 flex-1 gap-1.5">
            <select
              value={search1Field}
              onChange={(e) => setSearch1Field(e.target.value as SearchField)}
              className="w-28 shrink-0 rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
            >
              {SEARCH_FIELDS.map((f) => <option key={f} value={f}>{f}</option>)}
            </select>
            <input
              type="text"
              placeholder={`${search1Field} 검색`}
              value={search1Value}
              onChange={(e) => setSearch1Value(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleSearch()}
              className="min-w-0 flex-1 rounded-md border px-3 py-2 text-sm placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-green-700"
            />
          </div>
          <div className="hidden min-w-0 flex-1 gap-1.5 sm:flex">
            <select
              value={search2Field}
              onChange={(e) => setSearch2Field(e.target.value as SearchField)}
              className="w-28 shrink-0 rounded-md border px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
            >
              {SEARCH_FIELDS.map((f) => <option key={f} value={f}>{f}</option>)}
            </select>
            <input
              type="text"
              placeholder={`${search2Field} 검색`}
              value={search2Value}
              onChange={(e) => setSearch2Value(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleSearch()}
              className="min-w-0 flex-1 rounded-md border px-3 py-2 text-sm placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-green-700"
            />
          </div>
          <button
            onClick={handleSearch}
            className="rounded-md bg-green-700 px-4 py-2 text-sm font-medium text-white hover:bg-green-800"
          >
            검색
          </button>
          <button
            onClick={handleReset}
            className="rounded-md border px-4 py-2 text-sm font-medium text-gray-500 hover:bg-gray-50"
          >
            초기화
          </button>
        </div>
      </div>

      {/* 검색 결과 요약 + 엑셀 다운로드 */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4 text-sm">
          {selectedIds.size > 0 ? (
            <>
              <span className="text-gray-500">건수 <strong className="text-green-700">{selectedIds.size}</strong>건</span>
              <span className="text-gray-300">|</span>
              <span className="text-gray-500">수주금액 <strong className="text-green-700">{filtered.filter((o) => selectedIds.has(o.id)).reduce((sum, o) => sum + orderTotalOf(o), 0).toLocaleString()}</strong>원</span>
            </>
          ) : (
            <>
              <span className="text-gray-500">건수 <strong className="text-gray-900">{result?.totalElements ?? 0}</strong>건</span>
              <span className="text-gray-300">|</span>
              <span className="text-gray-500">수주금액 <strong className="text-gray-900">{(result?.totalAmount ?? 0).toLocaleString()}</strong>원</span>
            </>
          )}
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={handleExcelDownload}
            disabled={selectedIds.size === 0 || excelLoading}
            className="hidden sm:inline-flex items-center gap-1.5 rounded-md border border-green-700 px-3 py-1.5 text-sm font-medium text-green-700 hover:bg-green-50 disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Download className="h-3.5 w-3.5" />
            {selectedIds.size > 0 ? `엑셀 다운로드 (${selectedIds.size})` : '엑셀 다운로드'}
          </button>
          <select
            value={pageSize}
            onChange={(e) => handlePageSizeChange(Number(e.target.value))}
            className="rounded-md border px-2 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
          >
            {PAGE_SIZE_OPTIONS.map((s) => (
              <option key={s} value={s}>{s}개씩</option>
            ))}
          </select>
        </div>
      </div>

      {/* 데스크톱 테이블 */}
      <div className="hidden rounded-lg border bg-white md:block">
        <Table>
          <TableHeader>
            <TableRow className="[&>th]:h-auto [&>th]:py-1.5 [&>th]:text-xs">
              <TableHead className="w-8">
                <input
                  type="checkbox"
                  checked={allSelected}
                  onChange={toggleAll}
                  className="accent-green-700"
                  title="전체 선택"
                />
              </TableHead>
              <TableHead className="w-24">주문번호</TableHead>
              <TableHead><div>배송요구일</div><div className="font-normal text-gray-400">주문접수일</div></TableHead>
              <TableHead className="w-44"><div>발주업체 / 주문자</div><div className="font-normal text-gray-400">수주업체</div></TableHead>
              <TableHead><div>상품명</div><div className="font-normal text-gray-400">받는분</div></TableHead>
              <TableHead className="w-64"><div>보내는이</div><div className="font-normal text-gray-400">배송지</div></TableHead>
              <TableHead>수량</TableHead>
              <TableHead>수주금액</TableHead>
              <TableHead>
                <div>배송현황</div>
                <div className="text-[10px] font-normal text-gray-400">승인 / 완료시간</div>
              </TableHead>
              <TableHead>
                {canSeeMsgTime ? (
                  <button
                    type="button"
                    onClick={() => {
                      const next = msgTimeSortDir === 'desc' ? 'asc' : 'desc'
                      setMsgTimeSortDir(next)
                      setPage(0)
                      setSelectedIds(new Set())
                      loadOrders({ ...buildServerParams(), sortBy: 'messageSentAt', sortDir: next }, 0)
                    }}
                    className="flex items-center gap-0.5 hover:text-green-700"
                  >
                    문자발송
                    <span className="text-[10px]">{msgTimeSortDir === 'asc' ? '↑' : msgTimeSortDir === 'desc' ? '↓' : '↕'}</span>
                  </button>
                ) : '문자발송'}
              </TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={10} className="py-10 text-center text-sm text-gray-400">
                  불러오는 중...
                </TableCell>
              </TableRow>
            ) : filtered.length === 0 ? (
              <TableRow>
                <TableCell colSpan={10} className="py-10 text-center text-sm text-gray-400">
                  검색 결과가 없습니다.
                </TableCell>
              </TableRow>
            ) : (
              filtered.map((order) => (
                <TableRow
                  key={order.id}
                  className={`[&>td]:py-1 ${order.isDeleted ? 'bg-red-50 opacity-60' : `cursor-pointer ${getDeliveryDateRowBg(order.deliveryAt)} hover:brightness-95`}`}
                >
                  <TableCell onClick={(e) => e.stopPropagation()}>
                    <input
                      type="checkbox"
                      checked={selectedIds.has(order.id)}
                      onChange={() => toggleOne(order.id)}
                      className="accent-green-700"
                    />
                  </TableCell>
                  <TableCell>
                    <a
                      href={`/orders/${order.id}/popup`}
                      onClick={(e) => { e.preventDefault(); openOrderWindow(order.id, 'VENDOR') }}
                      className="inline-block text-left font-mono text-xs text-blue-600 hover:underline"
                    >
                      <span className="block">{splitOrderNumber(order.orderNumber)[0]}</span>
                      <span className="block">{splitOrderNumber(order.orderNumber)[1]}</span>
                    </a>
                    {order.isDeleted && (
                      <span className="ml-1.5 rounded bg-red-100 px-1 py-0.5 text-[10px] font-medium text-red-600">삭제</span>
                    )}
                  </TableCell>
                  <TableCell>
                    <div className="flex items-baseline gap-1.5">
                      <span className="text-sm" style={getDeliveryDateTextStyle(order.deliveryAt)}>{order.deliveryAt.split(' ')[0]}</span>
                      {order.deliveryTimeHour && (
                        <span className="text-sm font-medium text-red-500">
                          {String(order.deliveryTimeHour).padStart(2, '0')}:{order.deliveryTimeMinute ?? '00'}
                        </span>
                      )}
                      {order.deliveryTimeType && (
                        <span className="text-xs font-bold text-red-500">
                          {order.deliveryTimeType === '직접입력' ? order.deliveryTimeCustom : order.deliveryTimeType}
                        </span>
                      )}
                    </div>
                    <div className="text-sm text-gray-400">{order.orderedAt}</div>
                  </TableCell>
                  <TableCell className="max-w-[11rem] whitespace-normal">
                    <div className="break-all text-sm">{order.orderingCompanyName || '—'}</div>
                    <div className="break-all text-xs text-gray-500">{order.ordererName || '—'}</div>
                    <div className="break-all text-sm text-gray-400">{order.vendorName || '—'}</div>
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-1 text-sm">
                      <span>{highlightGrade(order.productName)}</span>
                      <ReferencePhotoIcon orderId={order.id} count={order.referencePhotoCount ?? 0} />
                    </div>
                    {order.recipientName && <div className="text-sm text-gray-400">{order.recipientName}</div>}
                  </TableCell>
                  <TableCell className="max-w-[16rem] whitespace-normal">
                    <div className="break-all text-sm">{order.ribbonLeft || '—'}</div>
                    <div className="break-all text-sm text-gray-400">{formatDeliveryShort(order.placeName, order.address)}</div>
                  </TableCell>
                  <TableCell className="text-sm">{order.quantity}</TableCell>
                  <TableCell className="text-sm">{orderTotalOf(order).toLocaleString()}원</TableCell>
                  <TableCell onClick={(e) => e.stopPropagation()}>
                    <div className="flex items-center gap-1">
                      <AcceptOrderBadge
                        status={order.status}
                        variant="admin"
                        onAccept={async () => {
                          await updateOrderStatus(order.id, 'accept')
                          loadOrders(buildServerParams(), page)
                        }}
                      />
                      <AdjustmentRequestBadge pending={order.pendingAdjustment} />
                      {order.isDelayed && (
                        <span className="animate-pulse rounded-full bg-red-100 px-1.5 py-0.5 text-xs font-semibold text-red-600">
                          지연
                        </span>
                      )}
                    </div>
                    {order.completedAt ? (
                      <div className="mt-0.5 space-y-px text-[10px] leading-tight text-gray-400">
                        {order.acceptedAt && <div>승인 {fmtMinute(order.acceptedAt)}</div>}
                        <div>완료 {fmtMinute(order.completedAt)}</div>
                      </div>
                    ) : (
                      order.acceptedAt && (
                        <div className="mt-0.5 text-[10px] text-gray-400">{fmtMinute(order.acceptedAt)}</div>
                      )
                    )}
                  </TableCell>
                  <TableCell>
                    <ClickableMessageBadge
                      status={order.messageStatus}
                      orderId={order.id}
                      photos={order.deliveryPhotos}
                      orderNumber={order.orderNumber}
                      ordererName={order.ordererName}
                      ordererPhone={order.ordererPhone}
                      recipientName={order.recipientName}
                      recipientPhone={order.recipientPhone}
                    />
                    <div className="mt-0.5 text-[10px] text-gray-400">
                      {order.messageSchedule === 'scheduled' && order.scheduledMessageHour
                        ? `예약 ${String(order.scheduledMessageHour).padStart(2, '0')}:${order.scheduledMessageMinute ?? '00'}`
                        : '자동발송'}
                    </div>
                    {canSeeMsgTime && order.messageSentAt && (
                      <div className="mt-0.5 text-[10px] text-blue-500">{order.messageSentAt.slice(0, 16).replace('T', ' ')}</div>
                    )}
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
        {result && (
          <div className="border-t px-4 py-3">
            <Pagination
              page={result.page}
              totalPages={result.totalPages}
              totalElements={result.totalElements}
              size={result.size}
              onPageChange={handlePageChange}
            />
          </div>
        )}
      </div>

      {/* 모바일 카드 */}
      <div className="space-y-3 md:hidden">
        {loading ? (
          <div className="rounded-lg border bg-white py-10 text-center text-sm text-gray-400">
            불러오는 중...
          </div>
        ) : filtered.length === 0 ? (
          <div className="rounded-lg border bg-white py-10 text-center text-sm text-gray-400">
            검색 결과가 없습니다.
          </div>
        ) : (
          filtered.map((order) => (
            <div
              key={order.id}
              className={`rounded-lg border p-4 ${order.isDeleted ? 'bg-red-50 opacity-60' : 'bg-white'}`}
            >
              <button
                type="button"
                className="w-full text-left"
                onClick={() => openPopup(String(order.id))}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <div className="flex items-center gap-1.5">
                      <span className="font-mono text-xs text-blue-600">{order.orderNumber}</span>
                      {order.isDeleted && (
                        <span className="rounded bg-red-100 px-1 py-0.5 text-[10px] font-medium text-red-600">삭제</span>
                      )}
                    </div>
                    <div className="mt-1 truncate text-sm font-medium">{highlightGrade(order.productName)}</div>
                    <div className="mt-0.5 text-xs text-gray-500">
                      {order.ribbonLeft || order.ordererName}{order.recipientName ? ` / ${order.recipientName}` : ''}
                    </div>
                    {order.vendorName && (
                      <div className="mt-0.5 text-xs text-gray-400">수주사 {order.vendorName}</div>
                    )}
                  </div>
                  <div className="flex shrink-0 flex-col items-end gap-1">
                    <div className="flex items-center gap-1">
                      <OrderStatusBadge status={order.status} />
                      <AdjustmentRequestBadge pending={order.pendingAdjustment} />
                      {order.isDelayed && (
                        <span className="animate-pulse rounded-full bg-red-100 px-1.5 py-0.5 text-xs font-semibold text-red-600">
                          지연
                        </span>
                      )}
                    </div>
                    <div onClick={(e) => e.stopPropagation()}>
                      <ClickableMessageBadge
                        status={order.messageStatus}
                        orderId={order.id}
                        photos={order.deliveryPhotos}
                        orderNumber={order.orderNumber}
                        ordererName={order.ordererName}
                        ordererPhone={order.ordererPhone}
                        recipientName={order.recipientName}
                        recipientPhone={order.recipientPhone}
                      />
                    </div>
                    <span className="text-[10px] text-gray-400">
                      {order.messageSchedule === 'scheduled' && order.scheduledMessageHour
                        ? `예약 ${String(order.scheduledMessageHour).padStart(2, '0')}:${order.scheduledMessageMinute ?? '00'}`
                        : '자동발송'}
                    </span>
                    {canSeeMsgTime && order.messageSentAt && (
                      <span className="text-[10px] text-blue-500">{order.messageSentAt.slice(0, 16).replace('T', ' ')}</span>
                    )}
                  </div>
                </div>
                <div className="mt-2 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-gray-400">
                  <span>
                    {order.deliveryAt.split(' ')[0]}
                    {order.deliveryTimeHour && ` ${String(order.deliveryTimeHour).padStart(2, '0')}:${order.deliveryTimeMinute ?? '00'}`}
                    {order.deliveryTimeType && order.deliveryTimeType !== '직접입력' && ` ${order.deliveryTimeType}`}
                    {order.deliveryTimeType === '직접입력' && order.deliveryTimeCustom && ` ${order.deliveryTimeCustom}`}
                  </span>
                  <span className="break-all">{order.placeName}</span>
                  <span>{orderTotalOf(order).toLocaleString()}원 · {order.quantity}개</span>
                  {order.completedAt && <span>완료 {fmtMinute(order.completedAt)}</span>}
                </div>
              </button>
              {!order.isDeleted && (order.status === '발주대기' || order.status === '수주거절' || order.status === '수주완료' || order.status === '배송완료') && (
                <div className="mt-3 border-t pt-3" onClick={(e) => e.stopPropagation()}>
                  {(order.status === '발주대기' || order.status === '수주거절') && (
                    <div className="flex gap-2">
                      <AcceptOrderButton
                        onAccept={async () => {
                          await updateOrderStatus(order.id, 'accept')
                          loadOrders(buildServerParams(), page)
                        }}
                      />
                      {order.status === '발주대기' && (
                        <RejectOrderButton
                          onReject={async () => {
                            await updateOrderStatus(order.id, 'reject')
                            loadOrders(buildServerParams(), page)
                          }}
                        />
                      )}
                    </div>
                  )}
                  {(order.status === '수주완료' || order.status === '배송완료') && (
                    <ReceiptConfirmButton
                      layout="card"
                      showPhotoButton={order.status === '배송완료'}
                      orderId={String(order.id)}
                      orderNumber={order.orderNumber}
                      senderName={order.ribbonLeft}
                      recipientName={order.recipientName}
                      initialHasReceipt={order.hasReceipt}
                      onDeliveryComplete={() => loadOrders(buildServerParams(), page)}
                    />
                  )}
                </div>
              )}
            </div>
          ))
        )}
        {result && (
          <Pagination
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            size={result.size}
            onPageChange={handlePageChange}
          />
        )}
      </div>

      {/* 주문서 팝업 */}
      {popups.map((popup, idx) => (
        <OrderDetailPopup
          key={popup.id}
          orderId={popup.id}
          zIndex={popup.zIndex}
          initialOffset={idx}
          onClose={() => closePopup(popup.id)}
          onFocus={() => focusPopup(popup.id)}
          view="VENDOR"
          onUpdated={() => loadOrders(buildServerParams(), page)}
        />
      ))}
    </div>
  )
}
