'use client'

import { useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { fetchBusinessInfo, saveBusinessInfo } from '@/lib/api/invoiceApi'
import type { BusinessInfoInput } from '@/types/invoice'

const FIELDS: { key: keyof BusinessInfoInput; label: string; placeholder?: string; max: number }[] = [
  { key: 'businessName', label: '상호', max: 50 },
  { key: 'ownerName', label: '대표자', max: 50 },
  { key: 'bizNo', label: '사업자번호', placeholder: '123-45-67890', max: 12 },
  { key: 'phone', label: '전화', placeholder: '02-123-4567', max: 13 },
  { key: 'address', label: '주소', max: 200 },
  { key: 'bankName', label: '입금 은행', max: 30 },
  { key: 'bankAccount', label: '계좌번호', max: 50 },
  { key: 'accountHolder', label: '예금주', max: 50 },
]

const EMPTY: BusinessInfoInput = {
  businessName: null, ownerName: null, bizNo: null, address: null, phone: null,
  bankName: null, bankAccount: null, accountHolder: null,
}

function bizNoText(v: string | null) {
  return v && v.length === 10 ? `${v.slice(0, 3)}-${v.slice(3, 5)}-${v.slice(5)}` : v ?? ''
}

/** 브랜드 사업체 정보(#1121) — 월말 청구서 공급자 칸에 찍힌다 */
export function BusinessInfoDialog({ brandId, brandName, disabled }: { brandId: number; brandName: string; disabled?: boolean }) {
  const [open, setOpen] = useState(false)
  const [values, setValues] = useState<BusinessInfoInput>(EMPTY)
  const [loading, setLoading] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [saved, setSaved] = useState(false)

  async function start() {
    setOpen(true)
    setError('')
    setSaved(false)
    setLoading(true)
    try {
      const info = await fetchBusinessInfo(brandId)
      setValues({
        businessName: info.businessName, ownerName: info.ownerName, bizNo: bizNoText(info.bizNo), address: info.address,
        phone: info.phone, bankName: info.bankName, bankAccount: info.bankAccount, accountHolder: info.accountHolder,
      })
    } catch (e) {
      setError(e instanceof Error ? e.message : '사업체 정보를 불러오지 못했습니다.')
    } finally {
      setLoading(false)
    }
  }

  async function save() {
    setBusy(true)
    setError('')
    try {
      const trimmed = Object.fromEntries(
        Object.entries(values).map(([k, v]) => [k, typeof v === 'string' && v.trim() ? v.trim() : null]),
      ) as BusinessInfoInput
      const info = await saveBusinessInfo(brandId, trimmed)
      setValues({ ...trimmed, bizNo: bizNoText(info.bizNo) })
      setSaved(true)
    } catch (e) {
      setError(e instanceof Error ? e.message : '사업체 정보를 저장하지 못했습니다.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <Button size="sm" variant="outline" disabled={disabled} onClick={() => void start()}>사업체 정보</Button>
      <Dialog.Root open={open} onOpenChange={(next) => { if (!next && !busy) setOpen(false) }}>
        <Dialog.Portal>
          <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
          <Dialog.Popup className="fixed top-1/2 left-1/2 z-[60] flex max-h-[90vh] w-[calc(100%-2rem)] max-w-lg -translate-x-1/2 -translate-y-1/2 flex-col rounded-lg bg-white p-4 shadow-xl">
            <Dialog.Title className="text-base font-semibold">{brandName} 사업체 정보</Dialog.Title>
            <Dialog.Description className="mt-1 text-xs text-gray-500">
              월말 청구서 공급자 칸과 입금 계좌에 찍혀요. 비워 둔 칸은 청구서에 나오지 않아요.
            </Dialog.Description>
            <div className="mt-3 grid flex-1 grid-cols-1 gap-2 overflow-y-auto sm:grid-cols-2">
              {FIELDS.map((f) => (
                <label key={f.key} className={`space-y-1 text-sm ${f.key === 'address' ? 'sm:col-span-2' : ''}`}>
                  <span className="text-xs text-gray-600">{f.label}</span>
                  <Input
                    aria-label={f.label}
                    disabled={loading || busy}
                    maxLength={f.max}
                    placeholder={f.placeholder}
                    value={values[f.key] ?? ''}
                    onChange={(e) => { setValues({ ...values, [f.key]: e.target.value }); setSaved(false) }}
                  />
                </label>
              ))}
            </div>
            {error && <p className="mt-2 text-xs text-red-600">{error}</p>}
            {saved && <p className="mt-2 text-xs text-green-700">저장했어요.</p>}
            <div className="mt-3 flex justify-end gap-2">
              <Button variant="outline" size="sm" disabled={busy} onClick={() => setOpen(false)}>닫기</Button>
              <Button size="sm" disabled={loading || busy} onClick={() => void save()}>{busy ? '저장 중…' : '저장'}</Button>
            </div>
          </Dialog.Popup>
        </Dialog.Portal>
      </Dialog.Root>
    </>
  )
}
