'use client'

import { useEffect, useState } from 'react'
import { Input } from '@/components/ui/input'
import { fetchCustomers } from '@/lib/api/customerApi'
import { formatPhone } from '@/lib/phone'
import type { AdminCustomerRow } from '@/types/customer'

export interface PickedCustomer {
  id: number
  name: string
}

interface Props {
  brandId: number
  label: string
  placeholder?: string
  onPick: (customer: PickedCustomer) => void
  /** 결과 목록을 입력칸 아래에 띄울지(목록 위 화면) — 다이얼로그 안에서는 false */
  floating?: boolean
}

/** 고객 검색 선택(#1119). 입력을 멈추고 0.3초 뒤 이름·휴대폰·상호로 찾는다 */
export function CustomerPicker({ brandId, label, placeholder = '이름·휴대폰·상호로 검색', onPick, floating = false }: Props) {
  const [keyword, setKeyword] = useState('')
  const [found, setFound] = useState<AdminCustomerRow[] | null>(null)

  useEffect(() => {
    if (keyword.trim().length === 0) return
    let cancelled = false
    const timer = setTimeout(() => {
      fetchCustomers(brandId, { type: 'ALL', segment: 'ALL', keyword, page: 0, size: 8 })
        .then((r) => { if (!cancelled) setFound(r.items) })
        .catch(() => { if (!cancelled) setFound([]) })
    }, 300)
    return () => { cancelled = true; clearTimeout(timer) }
  }, [brandId, keyword])

  return (
    <div className={floating ? 'relative' : ''}>
      <Input
        aria-label={label}
        placeholder={placeholder}
        value={keyword}
        onChange={(e) => { setKeyword(e.target.value); if (!e.target.value.trim()) setFound(null) }}
      />
      {found && keyword.trim() && (
        <ul className={`max-h-48 divide-y overflow-y-auto rounded-md border border-gray-200 bg-white ${floating ? 'absolute z-10 mt-1 w-full shadow' : 'mt-1'}`}>
          {found.length === 0 && <li className="px-3 py-2 text-xs text-gray-500">찾는 고객이 없어요.</li>}
          {found.map((c) => (
            <li key={c.id}>
              <button
                type="button"
                className="w-full px-3 py-2 text-left text-sm hover:bg-gray-50"
                onClick={() => {
                  onPick({ id: c.id, name: c.name })
                  setKeyword('')
                  setFound(null)
                }}
              >
                {c.name} <span className="text-xs text-gray-500">{formatPhone(c.phone)}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
