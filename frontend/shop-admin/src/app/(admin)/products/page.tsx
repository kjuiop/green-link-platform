'use client'

import { Suspense, useEffect, useState } from 'react'
import { useSearchParams } from 'next/navigation'
import { OwnProductDialog } from '@/components/products/OwnProductDialog'
import { ProductPhoto } from '@/components/products/ProductPhoto'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { fetchBrands } from '@/lib/api/brandApi'
import { fetchOwnProducts, setOwnProductActive } from '@/lib/api/ownProductApi'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import {
  OWN_PRODUCT_CATEGORIES,
  PRICE_BANDS,
  type OwnProduct,
  type OwnProductCategory,
  type OwnProductPage,
  type OwnProductQuery,
} from '@/types/ownProduct'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 50

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

export default function ProductsPage() {
  return (
    <Suspense>
      <ProductsView />
    </Suspense>
  )
}

/** 자체 상품 관리(#1099) — 브랜드가 직접 만들어 파는 상품. 주문 접수 팝업에서 골라 쓴다 */
function ProductsView() {
  const { session } = useSession()
  const searchParams = useSearchParams()

  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandsError, setBrandsError] = useState(false)
  const [brandId, setBrandId] = useState<number | null>(null)

  const [category, setCategory] = useState<OwnProductQuery['category']>('ALL')
  const [priceBand, setPriceBand] = useState<number | null>(null)
  const [active, setActive] = useState<OwnProductQuery['active']>('ALL')
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)
  /** 목록 다시 읽기: 검색·필터를 같은 값으로 다시 눌러도 목록을 비운 채 두지 않는다 */
  const [listKey, setListKey] = useState(0)

  const [data, setData] = useState<OwnProductPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)
  const [actionError, setActionError] = useState('')
  const [busyId, setBusyId] = useState<number | null>(null)

  /** 등록·수정 팝업: 'create' 등록, 상품이면 그 상품 수정. 열 때마다 key 로 새로 마운트 */
  const [dialog, setDialog] = useState<null | 'create' | OwnProduct>(null)
  const [dialogKey, setDialogKey] = useState(0)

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
    fetchOwnProducts(brandId, { category, priceBand, active, keyword, page, size: PAGE_SIZE })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setLoadError('')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '상품 목록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, category, priceBand, active, keyword, page, reloadKey, listKey])

  function resetView() {
    setData(null)
    // 조건이 그대로여도 목록을 다시 읽는다(#1204)
    setListKey((k) => k + 1)
    setLoadError('')
    setActionError('')
  }

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setCategory('ALL')
    setPriceBand(null)
    setActive('ALL')
    setKeywordInput('')
    setKeyword('')
    setPage(0)
    resetView()
  }

  function changeFilter(apply: () => void) {
    apply()
    setPage(0)
    resetView()
  }

  function submitKeyword() {
    changeFilter(() => setKeyword(keywordInput))
  }

  function movePage(delta: number) {
    setPage((p) => p + delta)
    resetView()
  }

  function openDialog(target: 'create' | OwnProduct) {
    setDialogKey((k) => k + 1)
    setDialog(target)
  }

  function onSaved() {
    setDialog(null)
    setReloadKey((k) => k + 1)
  }

  async function toggleActive(p: OwnProduct) {
    if (brandId === null || busyId !== null) return
    if (p.active && !window.confirm(`'${p.name}' 을(를) 사용 중지할까요?\n주문 접수 팝업에 더 이상 나오지 않아요. 지난 주문은 그대로예요.`)) return
    setBusyId(p.id)
    setActionError('')
    try {
      await setOwnProductActive(brandId, p.id, !p.active)
      setReloadKey((k) => k + 1)
    } catch (e) {
      setActionError(errorMessage(e, '사용 여부를 바꾸지 못했습니다.'))
    } finally {
      setBusyId(null)
    }
  }

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1
  const filtered = category !== 'ALL' || priceBand !== null || active !== 'ALL' || keyword !== ''

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">상품 관리</h1>
        {brands && brands.length > 0 && (
          <div className="flex items-center gap-2">
            <Button size="sm" onClick={() => openDialog('create')} disabled={brandId === null}>상품 등록</Button>
            <select aria-label="브랜드 선택" className={SELECT_CLASS} value={brandId ?? ''}
              onChange={(e) => changeBrand(e.target.value)}>
              {brands.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </select>
          </div>
        )}
      </div>

      {brandsError ? (
        <p className="py-8 text-center text-sm text-red-500">브랜드 목록을 불러오지 못했습니다.</p>
      ) : brands === null ? (
        <Skeleton className="h-24 w-full" />
      ) : brands.length === 0 ? (
        <Card>
          <CardContent>
            <p className="py-8 text-center text-sm text-gray-400">브랜드가 없습니다. 브랜드 관리에서 브랜드를 먼저 만드세요.</p>
          </CardContent>
        </Card>
      ) : (
        <>
          <Card>
            <CardContent className="space-y-3">
              <div className="flex flex-wrap items-center gap-2">
                <select aria-label="카테고리 필터" className={SELECT_CLASS} value={category}
                  onChange={(e) => changeFilter(() => setCategory(e.target.value as OwnProductCategory | 'ALL'))}>
                  <option value="ALL">전체 카테고리</option>
                  {OWN_PRODUCT_CATEGORIES.map((c) => <option key={c.value} value={c.value}>{c.label}</option>)}
                </select>
                <select aria-label="가격대 필터" className={SELECT_CLASS} value={priceBand ?? ''}
                  onChange={(e) => changeFilter(() => setPriceBand(e.target.value === '' ? null : Number(e.target.value)))}>
                  <option value="">전체 가격대</option>
                  {PRICE_BANDS.map((b) => <option key={b.value} value={b.value}>{b.label}</option>)}
                </select>
                <select aria-label="사용 여부 필터" className={SELECT_CLASS} value={active}
                  onChange={(e) => changeFilter(() => setActive(e.target.value as OwnProductQuery['active']))}>
                  <option value="ALL">전체 상태</option>
                  <option value="ACTIVE">사용 중</option>
                  <option value="INACTIVE">중지</option>
                </select>
                <Input className="min-w-40 flex-1 sm:max-w-72" placeholder="상품명·코드·규격 검색" aria-label="상품 검색"
                  value={keywordInput} onChange={(e) => setKeywordInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && submitKeyword()} />
                <Button size="sm" variant="outline" onClick={submitKeyword}>검색</Button>
                <Button size="sm" variant="outline" className="ml-auto"
                  onClick={() => { resetView(); setReloadKey((k) => k + 1) }}>새로고침</Button>
              </div>
              <p className="text-xs text-gray-400">
                온우림 상품과 따로, 브랜드가 직접 만들어 파는 상품이에요. 주문 접수 팝업에서 &quot;자체&quot; 표시로 골라 쓸 수 있고, 중지하면 팝업에 나오지 않아요.
              </p>
            </CardContent>
          </Card>

          <Card>
            <CardContent>
              {actionError && <p className="mb-2 text-sm text-red-600">{actionError}</p>}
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
                  {filtered ? '조건에 맞는 상품이 없습니다.' : '아직 자체 상품이 없습니다. [상품 등록]으로 추가하세요.'}
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead className="w-12">사진</TableHead>
                        <TableHead>코드</TableHead>
                        <TableHead>상품명</TableHead>
                        <TableHead>카테고리</TableHead>
                        <TableHead>규격</TableHead>
                        <TableHead className="text-right">판매가</TableHead>
                        <TableHead className="text-right">원가</TableHead>
                        <TableHead>적립</TableHead>
                        <TableHead>상태</TableHead>
                        <TableHead>수정</TableHead>
                        <TableHead />
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {items.map((p) => (
                        <TableRow key={p.id} className={p.active ? '' : 'text-gray-400'}>
                          <TableCell>
                            <ProductPhoto url={p.photoUrl} alt={`${p.name} 사진`} className={`size-10 ${p.active ? '' : 'opacity-50'}`} />
                          </TableCell>
                          <TableCell className="whitespace-nowrap text-gray-500">{p.code ?? '-'}</TableCell>
                          <TableCell className="font-medium">
                            {p.name}
                            {p.memo && <p className="max-w-64 truncate text-xs font-normal text-gray-400">{p.memo}</p>}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">{p.categoryLabel}</TableCell>
                          <TableCell className="whitespace-nowrap">{p.spec ?? '-'}</TableCell>
                          <TableCell className="whitespace-nowrap text-right">{won(p.salePrice)}</TableCell>
                          <TableCell className="whitespace-nowrap text-right">{p.cost === null ? '-' : won(p.cost)}</TableCell>
                          <TableCell className={`whitespace-nowrap text-xs ${p.pointPolicy === 'CUSTOMER_RATE' ? 'text-gray-500' : ''}`}>
                            {p.pointPolicy === 'EXCLUDED'
                              ? '적립 제외(0%)'
                              : p.pointPolicy === 'PRODUCT_RATE'
                                ? `${p.pointRate ?? 0}%`
                                : '고객률 적용'}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">
                            <span className={`inline-block rounded-full px-2 py-0.5 text-xs font-medium ${
                              p.active ? 'bg-emerald-100 text-emerald-700' : 'bg-gray-100 text-gray-500'}`}>
                              {p.active ? '사용 중' : '중지'}
                            </span>
                          </TableCell>
                          <TableCell className="whitespace-nowrap text-xs text-gray-500">
                            {p.updatedAt.replace('T', ' ').slice(0, 16)}{p.updatedByName ? ` · ${p.updatedByName}` : ''}
                          </TableCell>
                          <TableCell className="whitespace-nowrap text-right">
                            <Button size="sm" variant="outline" onClick={() => openDialog(p)}>수정</Button>
                            <Button size="sm" variant="outline" className="ml-1" disabled={busyId === p.id}
                              onClick={() => toggleActive(p)}>
                              {p.active ? '중지' : '다시 사용'}
                            </Button>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              )}

              {data && data.total > 0 && (
                <div className="mt-3 flex items-center justify-between text-xs text-gray-500">
                  <span>총 {data.total.toLocaleString('ko-KR')}개</span>
                  <div className="flex items-center gap-2">
                    <Button size="sm" variant="outline" disabled={page === 0} onClick={() => movePage(-1)}>이전</Button>
                    <span>{page + 1} / {totalPages}</span>
                    <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => movePage(1)}>다음</Button>
                  </div>
                </div>
              )}
            </CardContent>
          </Card>
        </>
      )}

      {dialog !== null && brandId !== null && (
        <OwnProductDialog key={dialogKey} brandId={brandId} product={dialog === 'create' ? null : dialog}
          onClose={() => setDialog(null)} onSaved={onSaved} onPhotoChanged={() => setReloadKey((k) => k + 1)} />
      )}
    </div>
  )
}
