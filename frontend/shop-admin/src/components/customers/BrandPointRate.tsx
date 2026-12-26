'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { fetchBrandPointRate, updateBrandPointRate } from '@/lib/api/pointApi'
import { parseRate } from '@/types/point'

/**
 * 브랜드 기본 적립률(#1213) — 고객 기본 적립률이 미설정인 고객에 쓴다. 미설정이면 0%.
 * 바꿔도 이미 적립된 주문은 그대로(소급 없음).
 */
export function BrandPointRate({ brandId, onChange }: { brandId: number; onChange: (rate: number | null) => void }) {
  const [rate, setRate] = useState<number | null | undefined>(undefined)
  const [editing, setEditing] = useState(false)
  const [input, setInput] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchBrandPointRate(brandId)
      .then((r) => {
        if (cancelled) return
        setRate(r.rate)
        onChange(r.rate)
      })
      .catch(() => {})
    return () => {
      cancelled = true
    }
    // onChange 는 부모 setState — 브랜드가 바뀔 때만 다시 읽는다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [brandId])

  async function save() {
    const next = parseRate(input)
    if (next === undefined) {
      setError('0~100 사이, 소수 둘째 자리까지 입력해 주세요.')
      return
    }
    setSaving(true)
    setError('')
    try {
      const r = await updateBrandPointRate(brandId, next)
      setRate(r.rate)
      onChange(r.rate)
      setEditing(false)
    } catch (e) {
      setError(e instanceof Error ? e.message : '저장하지 못했습니다.')
    } finally {
      setSaving(false)
    }
  }

  if (rate === undefined) return null
  return (
    <div className="flex flex-wrap items-center gap-2 text-xs text-gray-600" aria-label="브랜드 기본 적립률">
      <span className="font-medium">브랜드 기본 적립률</span>
      {editing ? (
        <>
          <Input
            aria-label="브랜드 기본 적립률 입력"
            inputMode="decimal"
            placeholder="미설정"
            className="h-7 w-20"
            value={input}
            onChange={(e) => { setInput(e.target.value.replace(/[^\d.]/g, '')); setError('') }}
          />
          <span>%</span>
          <Button size="sm" disabled={saving} onClick={save}>{saving ? '저장 중…' : '저장'}</Button>
          <Button size="sm" variant="outline" onClick={() => setEditing(false)}>취소</Button>
        </>
      ) : (
        <>
          <span className={rate == null ? 'text-gray-400' : 'font-semibold text-gray-900'}>
            {rate == null ? '미설정(0%)' : `${rate}%`}
          </span>
          <Button size="sm" variant="outline" onClick={() => { setInput(rate == null ? '' : String(rate)); setEditing(true) }}>
            변경
          </Button>
        </>
      )}
      <span className="text-gray-400">고객 기본 적립률을 정하지 않은 고객에 적용돼요. 비우면 미설정(0%)이에요.</span>
      {error && <span className="text-red-600">{error}</span>}
    </div>
  )
}
