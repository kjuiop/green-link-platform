'use client'

import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { errorMessage, won } from '@/components/deposits/depositFormat'
import { issueStatement, markStatementDelivered, voidStatement } from '@/lib/api/statementApi'
import type { MonthlyStatement, StatementList } from '@/types/statement'

interface Candidate {
  orderId: number
  orderNo: string
  sale: number
}

interface Props {
  brandId: number
  customerId: number
  month: string
  data: StatementList | null
  loadError: string
  /** 체크한 주문 중 아직 명세표에 들지 않은 것 */
  candidates: Candidate[]
  /** 체크했지만 이미 명세표에 든 주문 수(발행에서 빠짐) */
  lockedSelected: number
  onChanged: (next: StatementList) => void
}

const at = (iso: string | null) => (iso ? iso.slice(0, 16).replace('T', ' ').replaceAll('-', '.') : '')

/**
 * 월말 거래명세표(#1201). 체크한 주문을 거래명세표 1건으로 '발행완료 처리'한다 — 인쇄·엑셀만으로는 처리되지 않는다.
 * 발행하면 포함 주문의 증빙이 발행완료(거래명세표)가 되고, 같은 주문은 다른 명세표에 넣을 수 없다.
 * 발행 뒤 취소·금액 정정은 '변경됨'으로 보이며, 명세표를 취소하고 다시 발행한다.
 */
export function MonthlyStatements({ brandId, customerId, month, data, loadError, candidates, lockedSelected, onChanged }: Props) {
  const [externalNo, setExternalNo] = useState('')
  const [memo, setMemo] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [voiding, setVoiding] = useState<{ id: number; reason: string } | null>(null)
  const total = candidates.reduce((n, c) => n + c.sale, 0)

  async function run(work: () => Promise<StatementList>) {
    setBusy(true)
    setError('')
    try {
      onChanged(await work())
      return true
    } catch (e) {
      setError(errorMessage(e, '처리하지 못했어요.'))
      return false
    } finally {
      setBusy(false)
    }
  }

  async function issue() {
    if (candidates.length === 0) return
    const skip = lockedSelected > 0 ? `\n(이미 명세표에 든 ${lockedSelected}건은 빠져요)` : ''
    if (!window.confirm(`선택한 주문 ${candidates.length}건(합계 ${won(total)})을 거래명세표 1건으로 발행완료 처리할까요?${skip}\n포함 주문의 증빙이 '발행완료(거래명세표)'로 바뀌어요.`)) return
    if (await run(() => issueStatement(brandId, customerId, month, candidates.map((c) => c.orderId), externalNo, memo))) {
      setExternalNo('')
      setMemo('')
    }
  }

  async function submitVoid() {
    if (!voiding) return
    if (!voiding.reason.trim()) {
      setError('취소 사유를 적어 주세요.')
      return
    }
    if (await run(() => voidStatement(brandId, voiding.id, voiding.reason))) setVoiding(null)
  }

  return (
    <section aria-label="월말 거래명세표" className="print-hide space-y-3 rounded-lg border border-gray-200 bg-white p-4 text-sm">
      <div className="flex flex-wrap items-center gap-2">
        <h2 className="mr-auto font-semibold">거래명세표 발행</h2>
        <Input aria-label="명세표 발행번호" className="h-9 w-40" value={externalNo} maxLength={100}
          placeholder="발행번호(선택)" onChange={(e) => setExternalNo(e.target.value)} />
        <Input aria-label="명세표 메모" className="h-9 w-48" value={memo} maxLength={200}
          placeholder="메모(선택)" onChange={(e) => setMemo(e.target.value)} />
        <Button size="sm" disabled={busy || candidates.length === 0 || !data} onClick={() => void issue()}>
          거래명세표 발행완료 처리{candidates.length > 0 ? ` (${candidates.length}건)` : ''}
        </Button>
      </div>
      <p className="text-xs text-gray-500">
        체크한 주문을 거래명세표 1건으로 기록해요. 인쇄·엑셀만으로는 발행완료가 되지 않아요.
        {lockedSelected > 0 && ` 이미 명세표에 든 ${lockedSelected}건은 빠져요.`}
      </p>
      {error && <p role="alert" className="text-xs text-red-600">{error}</p>}
      {loadError && <p className="text-xs text-red-600">{loadError}</p>}

      {data && data.statements.length > 0 && (
        <ul aria-label="이 달 거래명세표" className="space-y-2 border-t border-gray-100 pt-3">
          {data.statements.map((s) => (
            <StatementItem key={s.id} s={s} canVoid={data.canVoid} busy={busy}
              voiding={voiding?.id === s.id ? voiding.reason : null}
              onVoidStart={() => { setError(''); setVoiding({ id: s.id, reason: '' }) }}
              onVoidReason={(reason) => setVoiding({ id: s.id, reason })}
              onVoidCancel={() => setVoiding(null)}
              onVoidSubmit={() => void submitVoid()}
              onDelivered={(d) => void run(() => markStatementDelivered(brandId, s.id, d))} />
          ))}
        </ul>
      )}
      {data && data.statements.length === 0 && <p className="text-xs text-gray-400">이 달 발행한 거래명세표가 없어요.</p>}
    </section>
  )
}

function StatementItem({ s, canVoid, busy, voiding, onVoidStart, onVoidReason, onVoidCancel, onVoidSubmit, onDelivered }: {
  s: MonthlyStatement
  canVoid: boolean
  busy: boolean
  voiding: string | null
  onVoidStart: () => void
  onVoidReason: (reason: string) => void
  onVoidCancel: () => void
  onVoidSubmit: () => void
  onDelivered: (delivered: boolean) => void
}) {
  const voided = s.status === 'VOIDED'
  return (
    <li className={`rounded-md border p-3 ${voided ? 'border-gray-100 bg-gray-50 text-gray-400' : 'border-gray-200'}`}>
      <div className="flex flex-wrap items-center gap-2">
        <b className={voided ? 'line-through' : ''}>{s.statementNo}</b>
        <span className={`rounded px-1.5 py-0.5 text-xs ${voided ? 'bg-gray-200 text-gray-500' : 'bg-green-100 text-green-700'}`}>
          {voided ? '취소' : '발행완료'}
        </span>
        {s.changed && <span className="rounded bg-amber-100 px-1.5 py-0.5 text-xs text-amber-800">변경됨</span>}
        <span className="text-xs">주문 {s.orderCount}건 · {won(s.totalAmount)}</span>
        <span className="mr-auto text-xs text-gray-500">
          {[s.issuedByName, at(s.issuedAt), s.externalNo, s.memo].filter(Boolean).join(' · ')}
        </span>
        {!voided && (
          <>
            <span className="text-xs text-gray-600">
              고객 전달: {s.deliveredAt ? `완료 (${[s.deliveredByName, at(s.deliveredAt)].filter(Boolean).join(' ')})` : '전'}
            </span>
            <Button size="sm" variant="outline" disabled={busy} onClick={() => onDelivered(!s.deliveredAt)}>
              {s.deliveredAt ? '전달 취소' : '전달 완료'}
            </Button>
            {canVoid && voiding === null && (
              <Button size="sm" variant="ghost" disabled={busy} onClick={onVoidStart}>명세표 취소</Button>
            )}
          </>
        )}
      </div>
      <p className="mt-1 text-xs">
        {s.lines.map((l) => l.orderNo ?? `#${l.orderId}`).join(', ')}
      </p>
      {s.changed && (
        <ul className="mt-1 space-y-0.5 text-xs text-amber-800">
          {s.lines.filter((l) => l.changed).map((l) => (
            <li key={l.orderId}>
              {l.orderNo ?? `#${l.orderId}`}: {l.cancelled ? '주문 취소됨' : `발행 ${won(l.saleAmount)} → 지금 ${won(l.currentSale)}`}
            </li>
          ))}
          <li>금액을 고치려면 명세표를 취소하고 다시 발행해 주세요.</li>
        </ul>
      )}
      {voided && (
        <p className="mt-1 text-xs">취소 · {[s.voidedByName, at(s.voidedAt), s.voidReason].filter(Boolean).join(' · ')}</p>
      )}
      {voiding !== null && (
        <div className="mt-2 flex flex-wrap items-center gap-2 rounded-md bg-gray-50 p-2">
          <Input aria-label="명세표 취소 사유" className="h-9 w-64" value={voiding} maxLength={100} autoFocus
            placeholder="취소 사유(필수)" onChange={(e) => onVoidReason(e.target.value)} />
          <Button size="sm" variant="destructive" disabled={busy} onClick={onVoidSubmit}>명세표 취소</Button>
          <Button size="sm" variant="ghost" disabled={busy} onClick={onVoidCancel}>닫기</Button>
          <span className="text-xs text-gray-500">포함 주문은 다시 명세표에 넣을 수 있고, 다른 증빙이 없으면 미처리로 돌아가요.</span>
        </div>
      )}
    </li>
  )
}
