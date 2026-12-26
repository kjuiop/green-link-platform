'use client'

import { useEffect, useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { ApiError } from '@/lib/api/client'
import { findCustomerDuplicates, registerCustomer, updateCustomerProfile } from '@/lib/api/customerApi'
import { fetchCustomerPointRate, updateCustomerPointRate } from '@/lib/api/pointApi'
import { parseRate } from '@/types/point'
import { AddressSearchButton } from '@/components/common/AddressSearchButton'
import { formatPhone, formatPhoneInput } from '@/lib/phone'
import {
  CASH_RECEIPT_TYPE_LABEL,
  CUSTOMER_FIELD_MAX,
  CUSTOMER_SEGMENT_LABEL,
  CUSTOMER_SEGMENTS,
  type AdminCustomerDetail,
  type CashReceiptType,
  type CustomerDuplicateItem,
  type CustomerProfileInput,
  type CustomerSegment,
} from '@/types/customer'
import { PAYMENT_TERMS_LABEL, SELECTABLE_PAYMENT_TERMS, type PaymentTerms } from '@/types/order'

const SELECT_CLASS = 'h-8 w-full rounded-md border border-gray-200 bg-white px-2 text-sm'
const PHONE_RE = /^0\d{8,10}$/
const MOBILE_RE = /^01\d{8,9}$/
const CASH_RECEIPT_TYPES: CashReceiptType[] = ['INCOME_DEDUCTION', 'EXPENSE_PROOF']

function digits(v: string): string {
  return v.replace(/\D/g, '')
}

function formatBizNo(v: string | null): string {
  if (!v) return ''
  const m = v.match(/^(\d{3})(\d{2})(\d{5})$/)
  return m ? `${m[1]}-${m[2]}-${m[3]}` : v
}

function initial(detail: AdminCustomerDetail | null): CustomerProfileInput {
  if (!detail) {
    return {
      phone: '', name: '', segment: 'PERSONAL', companyName: '', contactName: '', bizNo: '', email: '', paymentTerms: null,
      postalCode: '', bizAddress: '', bizAddressDetail: '', bizType: '', bizItem: '', cashReceiptType: null, cashReceiptNumber: '',
    }
  }
  const p = detail.profile
  return {
    name: detail.name,
    // 화원은 #1138 에서 없어졌다 — 기업으로 보여 주고 저장하면 기업이 된다
    segment: p.segment === 'FLORIST' ? 'BUSINESS' : p.segment,
    companyName: p.companyName ?? '',
    contactName: p.contactName ?? '',
    bizNo: formatBizNo(p.bizNo),
    email: p.email ?? '',
    paymentTerms: p.paymentTerms,
    postalCode: p.postalCode ?? '',
    bizAddress: p.bizAddress ?? '',
    bizAddressDetail: p.bizAddressDetail ?? '',
    bizType: p.bizType ?? '',
    bizItem: p.bizItem ?? '',
    cashReceiptType: p.cashReceiptType,
    cashReceiptNumber: p.cashReceiptType === 'EXPENSE_PROOF'
      ? formatBizNo(p.cashReceiptNumber)
      : p.cashReceiptNumber ? formatPhone(p.cashReceiptNumber) : '',
  }
}

/** 계산서 발행에 필요한데 비어 있는 항목 이름 */
function missingInvoiceFields(f: CustomerProfileInput): string[] {
  const missing: string[] = []
  if (!f.companyName.trim()) missing.push('회사명')
  if (!f.bizNo.trim()) missing.push('사업자번호')
  if (!f.bizAddress.trim()) missing.push('사업장주소')
  if (!f.bizType.trim()) missing.push('업태')
  if (!f.bizItem.trim()) missing.push('종목')
  if (!f.email.trim()) missing.push('이메일')
  return missing
}

/** 입력 오류 문구(없으면 null). 서버도 같은 규칙으로 다시 검사한다 */
function validate(f: CustomerProfileInput, creating: boolean, member: boolean): string | null {
  if (creating && !PHONE_RE.test(digits(f.phone ?? ''))) return '전화번호를 확인해 주세요. (0으로 시작하는 9~11자리, 유선 가능)'
  if (!member && (!f.name.trim() || f.name.trim().length > CUSTOMER_FIELD_MAX.name)) return '이름을 1~50자로 입력해 주세요.'
  if (f.companyName.trim().length > CUSTOMER_FIELD_MAX.companyName) return '회사명은 100자까지예요.'
  if (f.contactName.trim().length > CUSTOMER_FIELD_MAX.contactName) return '담당자는 50자까지예요.'
  if (f.bizNo.trim() && !/^\d{10}$/.test(f.bizNo.replace(/[\s-]/g, ''))) return '사업자번호는 숫자 10자리예요.'
  const mail = f.email.trim()
  if (mail && (mail.length > CUSTOMER_FIELD_MAX.email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(mail))) return '이메일 형식을 확인해 주세요.'
  if (f.postalCode.trim() && !/^\d{5}$/.test(f.postalCode.trim())) return '우편번호는 숫자 5자리예요.'
  if (f.bizAddress.trim().length > CUSTOMER_FIELD_MAX.bizAddress) return '사업장주소는 200자까지예요.'
  if (f.bizAddressDetail.trim().length > CUSTOMER_FIELD_MAX.bizAddressDetail) return '상세주소는 100자까지예요.'
  if (f.bizType.trim().length > CUSTOMER_FIELD_MAX.bizType) return '업태는 50자까지예요.'
  if (f.bizItem.trim().length > CUSTOMER_FIELD_MAX.bizItem) return '종목은 50자까지예요.'
  if (f.paymentTerms === 'CASH_RECEIPT') {
    if (!f.cashReceiptType) return '현금영수증 구분(소득공제·지출증빙)을 골라 주세요.'
    const n = f.cashReceiptNumber.replace(/[\s-]/g, '')
    if (n && f.cashReceiptType === 'INCOME_DEDUCTION' && !MOBILE_RE.test(n)) return '소득공제는 휴대폰 번호를 입력해 주세요.'
    if (n && f.cashReceiptType === 'EXPENSE_PROOF' && !/^\d{10}$/.test(n)) return '지출증빙은 사업자번호 10자리를 입력해 주세요.'
  }
  return null
}

interface Props {
  brandId: number
  /** null 이면 등록, 있으면 그 고객 수정 */
  detail: AdminCustomerDetail | null
  onClose: () => void
  onSaved: (saved: AdminCustomerDetail) => void
  /** 중복 안내에서 기존 고객을 고를 때 */
  onOpenExisting: (customerId: number) => void
}

/**
 * 고객 등록·거래처 정보 수정(#1095). 열 때마다 새로 마운트해 초기값을 잡는다(부모가 key 로).
 * 등록 전 같은 전화번호(등록 불가)·같은 사업자번호(경고 후 선택)를 찾는다. 주소 동일은 보지 않는다.
 */
export function CustomerProfileDialog({ brandId, detail, onClose, onSaved, onOpenExisting }: Props) {
  const creating = detail === null
  const member = detail?.type === 'MEMBER'
  const [form, setForm] = useState<CustomerProfileInput>(() => initial(detail))
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const [samePhone, setSamePhone] = useState<CustomerDuplicateItem | null>(null)
  const [sameBiz, setSameBiz] = useState<CustomerDuplicateItem[]>([])
  /** 같은 사업자번호 경고를 본 뒤 "새로 등록·그대로 저장"을 고른 사업자번호 */
  const [acknowledgedBiz, setAcknowledgedBiz] = useState<string | null>(null)
  /** 기본 적립률(#1207) — 빈 값 = 미설정. 수정은 불러온 뒤에만(덮어쓰기 방지) */
  const [rateInput, setRateInput] = useState('')
  const [savedRate, setSavedRate] = useState<number | null>(null)
  const [rateLoaded, setRateLoaded] = useState(creating)
  const detailId = detail?.id ?? null

  useEffect(() => {
    if (detailId === null) return
    let cancelled = false
    fetchCustomerPointRate(brandId, detailId)
      .then((r) => {
        if (cancelled) return
        setSavedRate(r.rate)
        setRateInput(r.rate == null ? '' : String(r.rate))
        setRateLoaded(true)
      })
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [brandId, detailId])

  const business = form.segment !== 'PERSONAL'
  const invoiceMissing = missingInvoiceFields(form)
  /** 6종 + 저장돼 있던 이전 값(있으면 그대로 둘 수 있게) */
  const savedTerms = detail?.profile.paymentTerms ?? null
  const termOptions: PaymentTerms[] = savedTerms && !SELECTABLE_PAYMENT_TERMS.includes(savedTerms)
    ? [...SELECTABLE_PAYMENT_TERMS, savedTerms]
    : SELECTABLE_PAYMENT_TERMS

  /** 현금영수증 구분을 바꾸면 번호를 비우고, 지출증빙은 고객 사업자번호를 미리 채운다 */
  function chooseCashReceipt(t: CashReceiptType) {
    setForm((f) => (f.cashReceiptType === t ? f : {
      ...f,
      cashReceiptType: t,
      cashReceiptNumber: t === 'EXPENSE_PROOF' ? f.bizNo : '',
    }))
    setError('')
  }

  function set<K extends keyof CustomerProfileInput>(key: K, value: CustomerProfileInput[K]) {
    setForm((f) => ({ ...f, [key]: value }))
    setError('')
    if (key === 'phone') setSamePhone(null)
    if (key === 'bizNo') setSameBiz([])
  }

  async function submit() {
    if (saving) return
    const problem = validate(form, creating, member)
    if (problem) {
      setError(problem)
      return
    }
    const rate = parseRate(rateInput)
    if (rate === undefined) {
      setError('기본 적립률은 0~100 사이, 소수 둘째 자리까지 입력해 주세요.')
      return
    }
    setSaving(true)
    setError('')
    try {
      const biz = digits(form.bizNo)
      const bizChanged = biz !== '' && biz !== (detail?.profile.bizNo ?? '')
      if (creating || (bizChanged && acknowledgedBiz !== biz)) {
        const found = await findCustomerDuplicates(brandId, creating ? digits(form.phone ?? '') : '', bizChanged ? biz : '')
        if (creating && found.samePhone) {
          setSamePhone(found.samePhone)
          return
        }
        const others = found.sameBizNo.filter((c) => c.id !== detail?.id)
        if (others.length > 0 && acknowledgedBiz !== biz) {
          setSameBiz(others)
          return
        }
      }
      const body: CustomerProfileInput = { ...form, phone: creating ? digits(form.phone ?? '') : undefined }
      const saved = creating ? await registerCustomer(brandId, body) : await updateCustomerProfile(brandId, detail.id, body)
      if (rateLoaded && rate !== savedRate) {
        try {
          await updateCustomerPointRate(brandId, saved.id, rate)
        } catch (e) {
          window.alert(`고객 정보는 저장했지만 기본 적립률을 저장하지 못했어요.\n${e instanceof Error ? e.message : ''}`)
        }
      }
      onSaved(saved)
    } catch (e) {
      if (e instanceof ApiError && e.code === 'SHOP_CUSTOMER_004') {
        setError('그 사이 같은 전화번호 고객이 생겼어요. 고객 목록에서 찾아 주세요.')
      } else {
        setError(e instanceof Error ? e.message : '저장하지 못했습니다.')
      }
    } finally {
      setSaving(false)
    }
  }

  function registerAnyway() {
    setAcknowledgedBiz(digits(form.bizNo))
    setSameBiz([])
  }

  return (
    <Dialog.Root open onOpenChange={(next) => { if (!next) onClose() }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
        <Dialog.Popup className="fixed inset-0 z-[60] flex flex-col bg-white shadow-xl sm:inset-auto sm:top-1/2 sm:left-1/2 sm:max-h-[92vh] sm:w-[calc(100%-2rem)] sm:max-w-lg sm:-translate-x-1/2 sm:-translate-y-1/2 sm:rounded-lg">
          <div className="border-b border-gray-100 px-4 py-3">
            <Dialog.Title className="text-base font-semibold">{creating ? '고객 등록' : `고객 정보 수정 · ${detail.name}`}</Dialog.Title>
            <Dialog.Description className="text-xs text-gray-400">
              {creating ? '유선 번호도 등록할 수 있어요. 같은 번호로 들어온 주문은 이 고객에 연결돼요.' : '전화번호는 바꾸지 않아요.'}
            </Dialog.Description>
          </div>

          <div className="min-h-0 flex-1 space-y-3 overflow-y-auto px-4 py-3 text-sm">
            <div className="space-y-1">
              <span className="text-xs font-medium text-gray-600">구분</span>
              <div className="flex gap-1.5">
                {CUSTOMER_SEGMENTS.map((s) => (
                  <button
                    key={s}
                    type="button"
                    aria-pressed={form.segment === s}
                    onClick={() => set('segment', s as CustomerSegment)}
                    className={`rounded-full border px-3 py-1 text-xs ${
                      form.segment === s ? 'border-green-600 bg-green-50 text-green-700' : 'border-gray-200 text-gray-600'
                    }`}
                  >
                    {CUSTOMER_SEGMENT_LABEL[s].label}
                  </button>
                ))}
              </div>
            </div>

            {creating ? (
              <label className="block space-y-1">
                <span className="text-xs font-medium text-gray-600">전화번호*</span>
                <Input aria-label="전화번호" placeholder="010-0000-0000 / 02-000-0000" value={form.phone ?? ''}
                  onChange={(e) => set('phone', formatPhoneInput(e.target.value))} />
              </label>
            ) : (
              <p className="text-xs text-gray-500">전화번호 {formatPhone(detail.phone)}</p>
            )}

            {samePhone && (
              <div className="rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
                이미 등록된 전화번호예요 · {samePhone.name}{samePhone.companyName ? ` (${samePhone.companyName})` : ''}
                <Button size="sm" variant="outline" className="ml-2" onClick={() => onOpenExisting(samePhone.id)}>이 고객 보기</Button>
              </div>
            )}

            <label className="block space-y-1">
              <span className="text-xs font-medium text-gray-600">{form.segment === 'PERSONAL' ? '이름*' : '거래처명*'}</span>
              <Input aria-label="이름" value={form.name} disabled={member} onChange={(e) => set('name', e.target.value)} />
              {member && <span className="text-xs text-gray-400">회원은 가입한 이름을 써요</span>}
            </label>

            {business && (
              <section className="space-y-3 rounded-md border border-gray-100 bg-gray-50/60 p-3">
                <p className="text-xs font-medium text-gray-600">사업자 정보 (계산서용)</p>
                <div className="grid gap-3 sm:grid-cols-2">
                  <label className="block space-y-1">
                    <span className="text-xs font-medium text-gray-600">회사명</span>
                    <Input aria-label="회사명" value={form.companyName} onChange={(e) => set('companyName', e.target.value)} />
                  </label>
                  <label className="block space-y-1">
                    <span className="text-xs font-medium text-gray-600">담당자</span>
                    <Input aria-label="담당자" value={form.contactName} onChange={(e) => set('contactName', e.target.value)} />
                  </label>
                  <label className="block space-y-1">
                    <span className="text-xs font-medium text-gray-600">사업자번호</span>
                    <Input aria-label="사업자번호" placeholder="000-00-00000" value={form.bizNo} onChange={(e) => set('bizNo', e.target.value)} />
                  </label>
                  <label className="block space-y-1">
                    <span className="text-xs font-medium text-gray-600">이메일 (계산서 수신)</span>
                    <Input aria-label="이메일" type="email" value={form.email} onChange={(e) => set('email', e.target.value)} />
                  </label>
                  <div className="space-y-1 sm:col-span-2">
                    <span className="text-xs font-medium text-gray-600">사업장주소</span>
                    <div className="flex items-center gap-2">
                      <Input aria-label="우편번호" placeholder="우편번호" inputMode="numeric" className="w-24"
                        value={form.postalCode} onChange={(e) => set('postalCode', e.target.value)} />
                      <AddressSearchButton onSelect={({ postalCode, address }) => {
                        setForm((f) => ({ ...f, postalCode, bizAddress: address }))
                        setError('')
                      }} />
                    </div>
                    <Input aria-label="사업장주소" placeholder="주소" value={form.bizAddress}
                      onChange={(e) => set('bizAddress', e.target.value)} />
                    <Input aria-label="상세주소" placeholder="상세주소 (동·호수 등)" value={form.bizAddressDetail}
                      onChange={(e) => set('bizAddressDetail', e.target.value)} />
                  </div>
                  <label className="block space-y-1">
                    <span className="text-xs font-medium text-gray-600">업태</span>
                    <Input aria-label="업태" placeholder="예) 도소매" value={form.bizType} onChange={(e) => set('bizType', e.target.value)} />
                  </label>
                  <label className="block space-y-1">
                    <span className="text-xs font-medium text-gray-600">종목</span>
                    <Input aria-label="종목" placeholder="예) 화훼" value={form.bizItem} onChange={(e) => set('bizItem', e.target.value)} />
                  </label>
                </div>
              </section>
            )}

            <div className="space-y-2">
              <label className="block space-y-1">
                <span className="text-xs font-medium text-gray-600">기본 결제조건</span>
                <select aria-label="기본 결제조건" className={SELECT_CLASS} value={form.paymentTerms ?? ''}
                  onChange={(e) => set('paymentTerms', (e.target.value || null) as PaymentTerms | null)}>
                  <option value="">정하지 않음</option>
                  {termOptions.map((t) => <option key={t} value={t}>{PAYMENT_TERMS_LABEL[t]}</option>)}
                </select>
              </label>

              {form.paymentTerms === 'CASH_RECEIPT' && (
                <div className="space-y-2 rounded-md border border-gray-100 p-3">
                  <div className="flex gap-1.5" role="radiogroup" aria-label="현금영수증 구분">
                    {CASH_RECEIPT_TYPES.map((t) => (
                      <button
                        key={t}
                        type="button"
                        role="radio"
                        aria-checked={form.cashReceiptType === t}
                        onClick={() => chooseCashReceipt(t)}
                        className={`rounded-full border px-3 py-1 text-xs ${
                          form.cashReceiptType === t ? 'border-green-600 bg-green-50 text-green-700' : 'border-gray-200 text-gray-600'
                        }`}
                      >
                        {CASH_RECEIPT_TYPE_LABEL[t]}
                      </button>
                    ))}
                  </div>
                  {form.cashReceiptType && (
                    <label className="block space-y-1">
                      <span className="text-xs font-medium text-gray-600">
                        {form.cashReceiptType === 'INCOME_DEDUCTION' ? '휴대폰번호' : '사업자등록번호'}
                      </span>
                      <Input
                        aria-label="현금영수증 번호"
                        inputMode="numeric"
                        placeholder={form.cashReceiptType === 'INCOME_DEDUCTION' ? '010-0000-0000' : '000-00-00000'}
                        value={form.cashReceiptNumber}
                        onChange={(e) => set('cashReceiptNumber', form.cashReceiptType === 'INCOME_DEDUCTION'
                          ? formatPhoneInput(e.target.value) : e.target.value)}
                      />
                    </label>
                  )}
                  <p className="text-xs text-gray-400">발급은 아직 자동으로 되지 않아요. 발급 시스템 연동 후 이 번호로 발급해요.</p>
                </div>
              )}

              {form.paymentTerms === 'TAX_INVOICE' && invoiceMissing.length > 0 && (
                <p className="rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-800">
                  {business
                    ? `계산서 발행에 필요한 정보가 비어 있어요: ${invoiceMissing.join(', ')}`
                    : '계산서는 기업 고객 정보로 발행해요. 구분을 [기업]으로 바꾸고 사업자 정보를 입력해 주세요.'}
                </p>
              )}

              {form.paymentTerms === 'CARD' && (
                <p className="rounded-md bg-gray-50 px-3 py-2 text-xs text-gray-500">
                  카드번호·유효기간 등은 여기에 저장하지 않아요. 결제할 때 결제사 보안 결제창에서 입력해요. (연동 예정)
                </p>
              )}

              <p className="text-xs text-gray-400">주문 접수 때 기본값으로 불러와요. 골라도 입금 완료로 처리되지 않아요.</p>
            </div>

            <label className="block space-y-1">
              <span className="text-xs font-medium text-gray-600">기본 적립률 (%)</span>
              <div className="flex items-center gap-2">
                <Input
                  aria-label="기본 적립률"
                  inputMode="decimal"
                  placeholder="미설정"
                  className="w-28"
                  value={rateInput}
                  disabled={!rateLoaded}
                  onChange={(e) => { setRateInput(e.target.value.replace(/[^\d.]/g, '')); setError('') }}
                />
                <span className="text-xs text-gray-400">비우면 브랜드 기본 적립률 사용(미설정이면 0%), 0~100</span>
              </div>
              <span className="block text-xs text-gray-400">
                상품별 적립률이 없는 상품·직접 입력 상품에 적용해요. 바꿔도 이미 적립된 주문은 그대로예요.
              </span>
            </label>

            {sameBiz.length > 0 && (
              <div className="space-y-2 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
                <p>같은 사업자번호 고객이 있어요. 기존 고객을 쓰거나 그래도 새로 저장할 수 있어요.</p>
                <ul className="space-y-1">
                  {sameBiz.map((c) => (
                    <li key={c.id} className="flex items-center justify-between gap-2">
                      <span className="min-w-0 truncate">
                        {c.name}{c.companyName ? ` (${c.companyName})` : ''} · {formatPhone(c.phone)}
                      </span>
                      <Button size="sm" variant="outline" onClick={() => onOpenExisting(c.id)}>기존 고객 사용</Button>
                    </li>
                  ))}
                </ul>
                <Button size="sm" variant="outline" onClick={registerAnyway}>{creating ? '그래도 새로 등록' : '그래도 저장'}</Button>
              </div>
            )}

            {error && <p className="text-sm text-red-600">{error}</p>}
          </div>

          <div className="flex justify-end gap-2 border-t border-gray-100 px-4 py-3">
            <Button size="sm" variant="outline" onClick={onClose}>닫기</Button>
            <Button size="sm" disabled={saving || samePhone !== null || sameBiz.length > 0} onClick={submit}>
              {saving ? '저장 중…' : creating ? '등록' : '저장'}
            </Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
