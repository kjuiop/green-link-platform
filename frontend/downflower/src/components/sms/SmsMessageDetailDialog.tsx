'use client'

import { useState } from 'react'
import { Dialog, DialogContent, DialogTitle } from '@/components/ui/dialog'
import { SmsMessage } from '@/lib/api/smsApi'
import { cn, formatPhone } from '@/lib/utils'

function typeLabel(sms: SmsMessage): string {
  if (sms.type === 'ORDER_NOTIFY') return '수주사 신규 발주 알림'
  if (sms.type === 'PHONE_VERIFICATION') return '본인인증'
  return sms.channel === 'ALIMTALK' ? '배송완료 알림톡' : '배송완료 사진 문자'
}

/** #1164 문자 발송내역 한 건의 보낸 문구·사진 보기 */
export function SmsMessageDetailDialog({ sms, orderNumber, onClose }: {
  sms: SmsMessage | null
  orderNumber?: string
  onClose: () => void
}) {
  return (
    <Dialog open={sms !== null} onOpenChange={(next) => { if (!next) onClose() }}>
      <DialogContent className="sm:max-w-md max-h-[85vh] overflow-y-auto">
        <DialogTitle>
          문자 내용
          {orderNumber && <span className="ml-2 text-xs font-normal text-gray-400">{orderNumber}</span>}
        </DialogTitle>
        {sms && <Detail key={sms.id} sms={sms} />}
      </DialogContent>
    </Dialog>
  )
}

function Detail({ sms }: { sms: SmsMessage }) {
  const [imageError, setImageError] = useState(false)
  const success = sms.status === 'SUCCESS'
  const isAlimtalk = sms.channel === 'ALIMTALK'

  return (
    <div className="space-y-3 text-sm">
      <div className="flex flex-wrap items-center gap-2">
        <span className="rounded-full bg-gray-100 px-2 py-0.5 text-xs font-medium text-gray-700">{typeLabel(sms)}</span>
        <span className={cn(
          'rounded-full px-2 py-0.5 text-xs font-medium',
          success ? 'bg-blue-100 text-blue-700' : 'bg-red-100 text-red-700',
        )}>
          {success ? '발송성공' : '발송실패'}
        </span>
      </div>

      <dl className="grid grid-cols-[5rem_1fr] gap-y-1.5">
        <dt className="text-gray-500">받는 번호</dt>
        <dd className="font-mono">{formatPhone(sms.receiver)}</dd>
        <dt className="text-gray-500">발송 시각</dt>
        <dd>{sms.sentAt || '-'}</dd>
        {sms.failReason && (
          <>
            <dt className="text-gray-500">{success ? '참고' : '실패 사유'}</dt>
            <dd className={success ? 'text-amber-600' : 'text-red-600'}>{sms.failReason}</dd>
          </>
        )}
        {isAlimtalk && (
          <>
            <dt className="text-gray-500">템플릿</dt>
            <dd className="font-mono">{sms.templateCode || '-'}</dd>
          </>
        )}
      </dl>

      <div className="rounded-lg border bg-gray-50 p-3">
        <p className="mb-1 text-xs font-medium text-gray-500">보낸 문구</p>
        {sms.message ? (
          <p className="whitespace-pre-wrap break-words text-gray-800">{sms.message}</p>
        ) : (
          <p className="text-gray-400">{isAlimtalk ? '알림톡은 템플릿으로 발송되어 문구가 저장되지 않습니다.' : '저장된 문구가 없습니다.'}</p>
        )}
      </div>

      {sms.imageUrl && (
        <div>
          <p className="mb-1 text-xs font-medium text-gray-500">사진</p>
          {imageError ? (
            <p className="text-gray-400">사진을 불러올 수 없습니다.</p>
          ) : (
            <a href={sms.imageUrl} target="_blank" rel="noopener noreferrer" title="원본 보기">
              <img
                src={sms.imageUrl}
                alt="발송 사진"
                onError={() => setImageError(true)}
                className="max-h-72 w-full rounded border object-contain"
              />
            </a>
          )}
        </div>
      )}
    </div>
  )
}
