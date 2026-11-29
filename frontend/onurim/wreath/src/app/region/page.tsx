'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import { StepHeader } from '@/components/Header'
import { Chips, Field } from '@/components/Field'
import { RegionPicker } from '@/components/RegionPicker'
import { setDraft } from '@/lib/draft/draftStore'
import { EVENT_KINDS, emptyEvent } from '@/lib/event'
import type { EventKind } from '@/types/wreath'

export default function RegionPage() {
  const router = useRouter()
  const [kind, setKind] = useState<EventKind>('FUNERAL')
  const [sido, setSido] = useState('')
  const [sigungu, setSigungu] = useState('')

  function submit() {
    setDraft({
      event: { ...emptyEvent('REGION'), kind, sido, sigungu },
      vendor: null,
      product: null,
    })
    router.push('/vendors')
  }

  return (
    <>
      <StepHeader title="지역으로 꽃집 찾기" backHref="/" />
      <main className="flex-1 space-y-6 px-5 py-6">
        <Field label="어떤 화환인가요?">
          <Chips label="행사 종류" options={EVENT_KINDS} value={kind} onChange={setKind} />
        </Field>
        <Field label="배송 지역" hint="화환을 받을 장소가 있는 지역을 골라 주세요.">
          <RegionPicker
            sido={sido}
            sigungu={sigungu}
            onChange={(nextSido, nextSigungu) => {
              setSido(nextSido)
              setSigungu(nextSigungu)
            }}
          />
        </Field>
      </main>
      <div className="sticky bottom-0 border-t border-gray-100 bg-white p-4">
        <button
          type="button"
          onClick={submit}
          disabled={!sido || !sigungu}
          className="w-full rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          꽃집 보러가기
        </button>
      </div>
    </>
  )
}
