'use client'

import { useEffect, useState } from 'react'
import { useRouter } from 'next/navigation'
import { Loader2, UserCheck } from 'lucide-react'
import { LoginPrompt } from '@/components/auth/LoginPrompt'
import { BottomBar } from '@/components/BottomBar'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import { DraftGate, type ReadyDraft } from '@/components/DraftGate'
import { PrivacyLink } from '@/components/layout/LegalFooter'
import { ApiError, createOrder, fetchMySenders, type SenderSuggestion } from '@/lib/api/wreathApi'
import { logNoticeAck } from '@/lib/conversationLog'
import { NOTICE_TEXT, NOTICE_VERSION } from '@/lib/privacyNotice'
import { authStore, updateMember, useMember } from '@/lib/auth/authStore'
import { draftStore, patchDraft, useDraft } from '@/lib/draft/draftStore'
import { RIBBON_PRESETS } from '@/lib/ribbonPresets'
import { eventKindLabel, suggestedReceiver } from '@/lib/event'
import { formatPhoneInput, formatPrice, formatScheduledAt, formatShortSchedule, isValidPhone } from '@/lib/format'
import type { EventInfo, Member, OrderForm, SenderInfo } from '@/types/wreath'

const EMPTY_FORM: OrderForm = {
  ribbonLeft: '',
  ribbonRight: '',
  senderName: '',
  senderPhone: '',
  memo: '',
  placeName: '',
  address: '',
  addressDetail: '',
  deliveryAt: '',
  receiverName: '',
  receiverPhone: '',
}

type FormErrors = Partial<
  Record<
    'placeName' | 'ribbonRight' | 'senderName' | 'senderPhone' | 'address' | 'deliveryAt' | 'receiverName' | 'receiverPhone',
    string
  >
>

/** 꽃집 준비·배송 시간. shop 서버 shop.order.min-lead-hours 와 같은 값 */
const MIN_LEAD_HOURS = 3

/** datetime-local 값(yyyy-MM-ddTHH:mm). 가장 이른 배송 일시 = 지금 + MIN_LEAD_HOURS */
function earliestDelivery(): string {
  const d = new Date(Date.now() + MIN_LEAD_HOURS * 60 * 60 * 1000)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function validate(form: OrderForm, now: string): FormErrors {
  const errors: FormErrors = {}
  // 온우림 발주 필수값: 장소 이름·주소·배송 일시·받는 분 성함·보내는 분(리본 왼쪽은 비면 보내는 분 성함)
  if (!form.placeName.trim()) errors.placeName = '장소 이름을 입력해 주세요.'
  if (!form.address.trim()) errors.address = '배송 주소를 입력해 주세요.'
  if (!form.deliveryAt) errors.deliveryAt = '배송 일시를 골라 주세요.'
  else if (form.deliveryAt.slice(0, 16) < now) errors.deliveryAt = `꽃집 준비·배송에 최소 ${MIN_LEAD_HOURS}시간이 필요해요. 그 이후로 골라 주세요.`
  if (!form.receiverName.trim()) errors.receiverName = '받는 분 성함을 입력해 주세요.'
  if (form.receiverPhone.trim() && !isValidPhone(form.receiverPhone)) errors.receiverPhone = '휴대폰 번호를 정확히 입력해 주세요.'
  if (!form.ribbonRight.trim()) errors.ribbonRight = '리본 문구를 입력해 주세요.'
  if (!form.senderName.trim()) errors.senderName = '보내는 분 성함을 입력해 주세요.'
  if (!isValidPhone(form.senderPhone)) errors.senderPhone = '휴대폰 번호를 정확히 입력해 주세요.'
  return errors
}

/** 10분 단위로 올림(가장 이른 배송 시간을 보기 좋게). */
function roundUpTo10(value: string): string {
  const d = new Date(value)
  d.setMinutes(Math.ceil(d.getMinutes() / 10) * 10, 0, 0)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/**
 * 근조는 일시를 묻지 않으므로 가장 빠른 배송 시간으로 채운다. 부고 일정(발인일 수 있음)에 맞추면 늦으니 기본값으로 쓰지 않는다.
 * 그 외 행사는 행사 일시(가능하면).
 */
function defaultDeliveryAt(event: EventInfo): string {
  if (event.kind === 'FUNERAL') return roundUpTo10(earliestDelivery())
  const scheduled = event.scheduledAt.slice(0, 16)
  return scheduled >= earliestDelivery() ? scheduled : ''
}

function initialForm(member: Member | null, sender: SenderInfo | null | undefined, event: EventInfo): OrderForm {
  return {
    ...EMPTY_FORM,
    ribbonLeft: member?.ribbonLeft ?? '',
    senderName: sender?.name || member?.name || '',
    senderPhone: sender?.phone || member?.phone || '',
    placeName: event.venueName,
    address: event.address,
    deliveryAt: defaultDeliveryAt(event),
    receiverName: event.receiverName || suggestedReceiver(event),
  }
}

function OrderFormView({ draft }: { draft: ReadyDraft }) {
  const router = useRouter()
  const { event, vendor, product } = draft
  const member = useMember()
  const [form, setForm] = useState<OrderForm>(() =>
    initialForm(authStore.getSnapshot(), draftStore.getSnapshot().sender, event),
  )
  const hasChatSender = !!useDraft().sender?.name
  // 로그인 화면에서 돌아와 회원 정보가 늦게 들어오면 그때 보내는 분을 채운다(빈 칸만)
  const [filledFor, setFilledFor] = useState<string | null>(() => authStore.getSnapshot()?.id ?? null)
  if (member && member.id !== filledFor) {
    setFilledFor(member.id)
    fillFromMember(member)
  }
  const [submitted, setSubmitted] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [failure, setFailure] = useState<string | null>(null)
  const [now] = useState(earliestDelivery)
  // 회사 공용 계정: 주문마다 보내는 분이 바뀌므로 등록 연락처·지난 주문자를 골라 채울 수 있게(#1142). 휴대폰만(문자 발송용)
  const [senders, setSenders] = useState<SenderSuggestion[]>([])
  const memberId = member?.id ?? null
  useEffect(() => {
    if (!memberId) return
    let alive = true
    fetchMySenders().then((list) => {
      if (alive) setSenders(list.filter((s) => /^01\d{8,9}$/.test(s.phone)))
    })
    return () => {
      alive = false
    }
  }, [memberId])
  const shownSenders = memberId ? senders : []
  const pickedSender =
    shownSenders.find((s) => s.name === form.senderName.trim() && s.phone === form.senderPhone.replace(/\D/g, ''))?.phone ?? ''

  const errors = validate(form, earliestDelivery())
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
    setFailure(null)
    // 채팅에서 안내를 확인하지 않고 바로 주문서로 온 경우, 안내 문구를 보고 주문하기를 누른 시각을 확인 일시로 남긴다
    if (!draftStore.getSnapshot().noticeAckAt) {
      patchDraft({ noticeAckAt: new Date().toISOString() })
      logNoticeAck('ORDER', NOTICE_VERSION, NOTICE_TEXT)
    }
    try {
      const order = await createOrder({ event, vendor, product, form })
      if (member) updateMember({ phone: member.phone ?? form.senderPhone, ribbonLeft: form.ribbonLeft.trim() || member.ribbonLeft })
      // 주문은 결제 대기로 저장됐다 → 결제 화면으로
      router.replace(`/pay/${order.orderNo}`)
    } catch (e) {
      setFailure(e instanceof ApiError ? e.message : '주문을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.')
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
          !hasChatSender && <LoginPrompt />
        )}

        <section className="space-y-4">
          <h2 className="text-sm font-bold text-gray-800 lg:text-base">배송</h2>
          <Field label="장소 이름" error={submitted ? errors.placeName : ''}>
            <input
              value={form.placeName}
              onChange={(e) => update({ placeName: e.target.value })}
              className={inputClass}
              placeholder="예) 서울아산병원 장례식장"
            />
          </Field>
          <Field label="배송 주소" error={submitted ? errors.address : ''}>
            <input
              value={form.address}
              onChange={(e) => update({ address: e.target.value })}
              className={inputClass}
              placeholder="도로명 또는 지번 주소"
              autoComplete="street-address"
            />
          </Field>
          <Field label="상세 위치 (선택)">
            <input
              value={form.addressDetail}
              onChange={(e) => update({ addressDetail: e.target.value })}
              className={inputClass}
              placeholder={event.kind === 'FUNERAL' ? '예) 3호실 빈소' : '예) 3층 그랜드홀'}
            />
          </Field>
          <Field
            label="배송 일시"
            error={submitted ? errors.deliveryAt : ''}
            hint={
              event.kind === 'FUNERAL'
                ? event.scheduledAt
                  ? `부고의 일정(${formatShortSchedule(event.scheduledAt)}) 전에 도착하도록 가장 빠른 시간으로 넣었어요. 바꿀 수 있어요. (지금부터 ${MIN_LEAD_HOURS}시간 이후)`
                  : `근조화환은 빈소가 차려진 뒤 빨리 받는 경우가 많아 가장 빠른 시간으로 넣었어요. 바꿀 수 있어요. (지금부터 ${MIN_LEAD_HOURS}시간 이후)`
                : `꽃집 준비·배송에 최소 ${MIN_LEAD_HOURS}시간이 필요해요.`
            }
          >
            <input
              type="datetime-local"
              value={form.deliveryAt}
              min={now}
              onChange={(e) => update({ deliveryAt: e.target.value })}
              className={inputClass}
            />
          </Field>
        </section>

        <section className="space-y-4">
          <h2 className="text-sm font-bold text-gray-800 lg:text-base">받는 분</h2>
          <Field label="받는 분 성함" error={submitted ? errors.receiverName : ''}>
            <input
              value={form.receiverName}
              onChange={(e) => update({ receiverName: e.target.value })}
              className={inputClass}
              placeholder={event.kind === 'FUNERAL' ? '예) 상주 성함' : '예) 혼주 또는 신랑·신부 성함'}
            />
          </Field>
          <Field
            label="받는 분 휴대폰 (선택)"
            error={submitted ? errors.receiverPhone : ''}
            hint="적으시면 배송 완료 사진을 받는 분께도 보내드려요."
          >
            <input
              value={form.receiverPhone}
              onChange={(e) => update({ receiverPhone: formatPhoneInput(e.target.value) })}
              inputMode="numeric"
              placeholder="010-0000-0000"
              className={inputClass}
            />
          </Field>
        </section>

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

        {shownSenders.length > 0 && (
          <Field label="보내는 분 선택" hint="이전에 주문한 분이나 등록된 연락처를 고르면 아래 칸이 채워져요. 채운 뒤에도 고칠 수 있어요.">
            <select
              aria-label="보내는 분 선택"
              value={pickedSender}
              onChange={(e) => {
                const picked = shownSenders.find((s) => s.phone === e.target.value)
                if (picked) update({ senderName: picked.name, senderPhone: formatPhoneInput(picked.phone) })
              }}
              className={inputClass}
            >
              <option value="">직접 입력</option>
              {shownSenders.map((s) => (
                <option key={s.phone} value={s.phone}>
                  {s.name} {formatPhoneInput(s.phone)}
                </option>
              ))}
            </select>
          </Field>
        )}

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

        <p className="text-xs text-gray-500">
          {NOTICE_TEXT} <PrivacyLink />
        </p>

        <Field label="요청 사항 (선택)">
          <textarea
            value={form.memo}
            onChange={(e) => update({ memo: e.target.value })}
            rows={3}
            className={inputClass}
            placeholder="예) 빈소 입구 쪽에 놓아 주세요"
          />
        </Field>

        <p className="text-xs text-gray-500 lg:text-sm">
          로그인 없이도 주문할 수 있어요. 결제 연동 전이라 주문서만 저장되고, 결제 연동 후 꽃집에 전달돼요.
        </p>
        {failure && (
          <p role="alert" className="text-sm text-red-600">
            {failure}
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
