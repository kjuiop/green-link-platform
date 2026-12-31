'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { fetchCustomerExtras, updateCustomerExtras } from '@/lib/api/customerApi'
import { formatPhone } from '@/lib/phone'
import { CUSTOMER_SENDER_LIMIT, type CustomerExtras } from '@/types/customer'

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

type TextKey = Exclude<keyof CustomerExtras, 'legacyOrderCount' | 'senderNames'>

/** 보기·입력 순서 */
const FIELDS: { key: TextKey; label: string; type?: 'date' }[] = [
  { key: 'legacyNo', label: '예전 고객번호' },
  { key: 'groupCode', label: '그룹코드' },
  { key: 'ceoName', label: '대표자명' },
  { key: 'department', label: '부서' },
  { key: 'jobTitle', label: '직급' },
  { key: 'tel', label: '전화번호' },
  { key: 'orderer', label: '발주자' },
  { key: 'bizName', label: '사업처명' },
  { key: 'workPostalCode', label: '직장 우편번호' },
  { key: 'workAddress', label: '직장주소' },
  { key: 'homePostalCode', label: '홈 우편번호' },
  { key: 'homeAddress', label: '홈주소' },
  { key: 'birthDate', label: '생년월일', type: 'date' },
  { key: 'anniversary', label: '결혼기념일', type: 'date' },
  { key: 'legacyRegisteredOn', label: '예전 등록일자', type: 'date' },
]

interface Draft {
  text: Record<TextKey, string>
  orderCount: string
  senders: string
}

function toDraft(x: CustomerExtras): Draft {
  const text = Object.fromEntries(FIELDS.map((f) => [f.key, x[f.key] ?? ''])) as Record<TextKey, string>
  return { text, orderCount: x.legacyOrderCount === null ? '' : String(x.legacyOrderCount), senders: x.senderNames.join('\n') }
}

function fromDraft(d: Draft): CustomerExtras {
  const text = Object.fromEntries(FIELDS.map((f) => [f.key, d.text[f.key].trim() || null])) as Record<TextKey, string | null>
  const count = d.orderCount.replace(/\D/g, '')
  return {
    ...text,
    legacyOrderCount: count === '' ? null : Number(count),
    senderNames: d.senders.split('\n').map((s) => s.trim()).filter(Boolean),
  } as CustomerExtras
}

function display(key: TextKey, v: string): string {
  return key === 'tel' ? formatPhone(v) : v
}

/**
 * 고객 상세의 추가 정보(#1220): 예전 고객번호·대표자명·부서·직급·직장/홈주소·기념일·보내는 분 등.
 * 엑셀 가져오기로 채워지고, 여기서 고칠 수 있다. 나중에 홈페이지와 연동할 항목이다.
 */
export function CustomerExtrasSection({ brandId, customerId }: { brandId: number; customerId: number }) {
  const [extras, setExtras] = useState<CustomerExtras | null>(null)
  const [loadError, setLoadError] = useState('')
  const [draft, setDraft] = useState<Draft | null>(null)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchCustomerExtras(brandId, customerId)
      .then((d) => !cancelled && setExtras(d))
      .catch((e) => !cancelled && setLoadError(errorMessage(e, '추가 정보를 불러오지 못했습니다.')))
    return () => {
      cancelled = true
    }
  }, [brandId, customerId])

  async function save() {
    if (!draft) return
    const body = fromDraft(draft)
    if (body.senderNames.length > CUSTOMER_SENDER_LIMIT) {
      setError(`보내는 분은 ${CUSTOMER_SENDER_LIMIT}개까지 적을 수 있어요.`)
      return
    }
    setSaving(true)
    setError('')
    try {
      setExtras(await updateCustomerExtras(brandId, customerId, body))
      setDraft(null)
    } catch (e) {
      setError(errorMessage(e, '저장하지 못했어요.'))
    } finally {
      setSaving(false)
    }
  }

  if (loadError) return <p className="text-sm text-red-500">{loadError}</p>
  if (extras === null) return <Skeleton className="h-16 w-full" />

  const filled = FIELDS.filter((f) => extras[f.key])
  const empty = filled.length === 0 && extras.legacyOrderCount === null && extras.senderNames.length === 0

  return (
    <section className="space-y-2">
      <div className="flex items-center justify-between">
        <p className="text-sm font-medium">추가 정보</p>
        {draft === null && (
          <Button size="sm" variant="outline" onClick={() => { setDraft(toDraft(extras)); setError('') }}>수정</Button>
        )}
      </div>

      {draft === null ? (
        empty ? (
          <p className="text-sm text-gray-400">없음 — 엑셀 가져오기나 수정으로 채울 수 있어요.</p>
        ) : (
          <dl className="grid grid-cols-[7rem_1fr] gap-x-2 gap-y-1 text-sm">
            {filled.map((f) => (
              <div key={f.key} className="contents">
                <dt className="text-gray-500">{f.label}</dt>
                <dd className="break-words">{display(f.key, extras[f.key] as string)}</dd>
              </div>
            ))}
            {extras.legacyOrderCount !== null && (
              <div className="contents">
                <dt className="text-gray-500">예전 거래건수</dt>
                <dd>{extras.legacyOrderCount.toLocaleString('ko-KR')}건</dd>
              </div>
            )}
            {extras.senderNames.length > 0 && (
              <div className="contents">
                <dt className="text-gray-500">보내는 분</dt>
                <dd className="flex flex-wrap gap-1">
                  {extras.senderNames.map((s) => (
                    <span key={s} className="rounded bg-gray-100 px-1.5 py-0.5 text-xs">{s}</span>
                  ))}
                </dd>
              </div>
            )}
          </dl>
        )
      ) : (
        <div className="space-y-2 rounded-md border border-gray-100 p-3">
          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
            {FIELDS.map((f) => (
              <label key={f.key} className="space-y-0.5">
                <span className="text-xs text-gray-600">{f.label}</span>
                <Input
                  type={f.type ?? 'text'}
                  value={draft.text[f.key]}
                  onChange={(e) => setDraft((d) => d && { ...d, text: { ...d.text, [f.key]: e.target.value } })}
                />
              </label>
            ))}
            <label className="space-y-0.5">
              <span className="text-xs text-gray-600">예전 거래건수</span>
              <Input
                inputMode="numeric"
                value={draft.orderCount}
                onChange={(e) => setDraft((d) => d && { ...d, orderCount: e.target.value.replace(/\D/g, '') })}
              />
            </label>
          </div>
          <label className="block space-y-0.5">
            <span className="text-xs text-gray-600">보내는 분 (한 줄에 하나, {CUSTOMER_SENDER_LIMIT}개까지)</span>
            <textarea
              rows={4}
              value={draft.senders}
              onChange={(e) => setDraft((d) => d && { ...d, senders: e.target.value })}
              className="w-full resize-y rounded-md border border-gray-200 px-3 py-2 text-sm outline-none focus:border-gray-400"
            />
          </label>
          {error && <p className="text-sm text-red-600">{error}</p>}
          <div className="flex justify-end gap-2">
            <Button size="sm" variant="outline" disabled={saving} onClick={() => setDraft(null)}>취소</Button>
            <Button size="sm" disabled={saving} onClick={save}>{saving ? '저장 중…' : '저장'}</Button>
          </div>
        </div>
      )}
    </section>
  )
}
