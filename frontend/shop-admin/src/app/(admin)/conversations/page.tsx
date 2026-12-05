'use client'

import { Suspense, useEffect, useState } from 'react'
import Link from 'next/link'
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
import { fetchConversation, fetchConversations } from '@/lib/api/conversationApi'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import {
  isProblemLine,
  KIND_LABEL,
  STAGE_LABEL,
  type Conversation,
  type ConversationLine,
  type ConversationPage,
} from '@/types/conversation'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 20

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(0, 16)
}

function time(value: string): string {
  return value.replace('T', ' ').slice(11, 19)
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

function prettyDetail(detail: string): string {
  try {
    return JSON.stringify(JSON.parse(detail), null, 2)
  } catch {
    return detail
  }
}

export default function ConversationsPage() {
  return (
    <Suspense>
      <ConversationsView />
    </Suspense>
  )
}

/** 상담 기록 — wreath 고객 대화. ?brandId=&customerId= 로 고객 관리에서 들어올 수 있다 */
function ConversationsView() {
  const { session } = useSession()
  const searchParams = useSearchParams()

  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandsError, setBrandsError] = useState(false)
  const [brandId, setBrandId] = useState<number | null>(null)

  const [customerId, setCustomerId] = useState<number | null>(() => {
    const v = Number(searchParams.get('customerId'))
    return Number.isInteger(v) && v > 0 ? v : null
  })
  const customerName = searchParams.get('customerName')
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [problemsOnly, setProblemsOnly] = useState(false)
  const [page, setPage] = useState(0)

  const [data, setData] = useState<ConversationPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [detail, setDetail] = useState<Conversation | null>(null)
  const [detailError, setDetailError] = useState('')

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
    fetchConversations(brandId, { keyword, customerId, problemsOnly, page, size: PAGE_SIZE })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setLoadError('')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '상담 기록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, keyword, customerId, problemsOnly, page, reloadKey])

  useEffect(() => {
    if (brandId === null || selectedId === null) return
    let cancelled = false
    fetchConversation(brandId, selectedId)
      .then((result) => { if (!cancelled) setDetail(result) })
      .catch((e) => { if (!cancelled) setDetailError(errorMessage(e, '대화를 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, selectedId])

  function resetView() {
    setData(null)
    setLoadError('')
  }

  function openDetail(id: string) {
    setDetail(null)
    setDetailError('')
    setSelectedId(id)
  }

  function closeDetail() {
    setSelectedId(null)
    setDetail(null)
    setDetailError('')
  }

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setCustomerId(null)
    setKeywordInput('')
    setKeyword('')
    setProblemsOnly(false)
    setPage(0)
    closeDetail()
    resetView()
  }

  function submitKeyword() {
    setKeyword(keywordInput)
    setPage(0)
    resetView()
  }

  function toggleProblems() {
    setProblemsOnly((v) => !v)
    setPage(0)
    resetView()
  }

  function clearCustomer() {
    setCustomerId(null)
    setPage(0)
    resetView()
  }

  function movePage(delta: number) {
    setPage((p) => p + delta)
    resetView()
  }

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1
  const filtered = Boolean(keyword) || problemsOnly || customerId !== null

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">상담 기록</h1>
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
                <Input
                  className="min-w-40 flex-1 sm:max-w-72"
                  placeholder="대화 내용·주문번호 검색"
                  aria-label="상담 기록 검색"
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && submitKeyword()}
                />
                <Button size="sm" variant="outline" onClick={submitKeyword}>검색</Button>
                <label className="flex items-center gap-1.5 text-sm text-gray-700">
                  <input type="checkbox" checked={problemsOnly} onChange={toggleProblems} />
                  읽기 실패·오류만
                </label>
                <Button
                  size="sm"
                  variant="outline"
                  className="ml-auto"
                  onClick={() => { resetView(); setReloadKey((k) => k + 1) }}
                >
                  새로고침
                </Button>
              </div>
              {customerId !== null && (
                <p className="flex items-center gap-2 text-sm">
                  <span className="rounded-full bg-green-50 px-2 py-0.5 text-green-700">
                    {customerName ? `${customerName} 고객` : '선택한 고객'}의 주문과 연결된 대화만
                  </span>
                  <button type="button" className="text-xs text-gray-500 underline" onClick={clearCustomer}>
                    전체 보기
                  </button>
                </p>
              )}
              <p className="text-xs text-gray-400">
                AI flower 고객이 부고·청첩을 붙여넣고 주문하기까지 나눈 대화예요. 주문과 연결된 대화에는 주문번호가 보여요.
              </p>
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
                  {filtered ? '조건에 맞는 대화가 없습니다.' : '아직 상담 기록이 없습니다.'}
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>마지막 대화</TableHead>
                        <TableHead>첫 문장</TableHead>
                        <TableHead className="text-right">줄 수</TableHead>
                        <TableHead>주문</TableHead>
                        <TableHead>상태</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {items.map((c) => (
                        <TableRow
                          key={c.conversationId}
                          className="cursor-pointer hover:bg-gray-50"
                          tabIndex={0}
                          onClick={() => openDetail(c.conversationId)}
                          onKeyDown={(e) => e.key === 'Enter' && openDetail(c.conversationId)}
                        >
                          <TableCell className="whitespace-nowrap">{dateTime(c.lastAt)}</TableCell>
                          <TableCell className="max-w-72 truncate">{c.preview ?? <span className="text-gray-400">(고객 메시지 없음)</span>}</TableCell>
                          <TableCell className="whitespace-nowrap text-right">{c.lineCount}</TableCell>
                          <TableCell className="whitespace-nowrap">{c.orderNo ?? '-'}</TableCell>
                          <TableCell>
                            {c.problemCount > 0 ? (
                              <span className="inline-block whitespace-nowrap rounded-full bg-red-100 px-2 py-0.5 text-xs font-medium text-red-700">
                                실패 {c.problemCount}
                              </span>
                            ) : c.orderNo ? (
                              <span className="inline-block whitespace-nowrap rounded-full bg-green-100 px-2 py-0.5 text-xs font-medium text-green-700">
                                주문
                              </span>
                            ) : (
                              <span className="text-xs text-gray-400">-</span>
                            )}
                          </TableCell>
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
            <SheetTitle>대화 내용</SheetTitle>
          </SheetHeader>
          <div className="px-4 pb-6">
            {detailError ? (
              <p className="py-8 text-center text-sm text-red-500">{detailError}</p>
            ) : detail === null ? (
              <div className="space-y-2">
                <Skeleton className="h-10 w-2/3" />
                <Skeleton className="ml-auto h-10 w-2/3" />
                <Skeleton className="h-10 w-2/3" />
              </div>
            ) : (
              <div className="space-y-3">
                <p className="text-xs text-gray-400">
                  {dateTime(detail.lines[0].createdAt)} 시작 · {detail.lines.length}줄
                </p>
                {detail.lines.map((line, i) => (
                  <Line
                    key={line.id}
                    line={line}
                    brandId={brandId}
                    showStage={i === 0 || detail.lines[i - 1].stage !== line.stage}
                  />
                ))}
              </div>
            )}
          </div>
        </SheetContent>
      </Sheet>
    </div>
  )
}

function Line({ line, brandId, showStage }: { line: ConversationLine; brandId: number | null; showStage: boolean }) {
  const [open, setOpen] = useState(false)
  const problem = isProblemLine(line)
  const stage = showStage ? (
    <p className="pt-2 text-center text-[11px] font-medium text-gray-400">— {STAGE_LABEL[line.stage] ?? line.stage} —</p>
  ) : null

  if (line.kind === 'NOTICE_ACK' || line.role === 'SYSTEM') {
    return (
      <>
        {stage}
        <p className="text-center text-xs text-gray-500">
          {KIND_LABEL[line.kind] ?? ''}{' '}
          {line.kind === 'ORDER' && line.orderNo ? (
            <Link
              href={`/orders?brandId=${brandId}&keyword=${encodeURIComponent(line.orderNo)}`}
              className="font-medium text-green-700 hover:underline"
            >
              {line.orderNo}
            </Link>
          ) : (
            line.content
          )}{' '}
          · {time(line.createdAt)}
        </p>
      </>
    )
  }

  const customer = line.role === 'CUSTOMER'
  return (
    <>
      {stage}
      <div className={`flex ${customer ? 'justify-start' : 'justify-end'}`}>
        <div
          className={`max-w-[85%] rounded-2xl px-3 py-2 text-sm ${
            problem
              ? 'border border-red-200 bg-red-50'
              : customer
                ? 'bg-gray-100'
                : 'bg-green-50'
          }`}
        >
          {line.kind !== 'MESSAGE' && (
            <p className={`mb-0.5 text-[11px] font-medium ${problem ? 'text-red-600' : 'text-gray-500'}`}>
              {KIND_LABEL[line.kind] ?? line.kind}
              {problem ? ' · 실패' : ''}
            </p>
          )}
          <p className="whitespace-pre-wrap break-words">{line.content}</p>
          <div className="mt-1 flex items-center justify-between gap-3 text-[11px] text-gray-400">
            <span>{customer ? '고객' : 'AI'} · {time(line.createdAt)}</span>
            {line.detail && (
              <button type="button" className="underline" onClick={() => setOpen((v) => !v)}>
                {open ? '결과 닫기' : '결과 보기'}
              </button>
            )}
          </div>
          {open && line.detail && (
            <pre className="mt-2 max-h-64 overflow-auto rounded bg-white p-2 text-[11px] text-gray-700">
              {prettyDetail(line.detail)}
            </pre>
          )}
        </div>
      </div>
    </>
  )
}
