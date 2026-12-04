import { eventKindLabel } from '@/lib/event'
import { formatCreatedAt, formatPrice, formatScheduledAt, maskPhone } from '@/lib/format'
import type { Order, OrderStatus } from '@/types/wreath'

const STATUS_LABEL: Record<OrderStatus, string> = {
  PAYMENT_PENDING: '결제 대기',
  EXPIRED: '결제 기한 지남',
  PAID: '결제 완료 · 꽃집에 전달 중',
  ORDERED: '꽃집에 전달됐어요',
  ORDER_FAILED: '확인 중이에요 (곧 연락드려요)',
  RECEIVED: '접수',
}

function Row({ label, value }: { label: string; value: string }) {
  if (!value) return null
  return (
    <div className="flex gap-3 py-2">
      <dt className="w-20 shrink-0 text-gray-500 lg:w-28">{label}</dt>
      <dd className="min-w-0 flex-1 break-words">{value}</dd>
    </div>
  )
}

export function OrderSummary({ order }: { order: Order }) {
  const { event, form } = order
  return (
    <dl className="divide-y divide-gray-100 rounded-2xl bg-white px-4 py-2 text-sm lg:px-6 lg:text-base">
      <Row label="주문번호" value={order.orderNo} />
      <Row label="상태" value={STATUS_LABEL[order.status]} />
      <Row label="접수 시각" value={formatCreatedAt(order.createdAt)} />
      <Row label="꽃집" value={order.vendorPhone ? `${order.vendorName} (${order.vendorPhone})` : order.vendorName} />
      <Row label="상품" value={`${order.productName} · ${formatPrice(order.amount)}`} />
      <Row label="행사" value={eventKindLabel(event.kind)} />
      <Row label="장소" value={form.placeName || event.venueName || `${event.sido} ${event.sigungu}`} />
      <Row label="배송 주소" value={[form.address, form.addressDetail].filter(Boolean).join(' ')} />
      <Row label="배송 일시" value={formatScheduledAt(form.deliveryAt || event.scheduledAt)} />
      <Row label="받는 분" value={form.receiverPhone ? `${form.receiverName} (${maskPhone(form.receiverPhone)})` : form.receiverName} />
      <Row label="리본 오른쪽" value={form.ribbonRight} />
      <Row label="리본 왼쪽" value={form.ribbonLeft || form.senderName} />
      <Row label="보내는 분" value={form.senderPhone ? `${form.senderName} (${maskPhone(form.senderPhone)})` : form.senderName} />
      <Row label="요청 사항" value={form.memo} />
    </dl>
  )
}
