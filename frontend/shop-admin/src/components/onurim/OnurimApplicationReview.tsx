'use client'

import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { approveOnurimApplication, fetchOnurimApplicationsForReview, rejectOnurimApplication } from '@/lib/api/onurimApi'
import type { OnurimApplicationDetail, OnurimApplicationPage, OnurimApplicationStatus, OnurimCompanyType } from '@/types/onurim'

const PAGE_SIZE = 20
const MAX_REASON = 500

const TYPE_OPTIONS: { value: OnurimCompanyType; label: string }[] = [
  { value: 'ORDERING', label: '발주사' },
  { value: 'VENDOR', label: '수주사' },
  { value: 'BOTH', label: '수발주사' },
]

const STATUS_TABS: { value: OnurimApplicationStatus; label: string }[] = [
  { value: 'PENDING', label: '심사 대기' },
  { value: 'APPROVED', label: '승인' },
  { value: 'REJECTED', label: '반려' },
]

function typeLabel(t: OnurimCompanyType | null) {
  return TYPE_OPTIONS.find((o) => o.value === t)?.label ?? '-'
}

function dateLabel(iso: string | null) {
  return iso ? iso.slice(0, 16).replace('T', ' ') : '-'
}

function includesVendor(t: OnurimCompanyType) {
  return t === 'VENDOR' || t === 'BOTH'
}

function statusLabel(a: OnurimApplicationDetail) {
  if (a.status === 'PENDING') return '심사 대기'
  if (a.status === 'APPROVED') return `승인 (${typeLabel(a.approvedType)})`
  return '반려'
}

function Field({ label, value }: { label: string; value: string | null | undefined }) {
  return (
    <div className="flex gap-2 text-sm">
      <span className="w-28 shrink-0 text-gray-500">{label}</span>
      <span className="break-all">{value || '-'}</span>
    </div>
  )
}

function DocLink({ label, url }: { label: string; url: string | null }) {
  return (
    <div className="flex gap-2 text-sm">
      <span className="w-28 shrink-0 text-gray-500">{label}</span>
      {url ? (
        <a href={url} target="_blank" rel="noopener noreferrer" className="text-green-700 underline">
          첨부 서류 열기
        </a>
      ) : (
        <span className="text-gray-500">첨부 없음 (회사 등록 서류 사용)</span>
      )}
    </div>
  )
}

type Loaded = { key: string; data: OnurimApplicationPage | null; error: string }

/**
 * 슈퍼관리자의 온우림 이용 신청 심사(#1157) — 온우림 관리자 화면과 같은 목록·승인·반려.
 * 승인·반려는 온우림의 같은 처리로 반영된다(회사 온우림 사용·계좌·지역·shop 대리 발주·신청자 로그인).
 */
export function OnurimApplicationReview() {
  const [status, setStatus] = useState<OnurimApplicationStatus>('PENDING')
  const [page, setPage] = useState(0)
  const [reloadToken, setReloadToken] = useState(0)
  const [loaded, setLoaded] = useState<Loaded | null>(null)

  const [target, setTarget] = useState<OnurimApplicationDetail | null>(null)
  const [approveType, setApproveType] = useState<OnurimCompanyType>('ORDERING')
  const [rejecting, setRejecting] = useState(false)
  const [reason, setReason] = useState('')
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState('')

  const requestKey = `${status}|${page}|${reloadToken}`

  useEffect(() => {
    let cancelled = false
    fetchOnurimApplicationsForReview(status, page, PAGE_SIZE)
      .then((data) => { if (!cancelled) setLoaded({ key: requestKey, data, error: '' }) })
      .catch((e) => {
        if (!cancelled) setLoaded({ key: requestKey, data: null, error: e instanceof Error ? e.message : '목록을 불러오지 못했습니다.' })
      })
    return () => { cancelled = true }
  }, [status, page, requestKey])

  const loading = loaded?.key !== requestKey
  const rows = loaded?.data?.content ?? []
  const error = loading ? '' : loaded?.error ?? ''
  const totalPages = Math.max(1, loaded?.data?.totalPages ?? 1)

  function changeStatus(next: OnurimApplicationStatus) {
    setPage(0)
    setStatus(next)
  }

  function open(a: OnurimApplicationDetail) {
    setTarget(a)
    setApproveType(a.desiredType)
    setRejecting(false)
    setReason('')
    setSaveError('')
  }

  function close() {
    if (!saving) setTarget(null)
  }

  async function run(action: () => Promise<unknown>, failMessage: string) {
    setSaving(true)
    setSaveError('')
    try {
      await action()
      setTarget(null)
      setReloadToken((t) => t + 1)
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : failMessage)
    } finally {
      setSaving(false)
    }
  }

  const reasonValid = reason.trim().length > 0 && reason.trim().length <= MAX_REASON

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-bold">온우림 이용 신청</h1>
        <p className="mt-1 text-sm text-gray-500">
          파트너 회사가 신청한 온우림(발주·수주) 이용을 승인하거나 반려합니다. 승인하면 선택한 유형으로 회사가 활성화되고, 신청한 계정이 온우림에 로그인할 수 있습니다.
        </p>
      </div>

      <div className="flex gap-2">
        {STATUS_TABS.map((t) => (
          <Button
            key={t.value}
            size="sm"
            variant={status === t.value ? 'default' : 'outline'}
            className={status === t.value ? 'bg-green-600 hover:bg-green-700' : ''}
            onClick={() => changeStatus(t.value)}
          >
            {t.label}
          </Button>
        ))}
      </div>

      {error && <p className="text-sm text-red-500">{error}</p>}

      <Card>
        <CardContent className="p-0">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>회사</TableHead>
                <TableHead>신청자</TableHead>
                <TableHead>희망 유형</TableHead>
                <TableHead>신청일</TableHead>
                <TableHead>{status === 'PENDING' ? '상태' : '처리 결과'}</TableHead>
                <TableHead className="text-center">상세</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={6}><Skeleton className="h-6 w-full" /></TableCell>
                </TableRow>
              ) : rows.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={6} className="py-10 text-center text-sm text-gray-400">신청 내역이 없습니다.</TableCell>
                </TableRow>
              ) : (
                rows.map((a) => (
                  <TableRow key={a.id} className="hover:bg-gray-50">
                    <TableCell className="font-medium">{a.companyName ?? `#${a.companyId}`}</TableCell>
                    <TableCell className="text-sm text-gray-500">{a.applicantName ?? '-'}</TableCell>
                    <TableCell className="text-sm text-gray-500">{typeLabel(a.desiredType)}</TableCell>
                    <TableCell className="whitespace-nowrap text-sm text-gray-500">{dateLabel(a.createdAt)}</TableCell>
                    <TableCell className="text-sm text-gray-500">{statusLabel(a)}</TableCell>
                    <TableCell className="text-center">
                      <Button size="sm" variant="outline" className="h-7 text-xs" onClick={() => open(a)}>
                        {a.status === 'PENDING' ? '심사' : '보기'}
                      </Button>
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </CardContent>
      </Card>

      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-3 text-sm text-gray-600">
          <Button size="sm" variant="outline" disabled={page === 0 || loading} onClick={() => setPage((p) => p - 1)}>이전</Button>
          <span>{page + 1} / {totalPages}</span>
          <Button size="sm" variant="outline" disabled={page + 1 >= totalPages || loading} onClick={() => setPage((p) => p + 1)}>다음</Button>
        </div>
      )}

      {target && typeof document !== 'undefined' && createPortal(
        <div className="fixed inset-0 z-50 overflow-y-auto bg-black/40" onClick={close}>
          <div className="flex min-h-full items-center justify-center p-4">
            <div
              role="dialog"
              aria-modal="true"
              aria-label="온우림 이용 신청 심사"
              className="w-full max-w-lg space-y-4 rounded-lg bg-white p-5 shadow-xl"
              onClick={(e) => e.stopPropagation()}
            >
              <h2 className="text-lg font-semibold">온우림 이용 신청 · {target.companyName ?? `#${target.companyId}`}</h2>

              <div className="space-y-2">
                <Field label="신청자" value={target.applicantName} />
                <Field label="희망 유형" value={typeLabel(target.desiredType)} />
                <Field label="신청일" value={dateLabel(target.createdAt)} />
                <Field label="회사 전화" value={target.companyPhone} />
                <Field label="주소" value={[target.address, target.detailAddress].filter(Boolean).join(' ')} />
                <Field label="세금계산서 이메일" value={target.taxInvoiceEmail} />
                <Field label="메모" value={target.memo} />
                <DocLink label="사업자등록증 사본" url={target.businessRegUrl} />
                <DocLink label="통장 사본" url={target.bankBookUrl} />
                {includesVendor(target.desiredType) && (
                  <>
                    <Field label="팩스" value={target.faxNumber} />
                    <Field
                      label="정산 계좌"
                      value={[target.bankName, target.accountNumber, target.accountHolder].filter(Boolean).join(' ')}
                    />
                    <Field
                      label="활동 지역"
                      value={target.regions.map((r) => [r.sido, r.sigungu].filter(Boolean).join(' ')).join(', ')}
                    />
                  </>
                )}
                {target.status === 'REJECTED' && <Field label="반려 사유" value={target.rejectReason} />}
                {target.status !== 'PENDING' && <Field label="처리 시각" value={dateLabel(target.processedAt)} />}
              </div>

              {target.status === 'PENDING' && !rejecting && (
                <div className="space-y-1">
                  <p className="text-sm font-medium">승인할 이용 유형</p>
                  <div className="flex gap-2">
                    {TYPE_OPTIONS.map((o) => (
                      <Button
                        key={o.value}
                        size="sm"
                        variant={approveType === o.value ? 'default' : 'outline'}
                        className={approveType === o.value ? 'bg-green-600 hover:bg-green-700' : ''}
                        aria-pressed={approveType === o.value}
                        onClick={() => setApproveType(o.value)}
                        disabled={saving}
                      >
                        {o.label}
                      </Button>
                    ))}
                  </div>
                  <p className="text-xs text-gray-500">
                    희망 유형은 참고용이며 여기서 선택한 유형이 최종 적용됩니다. 발주사로 승인하면 팩스·계좌·지역 정보는 반영되지 않습니다.
                  </p>
                  {approveType !== 'VENDOR' && (
                    <p className="text-xs text-green-700">
                      발주사·수발주사로 승인하면 &apos;shop 대리 발주&apos;가 함께 켜집니다. (온우림 업체 계정관리 &gt; 기능 허용에서 끌 수 있어요)
                    </p>
                  )}
                </div>
              )}

              {target.status === 'PENDING' && rejecting && (
                <label className="block space-y-1">
                  <span className="text-sm font-medium">반려 사유</span>
                  <textarea
                    aria-label="반려 사유"
                    value={reason}
                    maxLength={MAX_REASON}
                    onChange={(e) => setReason(e.target.value)}
                    placeholder="신청자에게 표시됩니다."
                    rows={3}
                    className="w-full rounded-md border border-gray-200 px-3 py-2 text-sm"
                  />
                </label>
              )}

              {saveError && <p className="text-sm text-red-500">{saveError}</p>}

              <div className="flex justify-end gap-2">
                {target.status !== 'PENDING' ? (
                  <Button variant="outline" onClick={close}>닫기</Button>
                ) : rejecting ? (
                  <>
                    <Button variant="outline" onClick={() => setRejecting(false)} disabled={saving}>뒤로</Button>
                    <Button
                      variant="destructive"
                      disabled={!reasonValid || saving}
                      onClick={() => run(() => rejectOnurimApplication(target.id, reason.trim()), '반려하지 못했습니다.')}
                    >
                      {saving ? '처리 중...' : '반려'}
                    </Button>
                  </>
                ) : (
                  <>
                    <Button variant="outline" onClick={close} disabled={saving}>닫기</Button>
                    <Button variant="outline" onClick={() => setRejecting(true)} disabled={saving}>반려</Button>
                    <Button
                      className="bg-green-600 hover:bg-green-700"
                      disabled={saving}
                      onClick={() => run(() => approveOnurimApplication(target.id, approveType), '승인하지 못했습니다.')}
                    >
                      {saving ? '처리 중...' : `${typeLabel(approveType)}로 승인`}
                    </Button>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>,
        document.body,
      )}
    </div>
  )
}
