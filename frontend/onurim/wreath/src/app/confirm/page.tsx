'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import { Info } from 'lucide-react'
import { BottomBar } from '@/components/BottomBar'
import { StepHeader } from '@/components/Header'
import { Chips, Field, inputClass } from '@/components/Field'
import { RegionPicker } from '@/components/RegionPicker'
import { DraftGate } from '@/components/DraftGate'
import { patchDraft, useDraft } from '@/lib/draft/draftStore'
import { EVENT_KINDS, computeMissing } from '@/lib/event'
import type { EventInfo, MissingField } from '@/types/wreath'

function ConfirmForm({ initial }: { initial: EventInfo }) {
  const router = useRouter()
  const [form, setForm] = useState<EventInfo>(initial)
  const [submitted, setSubmitted] = useState(false)
  const reorder = useDraft().reorder === true

  const isManual = initial.source === 'MANUAL'
  const needsAttention = (field: MissingField, value: string) => initial.missingFields.includes(field) && !value.trim()

  function update(patch: Partial<EventInfo>) {
    setForm((current) => ({ ...current, ...patch }))
  }

  const errors = {
    venueName: form.venueName.trim() ? '' : '장소 이름을 입력해 주세요.',
    region: form.sido && form.sigungu ? '' : '시/도와 시/군/구를 골라 주세요.',
  }
  const hasError = !!errors.venueName || !!errors.region

  function submit() {
    setSubmitted(true)
    if (hasError) return
    const event = { ...form, missingFields: computeMissing(form) }
    if (reorder && form.sido === initial.sido && form.sigungu === initial.sigungu) {
      patchDraft({ event, reorder: false })
      router.push('/order')
      return
    }
    patchDraft({ event, vendor: null, product: null, vendorChat: null, reorder: false })
    router.push('/vendors')
  }

  return (
    <>
      <StepHeader title="행사 정보 확인" backHref="/" step={1} />
      <main className="flex-1 space-y-5 px-5 py-6 lg:space-y-7 lg:py-8">
        {reorder ? (
          <div className="flex items-start gap-2 rounded-2xl bg-gray-50 p-4 text-sm text-gray-700 lg:text-base">
            <Info className="mt-0.5 size-4 shrink-0" aria-hidden />
            <p>지난 주문의 꽃집과 상품을 담아 두었어요. 이번 행사 정보만 확인하면 바로 주문서로 넘어가요.</p>
          </div>
        ) : initial.source === 'PASTE' ? (
          <div className="flex items-start gap-2 rounded-2xl bg-gray-50 p-4 text-sm text-gray-700 lg:text-base">
            <Info className="mt-0.5 size-4 shrink-0" aria-hidden />
            <p>
              붙여넣은 내용에서 읽어 온 정보예요.
              {initial.missingFields.length > 0 && ' 노란색으로 표시된 항목은 직접 채워 주세요.'}
            </p>
          </div>
        ) : (
          <p className="text-sm text-gray-500 lg:text-base">장소와 일시를 직접 입력해 주세요. 주변 꽃집을 찾는 데 쓰여요.</p>
        )}

        <Field label="행사 종류">
          <Chips label="행사 종류" options={EVENT_KINDS} value={form.kind} onChange={(kind) => update({ kind })} />
        </Field>

        <Field
          label={form.kind === 'FUNERAL' ? '장례식장' : '행사 장소'}
          attention={needsAttention('venueName', form.venueName)}
          error={submitted ? errors.venueName : ''}
        >
          <input
            value={form.venueName}
            onChange={(e) => update({ venueName: e.target.value })}
            placeholder={form.kind === 'FUNERAL' ? '예) 서울아산병원 장례식장 특실 3호' : '예) 더채플앤호텔 3층 그랜드홀'}
            className={inputClass}
          />
        </Field>

        <Field label="주소" attention={needsAttention('address', form.address)}>
          <input
            value={form.address}
            onChange={(e) => update({ address: e.target.value })}
            placeholder="도로명 주소"
            className={inputClass}
          />
        </Field>

        <Field label="배송 지역" error={submitted ? errors.region : ''}>
          <RegionPicker sido={form.sido} sigungu={form.sigungu} onChange={(sido, sigungu) => update({ sido, sigungu })} />
        </Field>

        {/* 근조는 발인·조문 일시를 묻지 않는다(주문서에서 가장 빠른 배송 시간으로 채운다) */}
        {form.kind !== 'FUNERAL' && (
          <Field
            label="행사 일시"
            attention={needsAttention('scheduledAt', form.scheduledAt)}
            hint={isManual ? undefined : '화환이 늦지 않도록 일시를 꼭 확인해 주세요.'}
          >
            <input
              type="datetime-local"
              value={form.scheduledAt}
              onChange={(e) => update({ scheduledAt: e.target.value })}
              className={inputClass}
            />
          </Field>
        )}

        <Field
          label={form.kind === 'FUNERAL' ? '상주 또는 고인 성함' : '신랑·신부 또는 주인공 성함'}
          attention={needsAttention('targetName', form.targetName)}
        >
          <input
            value={form.targetName}
            onChange={(e) => update({ targetName: e.target.value })}
            placeholder="받는 분 성함"
            className={inputClass}
          />
        </Field>
      </main>
      <BottomBar>
        <button
          type="button"
          onClick={submit}
          className="w-full rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white"
        >
          {reorder ? '주문서 작성' : '꽃집 보러가기'}
        </button>
      </BottomBar>
    </>
  )
}

export default function ConfirmPage() {
  return <DraftGate need="event">{({ event }) => <ConfirmForm initial={event} />}</DraftGate>
}
