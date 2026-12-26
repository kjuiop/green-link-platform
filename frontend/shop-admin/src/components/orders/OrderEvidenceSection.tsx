'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import {
  fetchOrderEvidence,
  markEvidenceIssued,
  markEvidenceNotRequired,
  revertEvidence,
} from '@/lib/api/evidenceApi'
import {
  EVIDENCE_STATUS_LABEL,
  EVIDENCE_TYPE_LABEL,
  type EvidenceStatus,
  type EvidenceType,
  type OrderEvidence,
} from '@/types/evidence'

const STATUS_CLASS: Record<EvidenceStatus, string> = {
  PENDING: 'bg-amber-100 text-amber-800',
  ISSUED: 'bg-green-100 text-green-800',
  NOT_REQUIRED: 'bg-gray-100 text-gray-600',
}

const TYPES = Object.keys(EVIDENCE_TYPE_LABEL) as EvidenceType[]
const SELECT_CLASS = 'h-8 rounded-md border border-gray-300 bg-white px-2 text-sm'

function at(iso: string | null) {
  return iso ? iso.slice(0, 16).replace('T', ' ') : ''
}

export function EvidenceBadge({ status }: { status: EvidenceStatus }) {
  return (
    <span className={`whitespace-nowrap rounded px-1.5 py-0.5 text-[11px] font-medium ${STATUS_CLASS[status]}`}>
      {EVIDENCE_STATUS_LABEL[status]}
    </span>
  )
}

type Mode = null | 'issue' | 'notRequired' | 'revert'

/**
 * 주문 상세 '증빙처리'(#1200) — 입금정보 아래·출력 버튼 위. 입금 완료와 별개.
 * 인쇄·출력 버튼은 상태를 바꾸지 않는다 — 여기서 [발행완료 처리]·[발행 불필요]를 눌러야 바뀐다.
 * 미처리로 되돌리기는 대표·슈퍼관리자만(canRevert), 발행 기록은 남고 '되돌림'으로 보인다.
 */
export function OrderEvidenceSection({ brandId, orderId, version, onChanged }: {
  brandId: number
  orderId: number
  /** 주문이 바뀌면(취소 등) 다시 읽는다 */
  version: number
  /** 상태가 바뀌면 목록 컬럼을 새로 */
  onChanged?: () => void
}) {
  const key = `${brandId}-${orderId}-${version}`
  const [state, setState] = useState<{ key: string; data: OrderEvidence | null; error: boolean } | null>(null)
  const [mode, setMode] = useState<Mode>(null)
  const [type, setType] = useState<EvidenceType>('TAX_INVOICE')
  const [externalNo, setExternalNo] = useState('')
  const [memo, setMemo] = useState('')
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchOrderEvidence(brandId, orderId)
      .then((d) => { if (!cancelled) setState({ key, data: d, error: false }) })
      .catch(() => { if (!cancelled) setState({ key, data: null, error: true }) })
    return () => { cancelled = true }
  }, [brandId, orderId, key])

  const data = state?.key === key ? state.data : null

  function open(next: Mode) {
    setMode(next)
    setType('TAX_INVOICE')
    setExternalNo('')
    setMemo('')
    setReason('')
    setError('')
  }

  async function submit() {
    if (busy || mode === null) return
    if (mode === 'revert' && !reason.trim()) {
      setError('되돌리는 사유를 적어 주세요.')
      return
    }
    if (mode === 'issue' && !window.confirm(`${EVIDENCE_TYPE_LABEL[type]} 발행완료로 처리할까요?\n실제로 발행한 뒤에 눌러 주세요.`)) return
    setBusy(true)
    setError('')
    try {
      const next = mode === 'issue'
        ? await markEvidenceIssued(brandId, orderId, type, externalNo.trim(), memo.trim())
        : mode === 'notRequired'
          ? await markEvidenceNotRequired(brandId, orderId, reason.trim())
          : await revertEvidence(brandId, orderId, reason.trim())
      setState({ key, data: next, error: false })
      setMode(null)
      onChanged?.()
    } catch (e) {
      setError(e instanceof Error ? e.message : '증빙을 처리하지 못했습니다.')
      // 다른 사람이 먼저 바꿨을 수 있어 새로 읽는다
      fetchOrderEvidence(brandId, orderId).then((d) => setState({ key, data: d, error: false })).catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  if (state?.key === key && state.error) {
    return <p className="mt-3 text-xs text-red-500">증빙 정보를 불러오지 못했습니다.</p>
  }

  return (
    <section aria-label="증빙처리" className="mt-3 rounded-md border border-gray-200 p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm font-medium">
          증빙처리 {data && <EvidenceBadge status={data.status} />}
        </p>
        {data && mode === null && (
          <div className="flex flex-wrap gap-1.5">
            {!data.cancelled && data.status !== 'ISSUED' && (
              <Button size="sm" variant="outline" onClick={() => open('issue')}>발행완료 처리</Button>
            )}
            {!data.cancelled && data.status === 'PENDING' && (
              <Button size="sm" variant="outline" onClick={() => open('notRequired')}>발행 불필요</Button>
            )}
            {data.canRevert && data.status !== 'PENDING' && !data.statementNo && (
              <Button size="sm" variant="ghost" onClick={() => open('revert')}>미처리로 되돌리기</Button>
            )}
          </div>
        )}
      </div>
      {!data && <p className="mt-1 text-xs text-gray-400">불러오는 중…</p>}
      {data && data.status !== 'PENDING' && (
        <p className="mt-1 text-xs text-gray-500">
          {[data.changedByName, at(data.changedAt)].filter(Boolean).join(' · ')}
          {data.reason ? ` · ${data.reason}` : ''}
        </p>
      )}
      {data && data.status === 'PENDING' && data.reason && (
        <p className="mt-1 text-xs text-gray-500">되돌림 · {[data.changedByName, at(data.changedAt), data.reason].filter(Boolean).join(' · ')}</p>
      )}
      {data?.statementNo && (
        <p className="mt-1 text-xs text-gray-500">
          월말 거래명세표 {data.statementNo}에 들어 있어요. 되돌리려면 월말 청구서 화면에서 명세표를 취소해 주세요.
        </p>
      )}
      {data?.cancelled && data.status === 'PENDING' && (
        <p className="mt-1 text-xs text-gray-400">취소된 주문은 증빙을 처리하지 않아요.</p>
      )}

      {mode !== null && (
        <div className="mt-2 space-y-2 rounded-md bg-gray-50 p-2">
          {mode === 'issue' && (
            <>
              <label className="flex items-center gap-2 text-sm">
                <span className="w-16 shrink-0 text-gray-600">증빙 종류</span>
                <select aria-label="증빙 종류" className={SELECT_CLASS} value={type}
                  onChange={(e) => setType(e.target.value as EvidenceType)}>
                  {TYPES.map((t) => <option key={t} value={t}>{EVIDENCE_TYPE_LABEL[t]}</option>)}
                </select>
              </label>
              <label className="flex items-center gap-2 text-sm">
                <span className="w-16 shrink-0 text-gray-600">발행번호</span>
                <Input aria-label="발행번호" value={externalNo} maxLength={100} placeholder="승인번호 등(선택)"
                  onChange={(e) => setExternalNo(e.target.value)} />
              </label>
              <label className="flex items-center gap-2 text-sm">
                <span className="w-16 shrink-0 text-gray-600">메모</span>
                <Input aria-label="증빙 메모" value={memo} maxLength={200} placeholder="선택"
                  onChange={(e) => setMemo(e.target.value)} />
              </label>
            </>
          )}
          {mode !== 'issue' && (
            <label className="flex items-center gap-2 text-sm">
              <span className="w-16 shrink-0 text-gray-600">사유</span>
              <Input aria-label="증빙 사유" value={reason} maxLength={100}
                placeholder={mode === 'revert' ? '되돌리는 사유(필수)' : '예: 카드 결제·고객 요청 없음(선택)'}
                onChange={(e) => setReason(e.target.value)} />
            </label>
          )}
          {error && <p role="alert" className="text-xs text-red-600">{error}</p>}
          <div className="flex justify-end gap-1.5">
            <Button size="sm" variant="outline" disabled={busy} onClick={() => setMode(null)}>닫기</Button>
            <Button size="sm" disabled={busy} onClick={submit}>
              {busy ? '처리 중…' : mode === 'issue' ? '발행완료로 기록' : mode === 'notRequired' ? '발행 불필요로' : '미처리로 되돌리기'}
            </Button>
          </div>
        </div>
      )}
      {mode === null && error && <p role="alert" className="mt-1 text-xs text-red-600">{error}</p>}

      {data && data.issues.length > 0 && (
        <ul aria-label="증빙 발행 기록" className="mt-2 space-y-1 border-t border-gray-100 pt-2 text-xs">
          {data.issues.map((i) => (
            <li key={i.id} className={i.revoked ? 'text-gray-400 line-through decoration-gray-300' : 'text-gray-700'}>
              {EVIDENCE_TYPE_LABEL[i.type]}
              {i.externalNo ? ` · ${i.externalNo}` : ''}
              {i.internalDocId ? ` · ${i.internalDocId}` : ''}
              {i.memo ? ` · ${i.memo}` : ''}
              {' · '}{[i.issuedByName, at(i.issuedAt)].filter(Boolean).join(' ')}
              {i.source === 'API' ? ' · 자동' : ''}
              {i.revoked && (
                <span className="ml-1 no-underline">(되돌림{i.revokeReason ? `: ${i.revokeReason}` : ''})</span>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
