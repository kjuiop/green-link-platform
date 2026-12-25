import { PageResult } from '@/types/page'
import { authHeaders, fetchWithAuth } from './fetchWithAuth'

export type SmsMessage = {
  id: number
  orderId: number | null
  receiver: string
  message: string | null
  imageUrl: string | null
  type?: 'DELIVERY' | 'ORDER_NOTIFY' | 'PHONE_VERIFICATION'
  status: 'SUCCESS' | 'FAIL'
  failReason: string | null
  aligoMsgId: string | null
  sentAt: string
  channel: 'SMS' | 'ALIMTALK'
  templateCode: string | null
  isReplaced: boolean
}

export async function fetchSmsMessages(): Promise<SmsMessage[]> {
  const res = await fetchWithAuth('/api/messages?page=0&size=10000', { headers: authHeaders() })
  if (!res.ok) throw new Error('발송내역을 불러오지 못했습니다.')
  const data: PageResult<SmsMessage> = await res.json()
  return data.content
}

export async function fetchSmsMessagesPaged(page = 0, size = 20): Promise<PageResult<SmsMessage>> {
  const res = await fetchWithAuth(`/api/messages?page=${page}&size=${size}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발송내역을 불러오지 못했습니다.')
  return res.json()
}

export async function fetchSmsMessagesByOrder(orderId: number): Promise<SmsMessage[]> {
  const res = await fetchWithAuth(`/api/messages/order/${orderId}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발송내역을 불러오지 못했습니다.')
  return res.json()
}

export async function fetchSettingsSmsMessages(companyId?: number): Promise<SmsMessage[]> {
  const qs = new URLSearchParams()
  if (companyId !== undefined) qs.set('companyId', String(companyId))
  const res = await fetchWithAuth(`/api/settings/messages?${qs}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발송내역을 불러오지 못했습니다.')
  return res.json()
}

export async function resendMms(orderId: number): Promise<void> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/resend`, {
    method: 'POST',
    headers: authHeaders(),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '재발송에 실패했습니다.')
  }
}

export async function resendMessage(messageId: number): Promise<void> {
  const res = await fetchWithAuth(`/api/messages/${messageId}/resend`, {
    method: 'POST',
    headers: authHeaders(),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '재발송에 실패했습니다.')
  }
}

export function isResendable(sms: SmsMessage): boolean {
  return sms.status === 'FAIL'
    && sms.orderId != null
    && sms.channel === 'SMS'
    && (sms.type ?? 'DELIVERY') === 'DELIVERY'
}
