'use client'

import { useEffect, useState } from 'react'
import Link from 'next/link'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { fetchCustomerConversation, fetchCustomerConversations } from '@/lib/api/conversationApi'
import {
  isProblemLine,
  KIND_LABEL,
  STAGE_LABEL,
  type Conversation,
  type ConversationLine,
  type ConversationPage,
} from '@/types/conversation'

const PAGE_SIZE = 10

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

/**
 * 고객 상세 안의 상담 기록 — 이 고객 주문과 연결된 AI flower 대화.
 * 부모가 고객이 바뀔 때 key 로 새로 그리므로 상태는 고객 하나 기준이다.
 */
export function CustomerConversations({ brandId, customerId }: { brandId: number; customerId: number }) {
  const [page, setPage] = useState(0)
  const [data, setData] = useState<ConversationPage | null>(null)
  const [listError, setListError] = useState('')

  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [detail, setDetail] = useState<Conversation | null>(null)
  const [detailError, setDetailError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchCustomerConversations(brandId, customerId, page, PAGE_SIZE)
      .then((result) => { if (!cancelled) { setData(result); setListError('') } })
      .catch((e) => { if (!cancelled) setListError(errorMessage(e, '상담 기록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, customerId, page])

  useEffect(() => {
    if (selectedId === null) return
    let cancelled = false
    fetchCustomerConversation(brandId, customerId, selectedId)
      .then((result) => { if (!cancelled) setDetail(result) })
      .catch((e) => { if (!cancelled) setDetailError(errorMessage(e, '대화를 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, customerId, selectedId])

  function open(id: string) {
    setDetail(null)
    setDetailError('')
    setSelectedId(id)
  }

  function back() {
    setSelectedId(null)
    setDetail(null)
    setDetailError('')
  }

  function movePage(delta: number) {
    setData(null)
    setPage((p) => p + delta)
  }

  if (selectedId !== null) {
    return (
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <p className="text-sm font-medium">대화 내용</p>
          <button type="button" className="text-xs font-medium text-green-700 hover:underline" onClick={back}>
            ← 목록으로
          </button>
        </div>
        {detailError ? (
          <p className="py-4 text-center text-sm text-red-500">{detailError}</p>
        ) : detail === null ? (
          <div className="space-y-2">
            <Skeleton className="h-10 w-2/3" />
            <Skeleton className="ml-auto h-10 w-2/3" />
          </div>
        ) : (
          <div className="space-y-3 rounded-md border border-gray-100 p-3">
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
      </section>
    )
  }

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1

  return (
    <section className="space-y-2">
      <p className="text-sm font-medium">상담 기록 {data && data.total > 0 ? `(${data.total}건)` : ''}</p>
      {listError ? (
        <p className="text-sm text-red-500">{listError}</p>
      ) : data === null ? (
        <Skeleton className="h-16 w-full" />
      ) : items.length === 0 ? (
        <p className="text-sm text-gray-400">주문과 연결된 AI flower 대화가 없습니다.</p>
      ) : (
        <>
          <ul className="divide-y divide-gray-100 rounded-md border border-gray-100">
            {items.map((c) => (
              <li key={c.conversationId}>
                <button
                  type="button"
                  className="flex w-full items-center justify-between gap-2 px-3 py-2 text-left text-sm hover:bg-gray-50"
                  onClick={() => open(c.conversationId)}
                >
                  <div className="min-w-0">
                    <p className="truncate">{c.preview ?? <span className="text-gray-400">(고객 메시지 없음)</span>}</p>
                    <p className="truncate text-xs text-gray-500">
                      {dateTime(c.lastAt)} · {c.lineCount}줄{c.orderNo ? ` · ${c.orderNo}` : ''}
                    </p>
                  </div>
                  {c.problemCount > 0 && (
                    <span className="shrink-0 rounded-full bg-red-100 px-2 py-0.5 text-xs font-medium text-red-700">
                      실패 {c.problemCount}
                    </span>
                  )}
                </button>
              </li>
            ))}
          </ul>
          {totalPages > 1 && (
            <div className="flex items-center justify-end gap-2 text-xs text-gray-500">
              <Button size="sm" variant="outline" disabled={page === 0} onClick={() => movePage(-1)}>이전</Button>
              <span>{page + 1} / {totalPages}</span>
              <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => movePage(1)}>다음</Button>
            </div>
          )}
        </>
      )}
    </section>
  )
}

function Line({ line, brandId, showStage }: { line: ConversationLine; brandId: number; showStage: boolean }) {
  const [open, setOpen] = useState(false)
  const problem = isProblemLine(line)
  const stage = showStage ? (
    <p className="pt-1 text-center text-[11px] font-medium text-gray-400">— {STAGE_LABEL[line.stage] ?? line.stage} —</p>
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
            problem ? 'border border-red-200 bg-red-50' : customer ? 'bg-gray-100' : 'bg-green-50'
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
