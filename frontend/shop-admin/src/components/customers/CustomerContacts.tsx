'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import {
  addCustomerContact,
  deleteCustomerContact,
  fetchCustomerContacts,
  updateCustomerContact,
} from '@/lib/api/customerApi'
import { formatPhone, formatPhoneInput } from '@/lib/phone'
import {
  CUSTOMER_CONTACT_LIMIT,
  CUSTOMER_CONTACT_MEMO_MAX,
  CUSTOMER_CONTACT_NAME_MAX,
  type CustomerContact,
} from '@/types/customer'

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

/** 편집 중인 줄: id 가 null 이면 새 연락처 */
interface Draft {
  id: number | null
  name: string
  phone: string
  memo: string
}

const EMPTY: Draft = { id: null, name: '', phone: '', memo: '' }

/**
 * 고객 상세 안의 연락처(#1142). 회사 공용 계정으로 여러 직원이 주문할 때의 담당자·번호를 적어 두면
 * 주문 접수·쇼핑몰 주문서의 주문자 추천에 먼저 보인다. 번호로 고객을 찾거나 합치지 않는다.
 */
export function CustomerContacts({ brandId, customerId }: { brandId: number; customerId: number }) {
  const [items, setItems] = useState<CustomerContact[] | null>(null)
  const [loadError, setLoadError] = useState('')
  const [draft, setDraft] = useState<Draft | null>(null)
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchCustomerContacts(brandId, customerId)
      .then((d) => !cancelled && setItems(d))
      .catch((e) => !cancelled && setLoadError(errorMessage(e, '연락처를 불러오지 못했습니다.')))
    return () => {
      cancelled = true
    }
  }, [brandId, customerId])

  const digits = draft ? draft.phone.replace(/\D/g, '') : ''
  const nameOk = !!draft && draft.name.trim().length > 0 && draft.name.trim().length <= CUSTOMER_CONTACT_NAME_MAX
  const phoneOk = /^0\d{8,10}$/.test(digits)
  const memoOk = !!draft && draft.memo.trim().length <= CUSTOMER_CONTACT_MEMO_MAX
  const canSave = nameOk && phoneOk && memoOk && !saving
  const full = (items?.length ?? 0) >= CUSTOMER_CONTACT_LIMIT

  function startEdit(c: CustomerContact) {
    setFormError('')
    setDraft({ id: c.id, name: c.name, phone: formatPhoneInput(c.phone), memo: c.memo ?? '' })
  }

  function startAdd() {
    setFormError('')
    setDraft(EMPTY)
  }

  async function save() {
    if (!draft || !canSave) return
    setSaving(true)
    setFormError('')
    const body = { name: draft.name.trim(), phone: digits, memo: draft.memo.trim() }
    try {
      if (draft.id === null) {
        const added = await addCustomerContact(brandId, customerId, body)
        setItems((cur) => [...(cur ?? []), added])
      } else {
        const updated = await updateCustomerContact(brandId, customerId, draft.id, body)
        setItems((cur) => (cur ?? []).map((c) => (c.id === updated.id ? updated : c)))
      }
      setDraft(null)
    } catch (e) {
      setFormError(errorMessage(e, '연락처를 저장하지 못했습니다.'))
    } finally {
      setSaving(false)
    }
  }

  async function remove(c: CustomerContact) {
    if (saving || !window.confirm(`${c.name} ${formatPhone(c.phone)} 연락처를 삭제할까요?`)) return
    setSaving(true)
    setFormError('')
    try {
      await deleteCustomerContact(brandId, customerId, c.id)
      setItems((cur) => (cur ?? []).filter((x) => x.id !== c.id))
      if (draft?.id === c.id) setDraft(null)
    } catch (e) {
      setFormError(errorMessage(e, '연락처를 삭제하지 못했습니다.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="space-y-2">
      <div className="flex items-center justify-between">
        <p className="text-sm font-medium">연락처</p>
        {items && draft === null && (
          <Button size="sm" variant="outline" onClick={startAdd} disabled={full || saving}>
            연락처 추가
          </Button>
        )}
      </div>
      <p className="text-xs text-gray-500">
        한 계정으로 여러 직원이 주문할 때 담당자 번호를 적어 두세요. 주문자 추천 목록에 먼저 보여요.
      </p>

      {loadError ? (
        <p className="text-sm text-red-600">{loadError}</p>
      ) : !items ? (
        <Skeleton className="h-12 w-full" />
      ) : (
        <>
          {items.length === 0 && draft === null && <p className="text-sm text-gray-400">등록된 연락처가 없습니다.</p>}
          {items.length > 0 && (
            <ul className="divide-y divide-gray-100 rounded-md border border-gray-100">
              {items.map((c) => (
                <li key={c.id} className="flex items-start justify-between gap-2 px-3 py-2 text-sm">
                  <div className="min-w-0">
                    <p className="font-medium">
                      {c.name} <span className="font-normal text-gray-600">{formatPhone(c.phone)}</span>
                    </p>
                    {c.memo && <p className="truncate text-xs text-gray-500">{c.memo}</p>}
                  </div>
                  <div className="flex shrink-0 gap-1">
                    <Button size="sm" variant="ghost" onClick={() => startEdit(c)} disabled={saving}>
                      수정
                    </Button>
                    <Button size="sm" variant="ghost" className="text-red-600" onClick={() => remove(c)} disabled={saving}>
                      삭제
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
          {full && draft === null && (
            <p className="text-xs text-gray-400">연락처는 {CUSTOMER_CONTACT_LIMIT}개까지 등록할 수 있어요.</p>
          )}

          {draft !== null && (
            <div className="space-y-2 rounded-md border border-gray-100 p-3">
              <div className="flex gap-2">
                <Input
                  aria-label="연락처 이름"
                  placeholder="이름 (예: 김대리)"
                  value={draft.name}
                  maxLength={CUSTOMER_CONTACT_NAME_MAX}
                  onChange={(e) => setDraft({ ...draft, name: e.target.value })}
                />
                <Input
                  aria-label="연락처 전화번호"
                  placeholder="010-0000-0000"
                  inputMode="numeric"
                  value={draft.phone}
                  onChange={(e) => setDraft({ ...draft, phone: formatPhoneInput(e.target.value) })}
                />
              </div>
              <Input
                aria-label="연락처 메모"
                placeholder="메모 (선택, 예: 총무팀)"
                value={draft.memo}
                maxLength={CUSTOMER_CONTACT_MEMO_MAX}
                onChange={(e) => setDraft({ ...draft, memo: e.target.value })}
              />
              {draft.phone && !phoneOk && <p className="text-xs text-red-600">전화번호를 확인해 주세요.</p>}
              {formError && <p className="text-sm text-red-600">{formError}</p>}
              <div className="flex gap-2">
                <Button size="sm" onClick={save} disabled={!canSave}>
                  {saving ? '저장 중…' : draft.id === null ? '추가' : '저장'}
                </Button>
                <Button size="sm" variant="outline" onClick={() => setDraft(null)} disabled={saving}>
                  취소
                </Button>
              </div>
            </div>
          )}
          {draft === null && formError && <p className="text-sm text-red-600">{formError}</p>}
        </>
      )}
    </section>
  )
}
