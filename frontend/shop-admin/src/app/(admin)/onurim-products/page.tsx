'use client'

import { useCallback, useEffect, useMemo, useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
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
import {
  applyBulkMargin,
  fetchSaleSettings,
  fetchSaleVendors,
  previewBulkMargin,
  refreshSaleSettings,
  updateSaleSetting,
} from '@/lib/api/onurimProductApi'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import type {
  BulkMarginPreview,
  BulkMarginRequest,
  BulkMode,
  SaleSetting,
  SaleSettingPage,
  SaleStatus,
  SyncResult,
  VendorOption,
} from '@/types/onurimProduct'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 50
/** 판매 불가 상품은 판매금액을 넣어도 고객에게 안 보이므로 기본 목록에서 뺀다(#1131). */
const DEFAULT_STATUS: SaleStatus = 'SELLABLE'

const STATUS_OPTIONS: { value: SaleStatus; label: string }[] = [
  { value: 'ALL', label: '전체 상태' },
  { value: 'SELLABLE', label: '판매 가능' },
  { value: 'UNSELLABLE', label: '판매 불가' },
  { value: 'NO_SALE_PRICE', label: '판매금액 없음' },
  { value: 'REVERSE_MARGIN', label: '역마진' },
  { value: 'DISPLAYED', label: '노출 중' },
]

interface Draft {
  salePrice: string
  displayYn: boolean
}

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

function toDraft(s: SaleSetting): Draft {
  return { salePrice: s.salePrice === null ? '' : String(s.salePrice), displayYn: s.displayYn }
}

function parsePrice(text: string): number | null | undefined {
  const trimmed = text.trim()
  if (trimmed === '') return null
  if (!/^\d+$/.test(trimmed)) return undefined
  const n = Number(trimmed)
  return n > 0 && n <= 1_000_000_000 ? n : undefined
}

function marginText(onurimPrice: number, salePrice: number | null): string {
  if (salePrice === null) return '-'
  const diff = salePrice - onurimPrice
  const rate = onurimPrice > 0 ? ` (${((diff / onurimPrice) * 100).toFixed(1)}%)` : ''
  return `${diff > 0 ? '+' : ''}${diff.toLocaleString('ko-KR')}원${rate}`
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

export default function OnurimProductsPage() {
  const { session } = useSession()

  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandsError, setBrandsError] = useState(false)
  const [brandId, setBrandId] = useState<number | null>(null)

  const [vendors, setVendors] = useState<VendorOption[]>([])
  const [vendorFilter, setVendorFilter] = useState('')
  const [status, setStatus] = useState<SaleStatus>(DEFAULT_STATUS)
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)
  /** 목록 다시 읽기: 검색·필터를 같은 값으로 다시 눌러도 목록을 비운 채 두지 않는다 */
  const [listKey, setListKey] = useState(0)

  const [data, setData] = useState<SaleSettingPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const [drafts, setDrafts] = useState<Record<number, Draft>>({})
  const [rowError, setRowError] = useState<Record<number, string>>({})
  const [savingId, setSavingId] = useState<number | null>(null)
  const [selected, setSelected] = useState<Set<number>>(new Set())

  const [refreshing, setRefreshing] = useState(false)
  const [refreshResult, setRefreshResult] = useState<SyncResult | null>(null)
  const [actionError, setActionError] = useState('')

  const [bulkOpen, setBulkOpen] = useState(false)
  const [bulkTarget, setBulkTarget] = useState<'selected' | 'vendor'>('selected')
  const [bulkMode, setBulkMode] = useState<BulkMode>('PERCENT')
  const [bulkValue, setBulkValue] = useState('')
  const [bulkOverwrite, setBulkOverwrite] = useState(false)
  const [bulkPreview, setBulkPreview] = useState<BulkMarginPreview | null>(null)
  const [bulkBusy, setBulkBusy] = useState(false)
  const [bulkMessage, setBulkMessage] = useState('')

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchBrands()
      .then((result) => {
        if (cancelled) return
        setBrands(result)
        setBrandId((current) => current ?? result[0]?.id ?? null)
      })
      .catch(() => { if (!cancelled) setBrandsError(true) })
    return () => { cancelled = true }
  }, [session])

  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchSaleVendors(brandId)
      .then((result) => { if (!cancelled) setVendors(result) })
      .catch(() => { if (!cancelled) setVendors([]) })
    return () => { cancelled = true }
  }, [brandId, reloadKey])

  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchSaleSettings(brandId, {
      vendorCompanyId: vendorFilter ? Number(vendorFilter) : undefined,
      status,
      keyword,
      page,
      size: PAGE_SIZE,
    })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setLoadError('')
        setDrafts({})
        setRowError({})
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '목록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, vendorFilter, status, keyword, page, reloadKey, listKey])

  const resetView = useCallback(() => {
    setData(null)
    // 조건이 그대로여도 목록을 다시 읽는다(#1204)
    setListKey((k) => k + 1)
    setLoadError('')
    setSelected(new Set())
    setBulkPreview(null)
    setBulkMessage('')
    setActionError('')
  }, [])

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setVendorFilter('')
    setVendors([])
    setStatus(DEFAULT_STATUS)
    setKeywordInput('')
    setKeyword('')
    setPage(0)
    setRefreshResult(null)
    resetView()
  }

  function changeFilter(update: () => void) {
    update()
    setPage(0)
    resetView()
  }

  function submitKeyword() {
    changeFilter(() => setKeyword(keywordInput))
  }

  function draftOf(s: SaleSetting): Draft {
    return drafts[s.id] ?? toDraft(s)
  }

  function setDraft(s: SaleSetting, patch: Partial<Draft>) {
    setDrafts((prev) => ({ ...prev, [s.id]: { ...(prev[s.id] ?? toDraft(s)), ...patch } }))
    setRowError((prev) => ({ ...prev, [s.id]: '' }))
  }

  function isDirty(s: SaleSetting): boolean {
    const d = drafts[s.id]
    if (!d) return false
    const base = toDraft(s)
    return d.salePrice !== base.salePrice || d.displayYn !== base.displayYn
  }

  async function saveRow(s: SaleSetting) {
    if (brandId === null || savingId !== null) return
    const d = draftOf(s)
    const price = parsePrice(d.salePrice)
    if (price === undefined) {
      setRowError((prev) => ({ ...prev, [s.id]: '판매금액은 1원 이상 숫자로 입력하세요.' }))
      return
    }
    if (d.displayYn && price === null) {
      setRowError((prev) => ({ ...prev, [s.id]: '판매금액을 입력해야 노출할 수 있습니다.' }))
      return
    }
    setSavingId(s.id)
    try {
      const saved = await updateSaleSetting(brandId, s.id, price, d.displayYn)
      setData((prev) => prev && { ...prev, items: prev.items.map((it) => (it.id === saved.id ? saved : it)) })
      setDrafts((prev) => Object.fromEntries(Object.entries(prev).filter(([key]) => Number(key) !== s.id)))
      setRowError((prev) => ({ ...prev, [s.id]: '' }))
    } catch (e) {
      setRowError((prev) => ({ ...prev, [s.id]: errorMessage(e, '저장하지 못했습니다.') }))
    } finally {
      setSavingId(null)
    }
  }

  async function handleRefresh() {
    if (brandId === null || refreshing) return
    setRefreshing(true)
    setActionError('')
    setRefreshResult(null)
    try {
      setRefreshResult(await refreshSaleSettings(brandId))
      setReloadKey((k) => k + 1)
    } catch (e) {
      setActionError(errorMessage(e, '새로고침하지 못했습니다.'))
    } finally {
      setRefreshing(false)
    }
  }

  function toggleSelected(id: number) {
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
    setBulkPreview(null)
  }

  const items = data?.items ?? []
  const allSelected = items.length > 0 && items.every((i) => selected.has(i.id))

  function toggleAll() {
    setSelected(allSelected ? new Set() : new Set(items.map((i) => i.id)))
    setBulkPreview(null)
  }

  const bulkRequest = useMemo((): BulkMarginRequest | string => {
    const value = Number(bulkValue)
    if (!bulkValue.trim() || !Number.isFinite(value) || value <= 0) return '마진 값을 0보다 크게 입력하세요.'
    if (bulkMode === 'PERCENT' && value > 1000) return '퍼센트는 1000 이하로 입력하세요.'
    if (bulkTarget === 'vendor') {
      if (!vendorFilter) return '수주사 전체에 적용하려면 위에서 수주사를 먼저 선택하세요.'
      return { vendorCompanyId: Number(vendorFilter), mode: bulkMode, value, overwriteExisting: bulkOverwrite }
    }
    if (selected.size === 0) return '표에서 상품을 선택하세요.'
    return { saleSettingIds: [...selected], mode: bulkMode, value, overwriteExisting: bulkOverwrite }
  }, [bulkMode, bulkOverwrite, bulkTarget, bulkValue, selected, vendorFilter])

  async function handleBulkPreview() {
    if (brandId === null || bulkBusy) return
    if (typeof bulkRequest === 'string') {
      setBulkMessage(bulkRequest)
      return
    }
    setBulkBusy(true)
    setBulkMessage('')
    try {
      setBulkPreview(await previewBulkMargin(brandId, bulkRequest))
    } catch (e) {
      setBulkPreview(null)
      setBulkMessage(errorMessage(e, '미리보기를 불러오지 못했습니다.'))
    } finally {
      setBulkBusy(false)
    }
  }

  async function handleBulkApply() {
    if (brandId === null || bulkBusy || !bulkPreview || typeof bulkRequest === 'string') return
    if (!window.confirm(`${bulkPreview.targetCount}개 상품의 판매금액을 변경할까요?`)) return
    setBulkBusy(true)
    setBulkMessage('')
    try {
      const { updatedCount } = await applyBulkMargin(brandId, bulkRequest)
      setBulkMessage(`${updatedCount}개 상품의 판매금액을 변경했습니다.`)
      setBulkPreview(null)
      setSelected(new Set())
      setReloadKey((k) => k + 1)
    } catch (e) {
      setBulkMessage(errorMessage(e, '적용하지 못했습니다.'))
    } finally {
      setBulkBusy(false)
    }
  }

  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">온우림 상품 관리</h1>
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
              <p className="text-xs text-gray-500">
                온우림 수주사 상품에 이 브랜드의 판매금액을 설정합니다. 판매금액이 있고 노출을 켠 판매 가능 상품만 고객에게 보입니다.
              </p>
              <div className="flex flex-wrap items-center gap-2">
                <select
                  aria-label="수주사 필터"
                  className={SELECT_CLASS}
                  value={vendorFilter}
                  onChange={(e) => changeFilter(() => setVendorFilter(e.target.value))}
                >
                  <option value="">전체 수주사</option>
                  {vendors.map((v) => (
                    <option key={v.companyId} value={v.companyId}>{v.name ?? `#${v.companyId}`}</option>
                  ))}
                </select>
                <select
                  aria-label="상태 필터"
                  className={SELECT_CLASS}
                  value={status}
                  onChange={(e) => changeFilter(() => setStatus(e.target.value as SaleStatus))}
                >
                  {STATUS_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>{o.label}</option>
                  ))}
                </select>
                <Input
                  className="min-w-40 flex-1 sm:max-w-64"
                  placeholder="상품명 검색"
                  aria-label="상품명 검색"
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && submitKeyword()}
                />
                <Button size="sm" variant="outline" onClick={submitKeyword}>검색</Button>
                <div className="ml-auto flex items-center gap-2">
                  <Button size="sm" variant="outline" onClick={() => setBulkOpen((v) => !v)}>
                    일괄 마진 설정
                  </Button>
                  <Button
                    size="sm"
                    className="bg-green-700 hover:bg-green-800"
                    disabled={refreshing}
                    onClick={handleRefresh}
                  >
                    {refreshing ? '가져오는 중...' : '온우림에서 새로고침'}
                  </Button>
                </div>
              </div>
              {actionError && <p className="text-xs text-red-500">{actionError}</p>}
              {refreshResult && (
                <p className="text-xs text-green-700">
                  새 상품 {refreshResult.created}건 · 변경 {refreshResult.updated}건 · 판매 불가 전환 {refreshResult.becameUnsellable}건
                  · 판매 복구 {refreshResult.restored}건 · 역마진 {refreshResult.reverseMargin}건
                </p>
              )}
            </CardContent>
          </Card>

          {bulkOpen && (
            <Card>
              <CardContent className="space-y-3">
                <p className="text-sm font-medium">일괄 마진 설정</p>
                <div className="flex flex-wrap items-center gap-3 text-sm">
                  <label className="flex items-center gap-1">
                    <input
                      type="radio"
                      checked={bulkTarget === 'selected'}
                      onChange={() => { setBulkTarget('selected'); setBulkPreview(null) }}
                    />
                    선택한 상품 ({selected.size}개)
                  </label>
                  <label className="flex items-center gap-1">
                    <input
                      type="radio"
                      checked={bulkTarget === 'vendor'}
                      onChange={() => { setBulkTarget('vendor'); setBulkPreview(null) }}
                    />
                    선택한 수주사 전체{vendorFilter ? ` (${vendors.find((v) => String(v.companyId) === vendorFilter)?.name ?? ''})` : ''}
                  </label>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <select
                    aria-label="마진 방식"
                    className={SELECT_CLASS}
                    value={bulkMode}
                    onChange={(e) => { setBulkMode(e.target.value as BulkMode); setBulkPreview(null) }}
                  >
                    <option value="PERCENT">퍼센트(%) · 100원 단위 올림</option>
                    <option value="FIXED">정액(원)</option>
                  </select>
                  <Input
                    className="w-28"
                    inputMode="decimal"
                    aria-label="마진 값"
                    placeholder={bulkMode === 'PERCENT' ? '예: 20' : '예: 5000'}
                    value={bulkValue}
                    onChange={(e) => { setBulkValue(e.target.value); setBulkPreview(null) }}
                  />
                  <label className="flex items-center gap-1 text-sm">
                    <input
                      type="checkbox"
                      checked={bulkOverwrite}
                      onChange={(e) => { setBulkOverwrite(e.target.checked); setBulkPreview(null) }}
                    />
                    이미 판매금액이 있는 상품도 덮어쓰기
                  </label>
                  <Button size="sm" variant="outline" disabled={bulkBusy} onClick={handleBulkPreview}>
                    미리보기
                  </Button>
                  <Button
                    size="sm"
                    className="bg-green-700 hover:bg-green-800"
                    disabled={bulkBusy || !bulkPreview || bulkPreview.targetCount === 0}
                    onClick={handleBulkApply}
                  >
                    적용
                  </Button>
                </div>
                {bulkMessage && <p className="text-xs text-gray-600">{bulkMessage}</p>}
                {bulkPreview && (
                  <div className="space-y-2">
                    <p className="text-xs text-gray-600">
                      변경 대상 {bulkPreview.targetCount}개 · 제외 {bulkPreview.skippedCount}개
                      (삭제된 상품, 덮어쓰기 꺼짐 시 판매금액이 있는 상품)
                    </p>
                    {bulkPreview.items.length > 0 && (
                      <div className="max-h-56 overflow-auto rounded-md border border-gray-100">
                        <Table>
                          <TableHeader>
                            <TableRow>
                              <TableHead>상품</TableHead>
                              <TableHead className="text-right">온우림 금액</TableHead>
                              <TableHead className="text-right">현재 판매금액</TableHead>
                              <TableHead className="text-right">변경 후</TableHead>
                            </TableRow>
                          </TableHeader>
                          <TableBody>
                            {bulkPreview.items.map((i) => (
                              <TableRow key={i.id}>
                                <TableCell>{i.name}</TableCell>
                                <TableCell className="text-right">{won(i.onurimPrice)}</TableCell>
                                <TableCell className="text-right">
                                  {i.currentSalePrice === null ? '-' : won(i.currentSalePrice)}
                                </TableCell>
                                <TableCell className="text-right font-medium">{won(i.newSalePrice)}</TableCell>
                              </TableRow>
                            ))}
                          </TableBody>
                        </Table>
                      </div>
                    )}
                  </div>
                )}
              </CardContent>
            </Card>
          )}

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
                  {data.total === 0 && !keyword && !vendorFilter && status === 'ALL'
                    ? "상품이 없습니다. '온우림에서 새로고침'으로 온우림 상품을 가져오세요."
                    : data.total === 0 && !keyword && !vendorFilter && status === DEFAULT_STATUS
                      ? "판매 가능한 상품이 없습니다. '전체 상태'로 바꾸거나 '온우림에서 새로고침'으로 온우림 상품을 가져오세요."
                      : '조건에 맞는 상품이 없습니다.'}
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead className="w-8">
                          <input type="checkbox" aria-label="전체 선택" checked={allSelected} onChange={toggleAll} />
                        </TableHead>
                        <TableHead>수주사</TableHead>
                        <TableHead>상품</TableHead>
                        <TableHead className="text-right">온우림 금액</TableHead>
                        <TableHead>판매금액</TableHead>
                        <TableHead className="text-right">마진</TableHead>
                        <TableHead>노출</TableHead>
                        <TableHead>상태</TableHead>
                        <TableHead className="text-right">동작</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {items.map((s) => {
                        const d = draftOf(s)
                        const dirty = isDirty(s)
                        const parsed = parsePrice(d.salePrice)
                        return (
                          <TableRow key={s.id} className={s.sellable ? '' : 'bg-gray-50 text-gray-500'}>
                            <TableCell>
                              <input
                                type="checkbox"
                                aria-label={`${s.name} 선택`}
                                checked={selected.has(s.id)}
                                onChange={() => toggleSelected(s.id)}
                              />
                            </TableCell>
                            <TableCell className="whitespace-nowrap">{s.vendorName ?? `#${s.vendorCompanyId}`}</TableCell>
                            <TableCell>
                              <div className="font-medium">{s.name}</div>
                              {s.category && <div className="text-xs text-gray-400">{s.category}</div>}
                            </TableCell>
                            <TableCell className="whitespace-nowrap text-right">{won(s.onurimPrice)}</TableCell>
                            <TableCell>
                              <Input
                                className="w-28"
                                inputMode="numeric"
                                aria-label={`${s.name} 판매금액`}
                                placeholder="미설정"
                                value={d.salePrice}
                                disabled={savingId === s.id}
                                onChange={(e) => setDraft(s, { salePrice: e.target.value })}
                                onKeyDown={(e) => e.key === 'Enter' && saveRow(s)}
                              />
                            </TableCell>
                            <TableCell className={`whitespace-nowrap text-right text-xs ${
                              typeof parsed === 'number' && parsed <= s.onurimPrice ? 'text-red-500' : ''
                            }`}>
                              {marginText(s.onurimPrice, typeof parsed === 'number' ? parsed : null)}
                            </TableCell>
                            <TableCell>
                              <input
                                type="checkbox"
                                aria-label={`${s.name} 노출`}
                                checked={d.displayYn}
                                disabled={savingId === s.id || (parsed === null && !d.displayYn)}
                                onChange={(e) => setDraft(s, { displayYn: e.target.checked })}
                              />
                            </TableCell>
                            <TableCell>
                              <div className="flex flex-wrap gap-1">
                                {!s.sellable && <Badge variant="destructive">판매불가</Badge>}
                                {s.onurimDeleted && <Badge variant="outline">삭제됨</Badge>}
                                {!s.onurimDeleted && !s.onurimEnabled && <Badge variant="outline">상품 비활성</Badge>}
                                {!s.onurimDeleted && s.onurimEnabled && !s.vendorAvailable && <Badge variant="outline">수주사 중단</Badge>}
                                {s.noSalePrice && <Badge variant="secondary">판매금액 없음</Badge>}
                                {s.reverseMargin && <Badge variant="destructive">역마진</Badge>}
                              </div>
                            </TableCell>
                            <TableCell className="whitespace-nowrap text-right">
                              {dirty && (
                                <Button size="sm" disabled={savingId !== null} onClick={() => saveRow(s)}>
                                  {savingId === s.id ? '저장 중' : '저장'}
                                </Button>
                              )}
                              {rowError[s.id] && <p className="mt-1 text-xs text-red-500">{rowError[s.id]}</p>}
                            </TableCell>
                          </TableRow>
                        )
                      })}
                    </TableBody>
                  </Table>
                </div>
              )}

              {data && data.total > 0 && (
                <div className="mt-3 flex items-center justify-between text-xs text-gray-500">
                  <span>총 {data.total.toLocaleString('ko-KR')}개</span>
                  <div className="flex items-center gap-2">
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={page === 0}
                      onClick={() => { setPage((p) => p - 1); resetView() }}
                    >
                      이전
                    </Button>
                    <span>{page + 1} / {totalPages}</span>
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={page + 1 >= totalPages}
                      onClick={() => { setPage((p) => p + 1); resetView() }}
                    >
                      다음
                    </Button>
                  </div>
                </div>
              )}
            </CardContent>
          </Card>
        </>
      )}
    </div>
  )
}
