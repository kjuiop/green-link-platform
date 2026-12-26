'use client'

import { Suspense, useState } from 'react'
import { useRouter, useSearchParams } from 'next/navigation'
import { BottomBar } from '@/components/BottomBar'
import { StepHeader } from '@/components/Header'
import { Chips, Field } from '@/components/Field'
import { RegionPicker } from '@/components/RegionPicker'
import { setDraft } from '@/lib/draft/draftStore'
import { EVENT_KINDS, emptyEvent } from '@/lib/event'
import type { EventKind } from '@/types/wreath'

interface RegionInitial {
  kind: EventKind
  sido: string
  sigungu: string
}

const EMPTY: RegionInitial = { kind: 'FUNERAL', sido: '', sigungu: '' }

/** 지역 페이지의 [꽃집 보기]가 `?kind=&sido=&sigungu=` 로 미리 채워 연다. 정적 HTML 은 빈 폼. */
export default function RegionPage() {
  return (
    <Suspense fallback={<RegionForm initial={EMPTY} />}>
      <RegionFromQuery />
    </Suspense>
  )
}

function RegionFromQuery() {
  const params = useSearchParams()
  const kindParam = params.get('kind')
  const initial: RegionInitial = {
    kind: EVENT_KINDS.find((k) => k.value === kindParam)?.value ?? EMPTY.kind,
    sido: (params.get('sido') ?? '').slice(0, 20),
    sigungu: (params.get('sigungu') ?? '').slice(0, 30),
  }
  if (!initial.sido) initial.sigungu = ''
  return <RegionForm key={`${initial.kind}|${initial.sido}|${initial.sigungu}`} initial={initial} />
}

function RegionForm({ initial }: { initial: RegionInitial }) {
  const router = useRouter()
  const [kind, setKind] = useState<EventKind>(initial.kind)
  const [sido, setSido] = useState(initial.sido)
  const [sigungu, setSigungu] = useState(initial.sigungu)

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
      <main className="flex-1 space-y-6 px-5 py-6 lg:space-y-7 lg:py-8">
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
      <BottomBar>
        <button
          type="button"
          onClick={submit}
          disabled={!sido || !sigungu}
          className="w-full rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          꽃집 보러가기
        </button>
      </BottomBar>
    </>
  )
}
