'use client'

import { useId, useState } from 'react'
import { Input } from '@/components/ui/input'
import { isKnownSigungu, sigunguOptions } from '@/data/regions'

interface Props {
  sido: string
  value: string
  onChange: (sigungu: string) => void
}

/**
 * 시군구 검색 선택(#1154). 글자를 넣으면 그 시·도의 온우림 목록을 걸러 보여 주고, 목록 값만 고를 수 있다.
 * 목록에 없는 글자만 남기고 나가면 직전 값으로 되돌린다. 기존 주문의 목록에 없는 값은 그대로 두고 다시 고르라고 안내한다.
 */
export function SigunguCombobox({ sido, value, onChange }: Props) {
  const listId = useId()
  const [query, setQuery] = useState<string | null>(null)
  const [active, setActive] = useState(0)
  const options = sigunguOptions(sido)
  const open = query !== null
  const keyword = (query ?? '').trim()
  const matches = keyword ? options.filter((o) => o.includes(keyword)) : options
  const unknown = !!value && !!sido && !isKnownSigungu(sido, value)

  function pick(sigungu: string) {
    onChange(sigungu)
    setQuery(null)
  }

  function close() {
    // 정확히 목록 이름을 쳤으면 그 값으로, 아니면 직전 값 그대로
    if (keyword && options.includes(keyword)) onChange(keyword)
    setQuery(null)
  }

  return (
    <div className="relative">
      <Input
        aria-label="시군구"
        role="combobox"
        aria-expanded={open}
        aria-controls={listId}
        aria-autocomplete="list"
        className={`w-40 ${unknown ? 'border-red-400' : ''}`}
        placeholder={sido ? '시군구 검색' : '시도 먼저'}
        disabled={!sido}
        value={open ? query : value}
        onFocus={() => { setQuery(''); setActive(0) }}
        onChange={(e) => { setQuery(e.target.value); setActive(0) }}
        onBlur={close}
        onKeyDown={(e) => {
          if (!open) return
          if (e.key === 'ArrowDown') {
            e.preventDefault()
            setActive((i) => Math.min(i + 1, matches.length - 1))
          } else if (e.key === 'ArrowUp') {
            e.preventDefault()
            setActive((i) => Math.max(i - 1, 0))
          } else if (e.key === 'Enter') {
            e.preventDefault()
            if (matches[active]) pick(matches[active])
          } else if (e.key === 'Escape') {
            setQuery(null)
          }
        }}
      />
      {open && (
        <ul
          id={listId}
          role="listbox"
          className="absolute z-20 mt-1 max-h-56 w-40 overflow-y-auto rounded-md border border-gray-200 bg-white py-1 text-sm shadow-md"
        >
          {matches.length === 0 ? (
            <li className="px-2 py-1 text-xs text-gray-400">목록에 없어요</li>
          ) : matches.map((o, i) => (
            <li
              key={o}
              role="option"
              aria-selected={o === value}
              className={`cursor-pointer px-2 py-1 ${i === active ? 'bg-green-50 text-green-700' : ''} ${o === value ? 'font-medium' : ''}`}
              // blur 보다 먼저 고르도록 mousedown
              onMouseDown={(e) => { e.preventDefault(); pick(o) }}
            >
              {o}
            </li>
          ))}
        </ul>
      )}
      {unknown && !open && <p className="mt-1 text-xs text-red-600">목록에 없는 지역이에요. 다시 골라 주세요.</p>}
    </div>
  )
}
