'use client'

import { useState, useEffect, useRef } from 'react'
import {
  fetchOrder, updateOrder, updateOrderStatus, deleteOrder,
  fetchOrderHistory, fetchReceiptConfirmation,
  fetchPriceAdjustments, requestPriceAdjustment, acceptPriceAdjustment, rejectPriceAdjustment,
  fetchSmsMessages, fetchAlimtalkMessages, resendMms, previewOrderAmount,
  OrderView, OrderHistoryItem, ReceiptConfirmationResult, SmsMessageResult,
} from '@/lib/api/orderApi'
import { Order, PriceAdjustment } from '@/types/order'
import { orderTotalOf } from '@/lib/utils/orderAmount'
import { canOrder, isSuperAdmin as sessionIsSuperAdmin, isVendorSideOf } from '@/lib/session'

export type AdjustDialogMode = 'request' | 'decide' | 'confirmAccept' | 'reject'

interface Options {
  onUpdated?: () => void
  onClose: () => void
  view?: OrderView
}

export function useOrderDetail(orderId: string, { onUpdated, onClose, view }: Options) {
  const [order, setOrder] = useState<Order | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [isEditing, setIsEditing] = useState(false)
  const [draft, setDraft] = useState<Order | null>(null)
  const [adjustDialog, setAdjustDialog] = useState<AdjustDialogMode | null>(null)
  const [adjustNewTotal, setAdjustNewTotal] = useState('')
  const [adjustReason, setAdjustReason] = useState('')
  const [adjustError, setAdjustError] = useState<string | null>(null)
  const [adjustments, setAdjustments] = useState<PriceAdjustment[]>([])
  const [confirmDelete, setConfirmDelete] = useState(false)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const isSuperAdmin = typeof window !== 'undefined' && sessionIsSuperAdmin()
  const vendorSide = typeof window !== 'undefined' && order !== null && isVendorSideOf(order)
  const canEdit = !vendorSide
  const superVendorView = isSuperAdmin && view === 'VENDOR'
  const canRequestAdjust = (isSuperAdmin && !superVendorView) || (typeof window !== 'undefined' && canOrder() && !vendorSide)
  const canDecideAdjust = isSuperAdmin || vendorSide
  const [saveError, setSaveError] = useState<string | null>(null)
  const [receiptConfirmation, setReceiptConfirmation] = useState<ReceiptConfirmationResult | null>(null)
  const [history, setHistory] = useState<OrderHistoryItem[]>([])
  const [smsMessages, setSmsMessages] = useState<SmsMessageResult[]>([])
  const [alimtalkMessages, setAlimtalkMessages] = useState<SmsMessageResult[]>([])
  const [resending, setResending] = useState(false)
  const [completeDialogOpen, setCompleteDialogOpen] = useState(false)
  const [selectedPhotoUrls, setSelectedPhotoUrls] = useState<string[]>([])
  const [selectedProductId, setSelectedProductId] = useState('')
  const [previewing, setPreviewing] = useState(false)
  const [previewFailed, setPreviewFailed] = useState(false)
  const previewTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const previewSeq = useRef(0)

  useEffect(() => {
    Promise.all([
      fetchOrder(orderId, view),
      fetchReceiptConfirmation(orderId).catch(() => null),
      fetchOrderHistory(orderId, view).catch(() => []),
      fetchSmsMessages(orderId).catch(() => []),
      fetchAlimtalkMessages(orderId).catch(() => []),
      fetchPriceAdjustments(orderId, view).catch(() => []),
    ]).then(([orderData, receipt, hist, sms, alimtalk, adjs]) => {
      setOrder(orderData)
      setDraft(orderData)
      setReceiptConfirmation(receipt)
      setHistory(hist)
      setSmsMessages(sms)
      setAlimtalkMessages(alimtalk)
      setAdjustments(adjs)
    }).catch(() => setLoadError('발주 정보를 불러오지 못했습니다.'))
      .finally(() => setLoading(false))
  }, [orderId, view])

  const hasSitePhotos = (receiptConfirmation?.sitePhotoUrls.length ?? 0) > 0
  const hasPhotos = hasSitePhotos || (receiptConfirmation?.storePhotoUrls.length ?? 0) > 0
  const hasSmsFailure = smsMessages.some((m) => m.status === 'FAIL')
  const hasAlimtalkFailure = alimtalkMessages.some((m) => m.status === 'FAIL')

  async function reloadForView(updated: Order): Promise<Order> {
    if (!superVendorView) return updated
    try {
      return await fetchOrder(orderId, view)
    } catch {
      return updated
    }
  }

  function resetPreview() {
    if (previewTimer.current) clearTimeout(previewTimer.current)
    previewSeq.current += 1
    setPreviewing(false)
    setPreviewFailed(false)
  }

  async function startEdit() {
    if (!order) return
    let base = order
    if (superVendorView) {
      try {
        base = await fetchOrder(orderId)
      } catch {
        setSaveError('수정할 주문 정보를 불러오지 못했습니다.')
        return
      }
    }
    resetPreview()
    setDraft({ ...base })
    setSelectedProductId(base.productId ? String(base.productId) : '')
    setIsEditing(true)
    setSaveError(null)
  }

  function cancelEdit() {
    resetPreview()
    setDraft(order)
    setIsEditing(false)
    setSaveError(null)
  }

  function requestPreview(next: { vendorId?: string; productId: string; quantity: number; extraCost?: number }) {
    if (previewTimer.current) clearTimeout(previewTimer.current)
    const seq = ++previewSeq.current
    if (!next.vendorId || !next.productId || !(next.quantity >= 1)) {
      setPreviewing(false)
      setPreviewFailed(false)
      return
    }
    setPreviewing(true)
    setPreviewFailed(false)
    previewTimer.current = setTimeout(() => {
      previewOrderAmount({
        orderId: Number(orderId),
        vendorId: Number(next.vendorId),
        productId: Number(next.productId),
        quantity: next.quantity,
        extraCost: next.extraCost,
      })
        .then((p) => {
          if (seq !== previewSeq.current) return
          setDraft((prev) => prev ? { ...prev, amount: p.amount } : prev)
          setPreviewing(false)
        })
        .catch(() => {
          if (seq !== previewSeq.current) return
          setPreviewFailed(true)
          setPreviewing(false)
        })
    }, 300)
  }

  async function saveEdit() {
    if (!draft) return
    if (!draft.vendorId) {
      setSaveError('수주업체를 선택해 주세요.')
      return
    }
    if (draft.eventType === '결혼식' && draft.messageSchedule !== 'scheduled') {
      setSaveError('결혼식 주문은 사진 예약발송 시각을 반드시 설정해주세요.')
      return
    }
    setSaving(true)
    setSaveError(null)
    try {
      const updated = await updateOrder(orderId, {
        vendorId: Number(draft.vendorId),
        ...(selectedProductId ? { productId: Number(selectedProductId) } : {}),
        productName: draft.productName,
        quantity: draft.quantity,
        amount: draft.amount,
        ...(isSuperAdmin ? { vendorAmount: draft.vendorAmount } : {}),
        extraCost: draft.extraCost,
        deliveryDate: draft.deliveryAt.slice(0, 10),
        deliveryTimeType: draft.deliveryTimeType ?? '',
        deliveryTimeHour: draft.deliveryTimeHour ?? '',
        deliveryTimeMinute: draft.deliveryTimeMinute ?? '',
        deliveryTimeCustom: draft.deliveryTimeCustom ?? '',
        address: draft.address,
        addressDetail: draft.addressDetail ?? '',
        eventType: draft.eventType ?? '기타',
        placeName: draft.placeName ?? '',
        roomName: draft.roomName ?? '',
        eventInfo: draft.eventInfo ?? '',
        ribbonLeft: draft.ribbonLeft ?? '',
        ribbonRight: draft.ribbonRight ?? '',
        ribbonExtras: draft.ribbonExtras ? JSON.stringify(draft.ribbonExtras) : undefined,
        ordererName: draft.ordererName,
        ordererPhone: draft.ordererPhone,
        recipientName: draft.recipientName ?? '',
        recipientPhone: draft.recipientPhone ?? '',
        sendPhotoToOrderer: draft.sendPhotoToOrderer,
        sendPhotoToRecipient: draft.sendPhotoToRecipient,
        messageSchedule: draft.messageSchedule ?? '',
        scheduledMessageHour: draft.scheduledMessageHour ?? '',
        scheduledMessageMinute: draft.scheduledMessageMinute ?? '',
        adminMemo: draft.adminMemo ?? '',
        vendorMemo: draft.vendorMemo ?? '',
      })
      resetPreview()
      const shown = await reloadForView(updated)
      setOrder(shown)
      setDraft(shown)
      setIsEditing(false)
      onUpdated?.()
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : '수정에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  function openCompleteDialog() {
    setSelectedPhotoUrls([])
    setCompleteDialogOpen(true)
  }

  function togglePhotoSelection(url: string) {
    setSelectedPhotoUrls((prev) =>
      prev.includes(url) ? prev.filter((u) => u !== url) : [...prev, url]
    )
  }

  async function handleComplete() {
    setCompleteDialogOpen(false)
    setSaving(true)
    setSaveError(null)
    try {
      const shown = await reloadForView(await updateOrderStatus(orderId, 'complete', selectedPhotoUrls))
      setOrder(shown)
      setDraft(shown)
      const [sms, alimtalk] = await Promise.all([
        fetchSmsMessages(orderId).catch(() => []),
        fetchAlimtalkMessages(orderId).catch(() => []),
      ])
      setSmsMessages(sms)
      setAlimtalkMessages(alimtalk)
      onUpdated?.()
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : '배송완료 처리에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  async function handleAccept() {
    setSaving(true)
    setSaveError(null)
    try {
      const shown = await reloadForView(await updateOrderStatus(orderId, 'accept'))
      setOrder(shown)
      setDraft(shown)
      onUpdated?.()
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : '수주 승인에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  async function handleReject() {
    setSaving(true)
    setSaveError(null)
    try {
      const shown = await reloadForView(await updateOrderStatus(orderId, 'reject'))
      setOrder(shown)
      setDraft(shown)
      onUpdated?.()
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : '수주 거절에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  async function handleResend() {
    setResending(true)
    setSaveError(null)
    try {
      await resendMms(orderId)
      const [sms, alimtalk] = await Promise.all([
        fetchSmsMessages(orderId).catch(() => []),
        fetchAlimtalkMessages(orderId).catch(() => []),
      ])
      setSmsMessages(sms)
      setAlimtalkMessages(alimtalk)
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : '재발송에 실패했습니다.')
    } finally {
      setResending(false)
    }
  }

  function openAdjustDialog(mode: AdjustDialogMode) {
    setAdjustNewTotal(mode === 'request' && order ? String(orderTotalOf(order)) : '')
    setAdjustReason('')
    setAdjustError(null)
    setAdjustDialog(mode)
  }

  function closeAdjustDialog() {
    setAdjustDialog(null)
    setAdjustError(null)
  }

  async function submitAdjust() {
    if (!adjustDialog || !order) return
    const reason = adjustReason.trim()
    const pendingId = order.pendingAdjustment?.id
    if (adjustDialog === 'request') {
      const next = Number(adjustNewTotal)
      if (adjustNewTotal.trim() === '' || !Number.isFinite(next) || next < 0) {
        setAdjustError('조정 후 주문금액을 0원 이상으로 입력해 주세요.')
        return
      }
      if (next === orderTotalOf(order)) {
        setAdjustError('현재 주문금액과 같습니다.')
        return
      }
      if (!reason) {
        setAdjustError('조정 사유를 입력해 주세요.')
        return
      }
    }
    if (adjustDialog === 'reject' && !reason) {
      setAdjustError('거절 사유를 입력해 주세요.')
      return
    }
    if ((adjustDialog === 'confirmAccept' || adjustDialog === 'reject') && pendingId == null) return
    setSaving(true)
    setAdjustError(null)
    try {
      if (adjustDialog === 'request') await requestPriceAdjustment(orderId, Number(adjustNewTotal), reason)
      else if (adjustDialog === 'confirmAccept') await acceptPriceAdjustment(orderId, pendingId!)
      else if (adjustDialog === 'reject') await rejectPriceAdjustment(orderId, pendingId!, reason)
      else return
      const [updated, hist, adjs] = await Promise.all([
        fetchOrder(orderId, view),
        fetchOrderHistory(orderId, view).catch(() => []),
        fetchPriceAdjustments(orderId, view).catch(() => []),
      ])
      setOrder(updated)
      setDraft(updated)
      setHistory(hist)
      setAdjustments(adjs)
      setAdjustDialog(null)
      onUpdated?.()
    } catch (e) {
      setAdjustError(e instanceof Error ? e.message : '처리에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  function openDeleteConfirm() {
    setConfirmDelete(true)
    setDeleteError(null)
  }

  function closeDeleteConfirm() {
    setConfirmDelete(false)
    setDeleteError(null)
  }

  async function handleDelete() {
    setSaving(true)
    setDeleteError(null)
    try {
      await deleteOrder(orderId)
      onUpdated?.()
      onClose()
    } catch (e) {
      setDeleteError(e instanceof Error ? e.message : '삭제에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  async function refreshAfterDeliveryComplete() {
    try {
      const [updated, receipt, sms, alimtalk] = await Promise.all([
        fetchOrder(orderId, view),
        fetchReceiptConfirmation(orderId).catch(() => null),
        fetchSmsMessages(orderId).catch(() => []),
        fetchAlimtalkMessages(orderId).catch(() => []),
      ])
      setOrder(updated)
      setDraft(updated)
      setReceiptConfirmation(receipt)
      setSmsMessages(sms)
      setAlimtalkMessages(alimtalk)
      onUpdated?.()
    } catch {}
  }

  function set<K extends keyof Order>(key: K, value: Order[K]) {
    setDraft((prev) => prev ? { ...prev, [key]: value } : prev)
  }

  return {
    orderId, view,
    previewing, previewFailed, requestPreview,
    order, draft, setDraft, loading, loadError,
    isEditing, saving, saveError, isSuperAdmin,
    canEdit,
    canRequestAdjust, canDecideAdjust,
    adjustDialog, adjustNewTotal, setAdjustNewTotal, adjustReason, setAdjustReason, adjustError, adjustments,
    receiptConfirmation, history, smsMessages, alimtalkMessages, resending,
    selectedProductId, setSelectedProductId,
    completeDialogOpen, setCompleteDialogOpen, selectedPhotoUrls,
    confirmDelete, deleteError,
    hasSitePhotos, hasPhotos, hasSmsFailure, hasAlimtalkFailure,
    startEdit, cancelEdit, saveEdit,
    openCompleteDialog, togglePhotoSelection, handleComplete,
    handleAccept, handleReject, handleResend,
    openAdjustDialog, closeAdjustDialog, submitAdjust,
    openDeleteConfirm, closeDeleteConfirm, handleDelete, refreshAfterDeliveryComplete,
    set,
  }
}

export type OrderDetail = ReturnType<typeof useOrderDetail>
export type LoadedOrderDetail = Omit<OrderDetail, 'order' | 'draft'> & { order: Order; draft: Order }
