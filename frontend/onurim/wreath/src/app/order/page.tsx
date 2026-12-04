'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import { Loader2, UserCheck } from 'lucide-react'
import { LoginPrompt } from '@/components/auth/LoginPrompt'
import { BottomBar } from '@/components/BottomBar'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import { DraftGate, type ReadyDraft } from '@/components/DraftGate'
import { createOrder } from '@/lib/api/wreathApi'
import { logNoticeAck } from '@/lib/conversationLog'
import { NOTICE_TEXT, NOTICE_VERSION } from '@/lib/privacyNotice'
import { authStore, updateMember, useMember } from '@/lib/auth/authStore'
import { draftStore, patchDraft, useDraft } from '@/lib/draft/draftStore'
import { RIBBON_PRESETS } from '@/lib/ribbonPresets'
import { eventKindLabel } from '@/lib/event'
import { formatPhoneInput, formatPrice, formatScheduledAt, isValidPhone } from '@/lib/format'
import type { Member, OrderForm, SenderInfo } from '@/types/wreath'

const EMPTY_FORM: OrderForm = { ribbonLeft: '', ribbonRight: '', senderName: '', senderPhone: '', memo: '' }

type FormErrors = Partial<Record<'ribbonRight' | 'senderName' | 'senderPhone', string>>

function validate(form: OrderForm): FormErrors {
  const errors: FormErrors = {}
  if (!form.ribbonRight.trim()) errors.ribbonRight = '리본 문구를 입력해 주세요.'
  if (!form.senderName.trim()) errors.senderName = '보내는 분 성함을 입력해 주세요.'
  if (!isValidPhone(form.senderPhone)) errors.senderPhone = '휴대폰 번호를 정확히 입력해 주세요.'
  return errors
}

function initialForm(member: Member | null, sender: SenderInfo | null | undefined): OrderForm {
  return {
    ...EMPTY_FORM,
    ribbonLeft: member?.ribbonLeft ?? '',
    senderName: sender?.name || member?.name || '',
    senderPhone: sender?.phone || member?.phone || '',
  }
}

function OrderFormView({ draft }: { draft: ReadyDraft }) {
  const router = useRouter()
  const { event, vendor, product } = draft
  const member = useMember()
  const [form, setForm] = useState<OrderForm>(() => initialForm(authStore.getSnapshot(), draftStore.getSnapshot().sender))
  const hasChatSender = !!useDraft().sender?.name
  const [submitted, setSubmitted] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [failed, setFailed] = useState(false)

  const errors = validate(form)
  const presets = RIBBON_PRESETS[event.kind]

  function update(patch: Partial<OrderForm>) {
    setForm((current) => ({ ...current, ...patch }))
  }

  function fillFromMember(loggedIn: Member) {
    setForm((current) => ({
      ...current,
      ribbonLeft: current.ribbonLeft || loggedIn.ribbonLeft,
      senderName: current.senderName || loggedIn.name,
      senderPhone: current.senderPhone || (loggedIn.phone ?? ''),
    }))
  }

  async function submit() {
    setSubmitted(true)
    if (Object.keys(errors).length > 0 || submitting || !vendor || !product) return
    setSubmitting(true)
    setFailed(false)
    // 채팅에서 안내를 확인하지 않고 바로 주문서로 온 경우, 안내 문구를 보고 주문하기를 누른 시각을 확인 일시로 남긴다
    if (!draftStore.getSnapshot().noticeAckAt) {
      patchDraft({ noticeAckAt: new Date().toISOString() })
      logNoticeAck('ORDER', NOTICE_VERSION, NOTICE_TEXT)
    }
    try {
      const order = await createOrder({ event, vendor, product, form })
      if (member) updateMember({ phone: member.phone ?? form.senderPhone, ribbonLeft: form.ribbonLeft.trim() || member.ribbonLeft })
      router.replace(`/done/${order.orderNo}`)
    } catch {
      setFailed(true)
      setSubmitting(false)
    }
  }

  if (!vendor || !product) return null

  return (
    <>
      <StepHeader title="주문서 작성" backHref="/vendors" step={3} />
      <main className="flex-1 space-y-6 px-5 py-6 lg:space-y-7 lg:py-8">
        <section className="rounded-2xl bg-white p-4 text-sm lg:p-5 lg:text-base">
          <p className="font-bold">{vendor.name}</p>
          <p className="mt-1">
            {product.name} · <span className="font-semibold text-gray-900">{formatPrice(product.price)}</span>
          </p>
          <p className="mt-2 text-gray-500">
            {eventKindLabel(event.kind)} · {event.venueName || `${event.sido} ${event.sigungu}`}
            {event.scheduledAt && ` · ${formatScheduledAt(event.scheduledAt)}`}
          </p>
        </section>

        {member ? (
          <p className="flex items-center gap-2 rounded-2xl bg-gray-50 p-4 text-sm text-gray-700 lg:text-base">
            <UserCheck className="size-4 shrink-0 text-gray-500" aria-hidden />
            {member.nickname}님 계정 정보로 채웠어요. 필요하면 바로 고칠 수 있어요.
          </p>
        ) : (
          !hasChatSender && <LoginPrompt onLoggedIn={fillFromMember} />
        )}

        <Field label="리본 문구 (오른쪽)" error={submitted ? errors.ribbonRight : ''} hint="화환 리본에 크게 들어가는 문구예요.">
          <input
            value={form.ribbonRight}
            onChange={(e) => update({ ribbonRight: e.target.value })}
            className={inputClass}
            placeholder="문구를 입력하거나 아래에서 골라 주세요"
          />
          <div className="mt-2 flex flex-wrap gap-2">
            {presets.map((preset) => (
              <button
                key={preset}
                type="button"
                onClick={() => update({ ribbonRight: preset })}
                className="rounded-full bg-gray-100 px-3 py-1.5 text-xs font-medium text-gray-700 lg:text-sm"
              >
                {preset}
              </button>
            ))}
          </div>
        </Field>

        <Field label="리본 문구 (왼쪽, 보내는 분)" hint="회사명이나 이름을 적어요. 비워 두면 보내는 분 성함이 들어가요.">
          <input
            value={form.ribbonLeft}
            onChange={(e) => update({ ribbonLeft: e.target.value })}
            className={inputClass}
            placeholder="예) 주식회사 그린링크 임직원 일동"
          />
        </Field>

        <Field label="보내는 분 성함" error={submitted ? errors.senderName : ''}>
          <input
            value={form.senderName}
            onChange={(e) => update({ senderName: e.target.value })}
            className={inputClass}
            autoComplete="name"
          />
        </Field>

        <Field
          label="보내는 분 휴대폰"
          error={submitted ? errors.senderPhone : ''}
          hint={
            member && !member.phone
              ? '처음 한 번만 입력하면 계정에 저장돼요. 배송 완료 사진을 이 번호로 보내드려요.'
              : '배송 완료 사진을 이 번호로 보내드려요. 주문 조회에도 쓰여요.'
          }
        >
          <input
            value={form.senderPhone}
            onChange={(e) => update({ senderPhone: formatPhoneInput(e.target.value) })}
            inputMode="numeric"
            autoComplete="tel"
            placeholder="010-0000-0000"
            className={inputClass}
          />
        </Field>

        <p className="text-xs text-gray-500">{NOTICE_TEXT}</p>

        <Field label="요청 사항 (선택)">
          <textarea
            value={form.memo}
            onChange={(e) => update({ memo: e.target.value })}
            rows={3}
            className={inputClass}
            placeholder="예) 빈소 입구 쪽에 놓아 주세요"
          />
        </Field>

        <p className="text-xs text-gray-500 lg:text-sm">로그인 없이도 주문할 수 있어요. 결제 연동 전 데모라 실제 결제는 일어나지 않아요.</p>
        {failed && (
          <p role="alert" className="text-sm text-red-600">
            주문을 접수하지 못했어요. 잠시 후 다시 시도해 주세요.
          </p>
        )}
      </main>

      <BottomBar>
        <button
          type="button"
          onClick={submit}
          disabled={submitting}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          {submitting && <Loader2 className="size-5 animate-spin" aria-hidden />}
          {formatPrice(product.price)} 주문하기
        </button>
      </BottomBar>
    </>
  )
}

export default function OrderPage() {
  return <DraftGate need="order">{(draft) => <OrderFormView draft={draft} />}</DraftGate>
}
