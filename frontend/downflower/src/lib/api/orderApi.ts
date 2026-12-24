import { Order, OrderStatus, PendingAdjustment, PriceAdjustment } from '@/types/order'
import { PageResult } from '@/types/page'
import { authHeaders, authBearerHeader, fetchWithAuth } from './fetchWithAuth'

const STATUS_MAP: Record<string, OrderStatus> = {
  PENDING: '발주대기',
  ACCEPTED: '수주완료',
  DELIVERED: '배송완료',
  REJECTED: '수주거절',
  CANCELLED: '주문취소',
}

type BackendOrder = {
  id: number
  orderNumber: string
  referencePhotoCount?: number
  vendorId: number
  vendorName: string | null
  vendorPhone: string | null
  orderingCompanyId: number | null
  orderingCompanyName: string | null
  orderingCompanyPhone: string | null
  status: string
  productId: number | null
  productName: string
  quantity: number
  amount: number
  extraCost: number | null
  adjustAmount: number | null
  pendingAdjustment: PendingAdjustment | null
  deliveryDate: string
  deliveryTimeType: string | null
  deliveryTimeHour: string | null
  deliveryTimeMinute: string | null
  deliveryTimeCustom: string | null
  address: string
  addressDetail: string | null
  eventType: string | null
  placeName: string | null
  roomName: string | null
  eventInfo: string | null
  ribbonLeft: string | null
  ribbonRight: string | null
  ribbonExtras: string | null
  ordererName: string
  ordererPhone: string
  recipientName: string | null
  recipientPhone: string | null
  sendPhotoToOrderer: boolean
  sendPhotoToRecipient: boolean
  messageSchedule: string | null
  scheduledMessageHour: string | null
  scheduledMessageMinute: string | null
  adminMemo: string | null
  vendorMemo: string | null
  acceptedAt: string | null
  completedAt: string | null
  createdAt: string
  messageStatus: string | null
  hasReceipt: boolean
  receiptReceiverName: string | null
  receiptReceiverRelation: string | null
  isDeleted: boolean
  messageSentAt: string | null
  isDelayed: boolean
  photoToken: string | null
}

export type CreateOrderPayload = {
  vendorId: number
  orderingCompanyId?: number
  productId?: number
  productName: string
  quantity: number
  amount: number
  extraCost?: number
  deliveryDate: string
  deliveryTimeType: string
  deliveryTimeHour: string
  deliveryTimeMinute: string
  deliveryTimeCustom: string
  address: string
  addressDetail: string
  eventType: string
  placeName: string
  roomName: string
  eventInfo: string
  ribbonLeft: string
  ribbonRight: string
  ribbonExtras?: string
  ordererName: string
  ordererPhone: string
  recipientName: string
  recipientPhone: string
  sendPhotoToOrderer: boolean
  sendPhotoToRecipient: boolean
  messageSchedule: string
  scheduledMessageHour: string
  scheduledMessageMinute: string
  adminMemo: string
  vendorMemo: string
  // 비슷한 주문 경고를 보고도 등록할 때 그 주문번호들 — 이력에 남는다(#1062)
  similarOrderNumbers?: string[]
}

export type UpdateOrderPayload = CreateOrderPayload

export type DuplicateCheckPayload = {
  orderingCompanyId?: number
  deliveryDate: string
  ordererPhone: string
  recipientName: string
  recipientPhone: string
  placeName: string
  address: string
  productIds: number[]
  productNames: string[]
  ribbonRight: string
}

export type DuplicateOrderCandidate = {
  id: number
  orderNumber: string
  status: string
  statusLabel: string
  deliveryDate: string
  deliveryTimeType: string
  deliveryTimeHour: string
  deliveryTimeMinute: string
  deliveryTimeCustom: string
  recipientName: string
  placeName: string
  address: string
  productName: string
  ribbonRight: string
  matched: string[]
}

/** 저장 전 같은 발주사의 비슷한 주문(중복 의심) 확인. 실패하면 경고 없이 진행하도록 빈 목록. */
export async function checkDuplicateOrder(payload: DuplicateCheckPayload): Promise<DuplicateOrderCandidate[]> {
  try {
    const res = await fetchWithAuth('/api/orders/check-duplicate', {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify(payload),
    })
    if (!res.ok) return []
    const list = (await res.json()) as Omit<DuplicateOrderCandidate, 'statusLabel'>[]
    return list.map((c) => ({ ...c, statusLabel: STATUS_MAP[c.status] ?? c.status }))
  } catch {
    return []
  }
}

function toFrontend(o: BackendOrder): Order {
  return {
    id: String(o.id),
    orderNumber: o.orderNumber,
    orderedAt: o.createdAt ?? '',
    vendorId: String(o.vendorId),
    vendorName: o.vendorName ?? '',
    vendorPhone: o.vendorPhone ?? undefined,
    orderingCompanyId: o.orderingCompanyId != null ? String(o.orderingCompanyId) : undefined,
    orderingCompanyName: o.orderingCompanyName ?? undefined,
    orderingCompanyPhone: o.orderingCompanyPhone ?? undefined,
    status: STATUS_MAP[o.status] ?? '발주대기',
    productId: o.productId ?? undefined,
    productName: o.productName,
    quantity: o.quantity,
    amount: o.amount,
    extraCost: o.extraCost ?? undefined,
    adjustAmount: o.adjustAmount ?? 0,
    pendingAdjustment: o.pendingAdjustment ?? undefined,
    deliveryType: '일반',
    deliveryAt: o.deliveryDate ?? '',
    deliveryTimeType: ((o.deliveryTimeType === '3시간내' ? '3시간이내' : o.deliveryTimeType) as Order['deliveryTimeType']) ?? undefined,
    deliveryTimeHour: o.deliveryTimeHour ?? undefined,
    deliveryTimeMinute: o.deliveryTimeMinute ?? undefined,
    deliveryTimeCustom: o.deliveryTimeCustom ?? undefined,
    address: o.address ?? '',
    addressDetail: o.addressDetail ?? '',
    eventType: (o.eventType as Order['eventType']) ?? '기타',
    placeName: o.placeName ?? '',
    roomName: o.roomName ?? '',
    eventInfo: o.eventInfo ?? undefined,
    ribbonLeft: o.ribbonLeft ?? '',
    ribbonRight: o.ribbonRight ?? '',
    ribbonExtras: o.ribbonExtras ? JSON.parse(o.ribbonExtras) : undefined,
    ordererName: o.ordererName,
    ordererPhone: o.ordererPhone,
    recipientName: o.recipientName ?? undefined,
    recipientPhone: o.recipientPhone ?? undefined,
    sendPhotoToOrderer: o.sendPhotoToOrderer,
    sendPhotoToRecipient: o.sendPhotoToRecipient,
    messageSchedule: o.messageSchedule ?? undefined,
    scheduledMessageHour: o.scheduledMessageHour ?? undefined,
    scheduledMessageMinute: o.scheduledMessageMinute ?? undefined,
    adminMemo: o.adminMemo ?? undefined,
    vendorMemo: o.vendorMemo ?? undefined,
    acceptedAt: o.acceptedAt ?? null,
    completedAt: o.completedAt ?? undefined,
    messageStatus: o.messageStatus === 'SENT' ? '발송' : o.messageStatus === 'FAIL' ? '실패' : '미발송',
    messageSentAt: o.messageSentAt ?? undefined,
    isDeleted: o.isDeleted ?? false,
    referencePhotoCount: o.referencePhotoCount ?? 0,
    hasReceipt: o.hasReceipt,
    receiptReceiverName: o.receiptReceiverName ?? undefined,
    receiptReceiverRelation: o.receiptReceiverRelation ?? undefined,
    isDelayed: o.isDelayed ?? false,
    photoToken: o.photoToken ?? undefined,
  }
}

export type OrderingCompany = {
  id: number
  companyName: string
}

export async function fetchOrderingCompanies(): Promise<OrderingCompany[]> {
  const res = await fetchWithAuth('/api/companies?type=ORDERING', { headers: authHeaders() })
  if (!res.ok) return []
  const data: Array<{ id: number; companyName: string }> = await res.json()
  return data
}

export type OrderSearchParams = {
  status?: string
  vendorId?: string
  orderingCompanyId?: string
  orderNumber?: string
  productName?: string
  ordererName?: string
  deliveryDateFrom?: string
  deliveryDateTo?: string
  receiverName?: string
  messageStatus?: string
  ribbonLeft?: string
  deleted?: boolean
  address?: string
  recipientName?: string
  vendorName?: string
  orderingCompanyName?: string
  sortBy?: string
  sortDir?: string
  completedAtFrom?: string
  completedAtTo?: string
  view?: 'ORDERING' | 'VENDOR'
}

function buildOrderQuery(params?: OrderSearchParams, page?: number, size?: number): string {
  const query = new URLSearchParams()
  if (params?.status) query.set('status', params.status)
  if (params?.vendorId) query.set('vendorId', params.vendorId)
  if (params?.orderingCompanyId) query.set('orderingCompanyId', params.orderingCompanyId)
  if (params?.orderNumber) query.set('orderNumber', params.orderNumber)
  if (params?.productName) query.set('productName', params.productName)
  if (params?.ordererName) query.set('ordererName', params.ordererName)
  if (params?.deliveryDateFrom) query.set('deliveryDateFrom', params.deliveryDateFrom)
  if (params?.deliveryDateTo) query.set('deliveryDateTo', params.deliveryDateTo)
  if (params?.receiverName) query.set('receiverName', params.receiverName)
  if (params?.messageStatus) query.set('messageStatus', params.messageStatus)
  if (params?.ribbonLeft) query.set('ribbonLeft', params.ribbonLeft)
  if (params?.deleted !== undefined) query.set('deleted', String(params.deleted))
  if (params?.address) query.set('address', params.address)
  if (params?.recipientName) query.set('recipientName', params.recipientName)
  if (params?.vendorName) query.set('vendorName', params.vendorName)
  if (params?.orderingCompanyName) query.set('orderingCompanyName', params.orderingCompanyName)
  if (params?.sortBy) query.set('sortBy', params.sortBy)
  if (params?.sortDir) query.set('sortDir', params.sortDir)
  if (params?.completedAtFrom) query.set('completedAtFrom', params.completedAtFrom)
  if (params?.completedAtTo) query.set('completedAtTo', params.completedAtTo)
  if (params?.view) query.set('view', params.view)
  if (page !== undefined) query.set('page', String(page))
  if (size !== undefined) query.set('size', String(size))
  return query.toString()
}

export async function fetchOrders(params?: OrderSearchParams): Promise<Order[]> {
  const qs = buildOrderQuery(params, 0, 10000)
  const res = await fetchWithAuth(`/api/orders${qs ? `?${qs}` : ''}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발주 목록을 불러오지 못했습니다.')
  const data: PageResult<BackendOrder> = await res.json()
  return data.content.map(toFrontend)
}

export async function fetchOrdersPaged(params?: OrderSearchParams, page = 0, size = 20): Promise<PageResult<Order>> {
  const qs = buildOrderQuery(params, page, size)
  const res = await fetchWithAuth(`/api/orders${qs ? `?${qs}` : ''}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발주 목록을 불러오지 못했습니다.')
  const data: PageResult<BackendOrder> = await res.json()
  return { ...data, content: data.content.map(toFrontend) }
}

function refreshMemberSummary() {
  if (typeof window !== 'undefined') window.dispatchEvent(new Event('member-summary-refresh'))
}

export type OrderView = 'ORDERING' | 'VENDOR'

function viewQuery(view?: OrderView): string {
  return view ? `?view=${view}` : ''
}

export async function fetchOrder(id: string, view?: OrderView): Promise<Order> {
  const res = await fetchWithAuth(`/api/orders/${id}${viewQuery(view)}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발주 정보를 불러오지 못했습니다.')
  return toFrontend(await res.json())
}

export type AmountPreview = { unitPrice: number; amount: number; adjustAmount: number; totalAmount: number }

export type AmountPreviewPayload = {
  orderId?: number
  vendorId: number
  productId: number
  quantity: number
  extraCost?: number
}

export async function previewOrderAmount(payload: AmountPreviewPayload): Promise<AmountPreview> {
  const res = await fetchWithAuth('/api/orders/amount-preview', {
    method: 'POST',
    headers: authHeaders(),
    body: JSON.stringify(payload),
  })
  if (!res.ok) throw new Error('금액을 계산하지 못했습니다.')
  return res.json()
}

/**
 * requestKey: 발주 화면마다 하나 만든 고유키. 응답이 끊겨 다시 눌러도 서버가 같은 주문을 돌려줘 중복 발주가 생기지 않는다.
 */
export async function createOrder(payload: CreateOrderPayload, requestKey?: string): Promise<Order> {
  const res = await fetchWithAuth('/api/orders', {
    method: 'POST',
    headers: requestKey ? { ...authHeaders(), 'Idempotency-Key': requestKey } : authHeaders(),
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '발주 등록에 실패했습니다.')
  }
  refreshMemberSummary()
  return toFrontend(await res.json())
}

export async function updateOrder(id: string, payload: UpdateOrderPayload): Promise<Order> {
  const res = await fetchWithAuth(`/api/orders/${id}`, {
    method: 'PUT',
    headers: authHeaders(),
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '발주 수정에 실패했습니다.')
  }
  refreshMemberSummary()
  return toFrontend(await res.json())
}

export type PhotoResult = {
  id: number
  orderId: number
  photoUrl: string
  photoType: 'STORE' | 'SITE'
  isSendToCustomer: boolean
  uploadedAt: string | null
}

export async function fetchAllPhotos(): Promise<PhotoResult[]> {
  const res = await fetchWithAuth('/api/photos', { headers: authHeaders() })
  if (!res.ok) throw new Error('사진 목록을 불러오지 못했습니다.')
  return res.json()
}

export async function fetchPhotos(orderId: string): Promise<PhotoResult[]> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/photos`, { headers: authHeaders() })
  if (!res.ok) throw new Error('사진 목록을 불러오지 못했습니다.')
  return res.json()
}

export async function uploadPhotos(orderId: string, files: File[], photoType: 'STORE' | 'SITE'): Promise<PhotoResult[]> {
  const formData = new FormData()
  files.forEach((f) => formData.append('files', f))
  formData.append('photoType', photoType)
  const res = await fetchWithAuth(`/api/orders/${orderId}/photos`, {
    method: 'POST',
    headers: authBearerHeader(),
    body: formData,
  })
  if (!res.ok) throw new Error('사진 업로드에 실패했습니다.')
  return res.json()
}

export async function selectPhoto(orderId: string, photoId: number, selected: boolean): Promise<PhotoResult> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/photos/${photoId}/select`, {
    method: 'PUT',
    headers: authHeaders(),
    body: JSON.stringify({ selected }),
  })
  if (!res.ok) throw new Error('사진 선택 변경에 실패했습니다.')
  return res.json()
}

export type OrderHistoryItem = {
  id: number
  orderId: number
  action: 'CREATED' | 'UPDATED' | 'STATUS_CHANGED'
  detail: string
  actorCompany: string | null
  actorName: string | null
  createdAt: string
}

export async function fetchOrderHistory(orderId: string, view?: OrderView): Promise<OrderHistoryItem[]> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/history${viewQuery(view)}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('이력을 불러오지 못했습니다.')
  return res.json()
}

export type ReceiptConfirmationResult = {
  id: number
  orderId: number
  receiverName: string | null
  receiverRelation: string | null
  delivered: boolean
  memo: string | null
  confirmedAt: string | null
  sitePhotoUrls: string[]
  storePhotoUrls: string[]
}

export async function fetchReceiptConfirmation(orderId: string): Promise<ReceiptConfirmationResult | null> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/receipt`, { headers: authHeaders() })
  if (res.status === 204) return null
  if (!res.ok) throw new Error('인수확인 정보를 불러오지 못했습니다.')
  return res.json()
}

export async function saveReceiptConfirmation(
  orderId: string,
  data: { receiverName: string; receiverRelation: string; delivered: boolean; memo: string; confirmedAt: string },
  siteFiles: File[],
  storeFiles: File[]
): Promise<ReceiptConfirmationResult> {
  const formData = new FormData()
  if (data.receiverName) formData.append('receiverName', data.receiverName)
  if (data.receiverRelation) formData.append('receiverRelation', data.receiverRelation)
  formData.append('delivered', String(data.delivered))
  if (data.memo) formData.append('memo', data.memo)
  if (data.confirmedAt) formData.append('confirmedAt', data.confirmedAt)
  siteFiles.forEach((f) => formData.append('siteFiles', f))
  storeFiles.forEach((f) => formData.append('storeFiles', f))
  const res = await fetchWithAuth(`/api/orders/${orderId}/receipt`, {
    method: 'POST',
    headers: authBearerHeader(),
    body: formData,
  })
  if (!res.ok) throw new Error('인수확인 저장에 실패했습니다.')
  return res.json()
}

export async function updateReceiptInfo(
  orderId: string,
  data: { receiverName: string; receiverRelation: string; delivered: boolean; memo: string; confirmedAt?: string }
): Promise<ReceiptConfirmationResult> {
  const params = new URLSearchParams()
  if (data.receiverName) params.append('receiverName', data.receiverName)
  if (data.receiverRelation) params.append('receiverRelation', data.receiverRelation)
  params.append('delivered', String(data.delivered))
  if (data.memo) params.append('memo', data.memo)
  if (data.confirmedAt) params.append('confirmedAt', data.confirmedAt)
  const res = await fetchWithAuth(`/api/orders/${orderId}/receipt/info?${params.toString()}`, {
    method: 'PATCH',
    headers: authHeaders(),
  })
  if (!res.ok) throw new Error('인수확인 정보 수정에 실패했습니다.')
  return res.json()
}

export async function uploadReceiptPhotos(orderId: string, files: File[], photoType: 'SITE' | 'STORE' = 'SITE'): Promise<ReceiptConfirmationResult> {
  const formData = new FormData()
  files.forEach((f) => formData.append('files', f))
  formData.append('photoType', photoType)
  const res = await fetchWithAuth(`/api/orders/${orderId}/receipt/photos`, {
    method: 'POST',
    headers: authBearerHeader(),
    body: formData,
  })
  if (!res.ok) throw new Error('배송사진 업로드에 실패했습니다.')
  return res.json()
}

export type SmsMessageResult = {
  id: number
  orderId: number
  receiver: string
  message: string | null
  status: 'SUCCESS' | 'FAIL'
  failReason: string | null
  aligoMsgId: string | null
  sentAt: string | null
  imageUrl: string | null
  channel: 'SMS' | 'ALIMTALK'
  templateCode: string | null
  isReplaced: boolean
}

export async function fetchSmsMessages(orderId: string): Promise<SmsMessageResult[]> {
  const res = await fetchWithAuth(`/api/messages/order/${orderId}?channel=SMS`, { headers: authHeaders() })
  if (!res.ok) throw new Error('발송 내역을 불러오지 못했습니다.')
  return res.json()
}

export async function fetchAlimtalkMessages(orderId: string): Promise<SmsMessageResult[]> {
  const res = await fetchWithAuth(`/api/messages/order/${orderId}?channel=ALIMTALK`, { headers: authHeaders() })
  if (!res.ok) throw new Error('알림톡 내역을 불러오지 못했습니다.')
  return res.json()
}

export type ReferencePhotoResult = {
  id: number
  orderId: number
  photoUrl: string
  uploadedAt: string | null
}

export async function fetchReferencePhotos(orderId: string): Promise<ReferencePhotoResult[]> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/reference-photos`, { headers: authHeaders() })
  if (!res.ok) throw new Error('참고 이미지를 불러오지 못했습니다.')
  return res.json()
}

export async function uploadReferencePhotos(orderId: string, files: File[]): Promise<ReferencePhotoResult[]> {
  const formData = new FormData()
  files.forEach((f) => formData.append('files', f))
  const res = await fetchWithAuth(`/api/orders/${orderId}/reference-photos`, {
    method: 'POST',
    headers: authBearerHeader(),
    body: formData,
  })
  if (!res.ok) throw new Error('참고 이미지 업로드에 실패했습니다.')
  return res.json()
}

export async function resendMms(orderId: string): Promise<void> {
  const res = await fetchWithAuth(`/api/orders/${orderId}/resend`, {
    method: 'POST',
    headers: authHeaders(),
  })
  if (!res.ok) throw new Error('재발송에 실패했습니다.')
}

export async function downloadOrdersExcel(orderIds: string[]): Promise<void> {
  const res = await fetchWithAuth('/api/orders/export/excel', {
    method: 'POST',
    headers: authHeaders(),
    body: JSON.stringify({ orderIds: orderIds.map(Number) }),
  })
  if (!res.ok) throw new Error('엑셀 다운로드에 실패했습니다.')
  const blob = await res.blob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  const today = new Date().toISOString().slice(0, 10).replace(/-/g, '')
  a.href = url
  a.download = `orders_${today}.xlsx`
  a.click()
  URL.revokeObjectURL(url)
}

async function adjustmentRequest<T>(path: string, method: 'GET' | 'POST', body: unknown, failMessage: string): Promise<T> {
  const res = await fetchWithAuth(`/api/orders/${path}`, {
    method,
    headers: authHeaders(),
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? failMessage)
  }
  return res.json()
}

export function fetchPriceAdjustments(orderId: string, view?: OrderView): Promise<PriceAdjustment[]> {
  return adjustmentRequest(`${orderId}/price-adjustments${viewQuery(view)}`, 'GET', undefined, '금액 수정 내역을 불러오지 못했습니다.')
}

export async function requestPriceAdjustment(orderId: string, newTotalAmount: number, reason: string): Promise<PriceAdjustment> {
  const result = await adjustmentRequest<PriceAdjustment>(`${orderId}/price-adjustments`, 'POST',
    { newTotalAmount, reason }, '금액 수정 요청에 실패했습니다.')
  refreshMemberSummary()
  return result
}

export async function acceptPriceAdjustment(orderId: string, adjustmentId: number): Promise<PriceAdjustment> {
  const result = await adjustmentRequest<PriceAdjustment>(`${orderId}/price-adjustments/${adjustmentId}/accept`, 'POST',
    undefined, '금액 수정 승인에 실패했습니다.')
  refreshMemberSummary()
  return result
}

export async function rejectPriceAdjustment(orderId: string, adjustmentId: number, reason: string): Promise<PriceAdjustment> {
  return adjustmentRequest(`${orderId}/price-adjustments/${adjustmentId}/reject`, 'POST',
    { reason }, '금액 수정 거절에 실패했습니다.')
}

export async function deleteOrder(id: string): Promise<void> {
  const res = await fetchWithAuth(`/api/orders/${id}`, {
    method: 'DELETE',
    headers: authHeaders(),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '주문서 삭제에 실패했습니다.')
  }
  refreshMemberSummary()
}

export async function updateOrderStatus(id: string, action: string, photoUrls?: string[]): Promise<Order> {
  const res = await fetchWithAuth(`/api/orders/${id}/status`, {
    method: 'PUT',
    headers: authHeaders(),
    body: JSON.stringify({ action, photoUrls: photoUrls ?? [] }),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '상태 변경에 실패했습니다.')
  }
  refreshMemberSummary()
  return toFrontend(await res.json())
}
