'use client'

import Link from 'next/link'
import { useEffect, useState } from 'react'
import { errorMessage } from '@/components/deposits/depositFormat'
import { fetchOrderDeposit } from '@/lib/api/depositApi'
import { fetchPrintHistory, resolvePrint } from '@/lib/api/printApi'
import { requestCardPayment, requestTaxInvoice, type OrderDocumentActionResult } from '@/components/orders/orderDocumentActions'
import { PRINT_DOC_LABEL, PRINT_STATUS_META, type PrintLog } from '@/types/print'

const dateTime = (v: string) => v.replace('T', ' ').slice(0, 16)
const BTN = 'rounded-md border border-gray-200 px-2 py-1 text-xs hover:bg-gray-50'

/**
 * 주문 상세의 [인수증 출력]·[간이영수증]·[거래명세표](#1129)·[계산서발행]·[카드결제](#1190, 연동 전이라 안내만) + 출력 이력(#1125). '확인 필요'(요청 상태)는 요청한 사람이 나중에 인쇄 결과를 정할 수 있다(T-034).
 */
export function PrintHistory({ brandId, orderId }: { brandId: number; orderId: number }) {
  const key = `${brandId}-${orderId}`
  const [state, setState] = useState<{ key: string; logs: PrintLog[] } | null>(null)
  const [reload, setReload] = useState(0)
  const [busy, setBusy] = useState<number | null>(null)
  const [error, setError] = useState('')
  // 연동 전 버튼 안내(#1190). 주문이 바뀌면 상위에서 key 로 새로 만들어져 비워진다
  const [notice, setNotice] = useState('')
  // 간이영수증은 확인된 입금이 있을 때만. 입금·미수 권한이 없어 못 읽으면(null) 열어 두고 화면에서 안내
  const [paid, setPaid] = useState<{ key: string; has: boolean | null } | null>(null)

  useEffect(() => {
    let cancelled = false
    fetchPrintHistory(brandId, orderId)
      .then((logs) => { if (!cancelled) setState({ key, logs }) })
      .catch(() => { if (!cancelled) setState({ key, logs: [] }) })
    return () => { cancelled = true }
  }, [brandId, orderId, key, reload])

  useEffect(() => {
    let cancelled = false
    fetchOrderDeposit(brandId, orderId)
      .then((d) => { if (!cancelled) setPaid({ key, has: d.allocations.some((a) => a.active) }) })
      .catch(() => { if (!cancelled) setPaid({ key, has: null }) })
    return () => { cancelled = true }
  }, [brandId, orderId, key])

  const logs = state?.key === key ? state.logs : []
  const receiptDisabled = paid?.key === key && paid.has === false

  async function showPending(action: (ctx: { brandId: number; orderId: number }) => Promise<OrderDocumentActionResult>) {
    const { message } = await action({ brandId, orderId })
    setNotice(message)
  }

  async function resolve(id: number, printed: boolean) {
    setBusy(id)
    setError('')
    try {
      await resolvePrint(brandId, orderId, id, printed)
      setReload((n) => n + 1)
    } catch (e) {
      setError(errorMessage(e, '인쇄 결과를 저장하지 못했습니다.'))
    } finally {
      setBusy(null)
    }
  }

  return (
    <div>
      <div className="mb-2 flex flex-wrap items-start justify-between gap-2">
        <p className="text-sm font-medium">출력</p>
        <div className="flex flex-wrap justify-end gap-1" role="group" aria-label="출력">
          <Link href={`/orders/print/receipt?brandId=${brandId}&orderId=${orderId}`} className={BTN}>인수증 출력</Link>
          {receiptDisabled ? (
            <span className={`${BTN} cursor-not-allowed text-gray-400`} title="확인된 입금이 없어요" aria-disabled="true">간이영수증</span>
          ) : (
            <Link href={`/orders/print/simple-receipt?brandId=${brandId}&orderId=${orderId}`} className={BTN}>간이영수증</Link>
          )}
          <Link href={`/orders/print/statement?brandId=${brandId}&orderId=${orderId}`} className={BTN}>거래명세표</Link>
          <button type="button" className={BTN} onClick={() => showPending(requestTaxInvoice)}>계산서발행</button>
          <button type="button" className={BTN} onClick={() => showPending(requestCardPayment)}>카드결제</button>
        </div>
      </div>
      {notice && <p role="status" className="mb-1 text-xs text-gray-600">{notice}</p>}
      {error && <p className="mb-1 text-xs text-red-600">{error}</p>}
      {logs.length === 0 ? (
        <p className="text-xs text-gray-400">출력 기록이 없어요</p>
      ) : (
        <ul className="space-y-1 text-xs">
          {logs.map((l) => {
            const meta = PRINT_STATUS_META[l.status]
            return (
              <li key={l.id} className="flex flex-wrap items-center gap-x-2 gap-y-1">
                <span className={`rounded px-1.5 py-0.5 ${meta.className}`}>{meta.label}</span>
                <span className="text-gray-700">{PRINT_DOC_LABEL[l.docType] ?? l.docType}</span>
                <span className="text-gray-500">{dateTime(l.requestedAt)} · {l.requestedByName ?? '이름 없음'}</span>
                {l.appliedToOrder && <span className="text-gray-500">· 원본 반영</span>}
                {l.reprintReason && <span className="text-gray-500">· 재출력: {l.reprintReason}</span>}
                {l.canResolve && (
                  <span className="flex gap-1">
                    <button type="button" disabled={busy === l.id} onClick={() => resolve(l.id, true)}
                      className="rounded border border-gray-200 px-1.5 hover:bg-gray-50 disabled:opacity-50">인쇄됨</button>
                    <button type="button" disabled={busy === l.id} onClick={() => resolve(l.id, false)}
                      className="rounded border border-gray-200 px-1.5 hover:bg-gray-50 disabled:opacity-50">안 됨</button>
                  </span>
                )}
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}
