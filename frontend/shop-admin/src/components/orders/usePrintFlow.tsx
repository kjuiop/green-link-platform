'use client'

import { useCallback, useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { errorMessage } from '@/components/deposits/depositFormat'
import { fetchPrintHistory, requestPrint, resolvePrint } from '@/lib/api/printApi'
import { PRINT_DOC_LABEL, type PrintDocType, type PrintLog, type PrintRequestBody } from '@/types/print'

/**
 * 출력 흐름(#1125·#1129): 출력 요청 기록 → window.print() → "인쇄됐나요?" 확인(T-034).
 * 브라우저는 인쇄 완료를 알려 주지 않아 사람이 정한다. 이미 인쇄한 문서는 재출력 사유가 필요하다(문서 종류별).
 */
/** '인수증이에요' / '거래명세표예요' — 받침 따라 */
function docIs(docType: PrintDocType) {
  const label = PRINT_DOC_LABEL[docType]
  const code = label.charCodeAt(label.length - 1) - 0xac00
  return `${label}${code >= 0 && code % 28 !== 0 ? '이에요' : '예요'}`
}

export function usePrintFlow(brandId: number | null, orderId: number | null, docType: PrintDocType) {
  const [history, setHistory] = useState<PrintLog[]>([])
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [asking, setAsking] = useState<PrintLog | null>(null)

  useEffect(() => {
    if (brandId === null || orderId === null) return
    let cancelled = false
    fetchPrintHistory(brandId, orderId).then((logs) => { if (!cancelled) setHistory(logs) }).catch(() => {})
    return () => { cancelled = true }
  }, [brandId, orderId])

  const printedBefore = history.some((h) => h.status === 'PRINTED' && h.docType === docType)

  /** extra: 문서별 추가 값(인수증 문구 등). 기록 뒤 onRecorded 로 응답을 넘기고 인쇄 창을 연다 */
  const print = useCallback(async (
    extra: Partial<PrintRequestBody> = {},
    onRecorded?: (r: { print: PrintLog; orderVersion: number }) => void,
  ) => {
    if (brandId === null || orderId === null) return
    if (printedBefore && !reason.trim()) {
      setError(`이미 인쇄한 ${docIs(docType)}. 다시 출력하는 사유를 적어 주세요.`)
      return
    }
    setBusy(true)
    setError('')
    try {
      const r = await requestPrint(brandId, orderId, {
        docType, showAmount: true, applyToOrder: false, ...extra, reprintReason: reason.trim() || undefined,
      })
      onRecorded?.(r)
      window.print()
      setAsking(r.print)
    } catch (e) {
      setError(errorMessage(e, '출력을 기록하지 못했습니다.'))
    } finally {
      setBusy(false)
    }
  }, [brandId, orderId, docType, printedBefore, reason])

  async function answer(printed: boolean | null) {
    const log = asking
    setAsking(null)
    if (brandId === null || orderId === null || !log) return
    try {
      if (printed !== null) await resolvePrint(brandId, orderId, log.id, printed)
      setHistory(await fetchPrintHistory(brandId, orderId))
      setReason('')
    } catch (e) {
      setError(errorMessage(e, '인쇄 결과를 저장하지 못했습니다.'))
    }
  }

  const dialog = asking ? (
    <div className="print-hide fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" role="dialog" aria-modal="true" aria-label="인쇄 결과 확인">
      <div className="w-full max-w-sm rounded-md bg-white p-5 text-sm shadow-lg">
        <p className="font-medium">인쇄됐나요?</p>
        <p className="mt-1 text-xs text-gray-500">인쇄 창을 닫은 것만으로는 실제로 인쇄됐는지 알 수 없어요. 종이로 나왔는지 확인해 주세요.</p>
        <div className="mt-4 flex justify-end gap-2">
          <Button type="button" variant="outline" onClick={() => answer(null)}>나중에</Button>
          <Button type="button" variant="outline" onClick={() => answer(false)}>아니요</Button>
          <Button type="button" onClick={() => answer(true)}>예, 인쇄됐어요</Button>
        </div>
      </div>
    </div>
  ) : null

  const reasonInput = printedBefore ? (
    <label className="block">
      <span className="text-xs text-gray-500">재출력 사유(이미 인쇄한 {docIs(docType)})</span>
      <input value={reason} onChange={(e) => setReason(e.target.value)} maxLength={100} placeholder="예: 문구 수정, 잉크 번짐"
        className="mt-1 w-full rounded-md border border-gray-200 px-2 py-1" />
    </label>
  ) : null

  return { print, busy, error, dialog, reasonInput }
}
