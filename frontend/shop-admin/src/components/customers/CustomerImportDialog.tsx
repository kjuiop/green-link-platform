'use client'

import { useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { commitCustomerImport, previewCustomerImport } from '@/lib/api/customerApi'
import { formatPhone } from '@/lib/phone'
import type { CustomerImportPreview, ImportFieldChange } from '@/types/customer'

const CHUNK = 200
const ACTION_LABEL: Record<ImportFieldChange['action'], { label: string; className: string }> = {
  FILLED: { label: '채움', className: 'bg-emerald-50 text-emerald-700' },
  OVERWRITTEN: { label: '덮어씀', className: 'bg-amber-50 text-amber-700' },
  KEPT: { label: '기존 유지', className: 'bg-gray-100 text-gray-600' },
}

type Segment = 'PERSONAL' | 'BUSINESS'

interface Totals {
  created: number
  merged: number
  unchanged: number
  pointsGranted: number
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

function n(v: number): string {
  return v.toLocaleString('ko-KR')
}

/**
 * 고객 엑셀 가져오기(#1220). 파일 → 미리보기(저장 안 함) → 고객구분 매핑 → 확정(200명씩 나눠 저장).
 * 같은 번호는 하나로 합치고, 이미 등록된 고객은 빈 칸만 채운다. 카드·계좌 칸은 서버가 읽지 않는다.
 */
export function CustomerImportDialog({ brandId, onClose, onDone }: {
  brandId: number
  onClose: () => void
  onDone: () => void
}) {
  const [file, setFile] = useState<File | null>(null)
  const [preview, setPreview] = useState<CustomerImportPreview | null>(null)
  const [segments, setSegments] = useState<Record<string, Segment>>({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [progress, setProgress] = useState<{ done: number; total: number } | null>(null)
  const [totals, setTotals] = useState<Totals | null>(null)
  const [nextOffset, setNextOffset] = useState(0)
  const [finished, setFinished] = useState(false)

  async function runPreview() {
    if (!file) return
    setBusy(true)
    setError('')
    try {
      const p = await previewCustomerImport(brandId, file)
      setPreview(p)
      setSegments(Object.fromEntries(p.segmentValues.map((s) => [s.value, s.suggested])))
      setNextOffset(0)
      setTotals(null)
      setFinished(false)
    } catch (e) {
      setError(errorMessage(e, '파일을 읽지 못했어요.'))
    } finally {
      setBusy(false)
    }
  }

  /** 멈춘 곳(nextOffset)부터 이어서 저장한다 — 실패하면 다시 누르면 된다 */
  async function runCommit() {
    if (!preview) return
    setBusy(true)
    setError('')
    let offset = nextOffset
    let sum: Totals = totals ?? { created: 0, merged: 0, unchanged: 0, pointsGranted: 0 }
    try {
      while (offset < preview.customers) {
        setProgress({ done: offset, total: preview.customers })
        const r = await commitCustomerImport(brandId, preview.token, segments, offset, CHUNK)
        sum = {
          created: sum.created + r.created,
          merged: sum.merged + r.merged,
          unchanged: sum.unchanged + r.unchanged,
          pointsGranted: sum.pointsGranted + r.pointsGranted,
        }
        offset = r.nextOffset
        setNextOffset(offset)
        setTotals(sum)
      }
      setProgress({ done: preview.customers, total: preview.customers })
      setFinished(true)
      onDone()
    } catch (e) {
      setError(`${errorMessage(e, '저장하지 못했어요.')} ${n(offset)}명까지 저장됐어요. 다시 누르면 이어서 저장해요.`)
    } finally {
      setBusy(false)
    }
  }

  const started = nextOffset > 0 || busy

  return (
    <Dialog.Root open onOpenChange={(next) => { if (!next && !busy) onClose() }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
        <Dialog.Popup className="fixed inset-0 z-[60] flex flex-col bg-white shadow-xl sm:inset-auto sm:top-1/2 sm:left-1/2 sm:max-h-[92vh] sm:w-[calc(100%-2rem)] sm:max-w-2xl sm:-translate-x-1/2 sm:-translate-y-1/2 sm:rounded-lg">
          <div className="border-b border-gray-100 px-4 py-3">
            <Dialog.Title className="text-base font-semibold">엑셀로 고객 가져오기</Dialog.Title>
            <Dialog.Description className="text-xs text-gray-400">
              첫 시트의 머리글(핸드폰·전화번호·거래처명 등)로 칸을 찾아요. 신용카드·계좌번호 칸은 읽지 않아요.
            </Dialog.Description>
          </div>

          <div className="min-h-0 flex-1 space-y-4 overflow-y-auto px-4 py-3 text-sm">
            <div className="flex flex-wrap items-center gap-2">
              <input
                type="file"
                accept=".xlsx,.xls"
                disabled={busy || started}
                onChange={(e) => { setFile(e.target.files?.[0] ?? null); setPreview(null); setError('') }}
                className="text-sm"
              />
              <Button size="sm" variant="outline" disabled={!file || busy || started} onClick={runPreview}>
                {busy && !preview ? '읽는 중…' : '미리보기'}
              </Button>
            </div>

            <ul className="list-disc space-y-0.5 pl-5 text-xs text-gray-500">
              <li>번호는 핸드폰, 없으면 전화번호를 써요. 둘 다 없는 행은 빼요.</li>
              <li>같은 번호는 한 명으로 합쳐요. 빈 칸은 채우고, 값이 다르면 등록일자가 늦은(없으면 아래쪽) 행 값을 써요.</li>
              <li>이미 등록된 고객은 등록된 값을 지키고 빈 칸만 채워요. 다른 엑셀 값은 메모에 남겨요.</li>
              <li>적립포인트는 &quot;예전 프로그램 적립포인트 이관&quot;으로 한 번만 지급해요.</li>
            </ul>

            {preview && (
              <>
                <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                  <Stat label="엑셀 행" value={n(preview.totalRows)} />
                  <Stat label="가져올 고객" value={`${n(preview.customers)}명`} sub={`새 고객 ${n(preview.newCustomers)} · 기존 ${n(preview.existingCustomers)}`} />
                  <Stat label="합쳐지는 행" value={n(preview.mergedRows)} />
                  <Stat label="빼는 행" value={n(preview.errorRows)} tone={preview.errorRows > 0 ? 'text-red-600' : undefined} />
                </div>
                <p className="text-xs text-gray-500">
                  이관 포인트 합계 {n(preview.pointsTotal)}P · 경고 {n(preview.warningCount)}건(형식이 틀린 칸은 그 칸만 빼요)
                </p>

                {preview.segmentValues.length > 0 && (
                  <section className="space-y-1">
                    <p className="text-sm font-medium">고객구분 맞추기</p>
                    <p className="text-xs text-gray-400">엑셀의 고객구분 값마다 개인·기업을 골라 주세요. 새 고객에만 적용돼요.</p>
                    <ul className="divide-y divide-gray-100 rounded-md border border-gray-100">
                      {preview.segmentValues.map((s) => (
                        <li key={s.value} className="flex items-center justify-between gap-2 px-3 py-1.5">
                          <span>{s.value} <span className="text-xs text-gray-400">{n(s.count)}명</span></span>
                          <select
                            aria-label={`${s.value} 구분`}
                            disabled={started}
                            className="h-8 rounded-md border border-gray-200 bg-white px-2 text-sm"
                            value={segments[s.value] ?? s.suggested}
                            onChange={(e) => setSegments((m) => ({ ...m, [s.value]: e.target.value as Segment }))}
                          >
                            <option value="PERSONAL">개인</option>
                            <option value="BUSINESS">기업</option>
                          </select>
                        </li>
                      ))}
                    </ul>
                  </section>
                )}

                {preview.merges.length > 0 && (
                  <details className="rounded-md border border-gray-100">
                    <summary className="cursor-pointer px-3 py-2 text-sm font-medium">
                      합쳐지는 고객 {n(preview.merges.length)}명{preview.merges.length >= 300 ? '(앞 300명)' : ''}
                    </summary>
                    <ul className="max-h-72 divide-y divide-gray-100 overflow-y-auto">
                      {preview.merges.map((m) => (
                        <li key={m.phone} className="space-y-1 px-3 py-2">
                          <p className="text-sm">
                            <span className="font-medium">{m.name}</span>{' '}
                            <span className="text-gray-500">{formatPhone(m.phone)}</span>{' '}
                            <span className="text-xs text-gray-400">
                              {m.rows.join('·')}행{m.existingCustomerId !== null ? ' + 등록된 고객' : ''}
                            </span>
                          </p>
                          {m.changes.length > 0 && (
                            <ul className="space-y-0.5 text-xs">
                              {m.changes.map((c, i) => (
                                <li key={i} className="flex flex-wrap items-center gap-1">
                                  <span className={`rounded px-1.5 py-0.5 ${ACTION_LABEL[c.action].className}`}>{ACTION_LABEL[c.action].label}</span>
                                  <span className="text-gray-600">{c.field}</span>
                                  {c.before && <span className="text-gray-400 line-through">{c.before}</span>}
                                  {c.after && <span>{c.action === 'KEPT' ? `엑셀 값 ${c.after} → 메모` : c.after}</span>}
                                  {c.rowNo !== null && <span className="text-gray-400">({c.rowNo}행)</span>}
                                </li>
                              ))}
                            </ul>
                          )}
                        </li>
                      ))}
                    </ul>
                  </details>
                )}

                {preview.errors.length > 0 && (
                  <details className="rounded-md border border-red-100">
                    <summary className="cursor-pointer px-3 py-2 text-sm font-medium text-red-700">빼는 행 {n(preview.errorRows)}건</summary>
                    <ul className="max-h-48 overflow-y-auto px-3 pb-2 text-xs text-gray-600">
                      {preview.errors.map((e) => <li key={e.rowNo}>{e.rowNo}행: {e.message}</li>)}
                    </ul>
                  </details>
                )}

                {preview.warnings.length > 0 && (
                  <details className="rounded-md border border-amber-100">
                    <summary className="cursor-pointer px-3 py-2 text-sm font-medium text-amber-700">경고 {n(preview.warningCount)}건</summary>
                    <ul className="max-h-48 overflow-y-auto px-3 pb-2 text-xs text-gray-600">
                      {preview.warnings.map((w, i) => <li key={i}>{w.message}</li>)}
                    </ul>
                  </details>
                )}
              </>
            )}

            {progress && (
              <div className="space-y-1">
                <div className="h-2 overflow-hidden rounded bg-gray-100">
                  <div className="h-full bg-green-600 transition-all" style={{ width: `${progress.total ? (progress.done / progress.total) * 100 : 0}%` }} />
                </div>
                <p className="text-xs text-gray-500">{n(progress.done)} / {n(progress.total)}명</p>
              </div>
            )}

            {totals && (
              <p className={finished ? 'text-sm text-emerald-700' : 'text-sm text-gray-600'}>
                {finished ? '가져오기를 마쳤어요. ' : ''}
                새 고객 {n(totals.created)} · 합침 {n(totals.merged)} · 변경 없음 {n(totals.unchanged)} · 포인트 이관 {n(totals.pointsGranted)}명
              </p>
            )}

            {error && <p className="text-sm text-red-600">{error}</p>}
          </div>

          <div className="flex justify-end gap-2 border-t border-gray-100 px-4 py-3">
            <Button size="sm" variant="outline" disabled={busy} onClick={onClose}>닫기</Button>
            {!finished && (
              <Button size="sm" disabled={!preview || busy || preview.customers === 0} onClick={runCommit}>
                {busy && preview ? '저장 중…' : nextOffset > 0 ? '이어서 저장' : `${preview ? n(preview.customers) : 0}명 가져오기`}
              </Button>
            )}
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

function Stat({ label, value, sub, tone }: { label: string; value: string; sub?: string; tone?: string }) {
  return (
    <div className="rounded-md border border-gray-100 px-3 py-2">
      <p className="text-xs text-gray-500">{label}</p>
      <p className={`text-base font-semibold ${tone ?? ''}`}>{value}</p>
      {sub && <p className="text-[11px] text-gray-400">{sub}</p>}
    </div>
  )
}
