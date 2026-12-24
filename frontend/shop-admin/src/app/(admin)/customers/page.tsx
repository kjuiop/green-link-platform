'use client'

import { Suspense, useEffect, useState } from 'react'
import Link from 'next/link'
import { useSearchParams } from 'next/navigation'
import { CustomerConversations } from '@/components/customers/CustomerConversations'
import { CustomerPoints } from '@/components/customers/CustomerPoints'
import { CustomerStatement } from '@/components/customers/CustomerStatement'
import { CustomerProfileDialog } from '@/components/customers/CustomerProfileDialog'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { fetchBrands } from '@/lib/api/brandApi'
import { fetchCustomer, fetchCustomers, saveCustomerMemo } from '@/lib/api/customerApi'
import { formatPhone } from '@/lib/phone'
import { useSession } from '@/lib/useSession'
import type { Brand } from '@/types/brand'
import {
  CUSTOMER_MEMO_MAX,
  CUSTOMER_SEGMENT_LABEL,
  CUSTOMER_SEGMENT_OPTIONS,
  CUSTOMER_TYPE_LABEL,
  CUSTOMER_TYPE_OPTIONS,
  LOGIN_METHOD_LABEL,
  type AdminCustomerDetail,
  type AdminCustomerPage,
  type CustomerSegmentFilter,
  type CustomerTypeFilter,
} from '@/types/customer'
import { ORDER_STATUS_LABEL, PAYMENT_TERMS_LABEL } from '@/types/order'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'
const PAGE_SIZE = 20

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

function dateTime(value: string | null): string {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

function date(value: string | null): string {
  return value ? value.slice(0, 10) : '-'
}

function phone(value: string): string {
  return formatPhone(value)
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

function Badge({ map, value }: { map: Record<string, { label: string; className: string }>; value: string }) {
  const s = map[value]
  return (
    <span
      className={`inline-block whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ${
        s?.className ?? 'bg-gray-100 text-gray-700'
      }`}
    >
      {s?.label ?? value}
    </span>
  )
}

/** 유형 배지 옆 보조 표시: 회원은 가입 방식, 탈퇴한 적 있는 비회원은 "탈퇴" */
function TypeNote({ loginMethod, withdrawn }: { loginMethod: AdminCustomerDetail['loginMethod']; withdrawn: boolean }) {
  if (loginMethod) return <span className="ml-1.5 whitespace-nowrap text-xs text-gray-500">{LOGIN_METHOD_LABEL[loginMethod]}</span>
  if (withdrawn) return <span className="ml-1.5 whitespace-nowrap text-xs text-gray-400">탈퇴</span>
  return null
}

function InfoRow({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex gap-3 py-1.5 text-sm">
      <dt className="w-20 shrink-0 text-gray-500">{label}</dt>
      <dd className="min-w-0 flex-1 break-words">{children}</dd>
    </div>
  )
}

export default function CustomersPage() {
  return (
    <Suspense>
      <CustomersView />
    </Suspense>
  )
}

/** 고객 관리 — 슈퍼·파트너·브랜드 관리자 공용. 고객은 주문서의 보내는 분 휴대폰 기준(브랜드별) */
function CustomersView() {
  const { session } = useSession()
  const searchParams = useSearchParams()

  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandsError, setBrandsError] = useState(false)
  const [brandId, setBrandId] = useState<number | null>(null)

  const [type, setType] = useState<CustomerTypeFilter>('ALL')
  const [segment, setSegment] = useState<CustomerSegmentFilter>('ALL')
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)

  const [data, setData] = useState<AdminCustomerPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  // ?customerId= 로 들어오면(입금·미수 선수금 탭 등, #1119) 그 고객 상세를 바로 연다
  const [selectedId, setSelectedId] = useState<number | null>(() => Number(searchParams.get('customerId')) || null)
  const [detail, setDetail] = useState<AdminCustomerDetail | null>(null)
  const [detailError, setDetailError] = useState('')
  const [memo, setMemo] = useState('')
  const [saving, setSaving] = useState(false)
  const [memoError, setMemoError] = useState('')
  const [memoSaved, setMemoSaved] = useState(false)
  /** 등록·수정 팝업: 'create' 등록, 'edit' 지금 상세 수정. 열 때마다 key 로 새로 마운트 */
  const [profileDialog, setProfileDialog] = useState<null | 'create' | 'edit'>(null)
  const [dialogKey, setDialogKey] = useState(0)

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchBrands()
      .then((result) => {
        if (cancelled) return
        setBrands(result)
        const wanted = Number(searchParams.get('brandId'))
        const initial = result.find((b) => b.id === wanted)?.id ?? result[0]?.id ?? null
        setBrandId((current) => current ?? initial)
      })
      .catch(() => { if (!cancelled) setBrandsError(true) })
    return () => { cancelled = true }
    // 처음 들어올 때의 brandId 쿼리만 쓴다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [session])

  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchCustomers(brandId, { type, segment, keyword, page, size: PAGE_SIZE })
      .then((result) => {
        if (cancelled) return
        setData(result)
        setLoadError('')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '고객 목록을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, type, segment, keyword, page, reloadKey])

  useEffect(() => {
    if (brandId === null || selectedId === null) return
    let cancelled = false
    fetchCustomer(brandId, selectedId)
      .then((result) => {
        if (cancelled) return
        setDetail(result)
        setMemo(result.memo ?? '')
      })
      .catch((e) => { if (!cancelled) setDetailError(errorMessage(e, '고객 정보를 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [brandId, selectedId])

  function resetView() {
    setData(null)
    setLoadError('')
  }

  function openDetail(id: number) {
    setDetail(null)
    setDetailError('')
    setMemo('')
    setMemoError('')
    setMemoSaved(false)
    setSelectedId(id)
  }

  function closeDetail() {
    setSelectedId(null)
    setDetail(null)
    setDetailError('')
    setMemoError('')
    setMemoSaved(false)
  }

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setType('ALL')
    setSegment('ALL')
    setKeywordInput('')
    setKeyword('')
    setPage(0)
    closeDetail()
    resetView()
  }

  function changeType(next: CustomerTypeFilter) {
    setType(next)
    setPage(0)
    resetView()
  }

  function changeSegment(next: CustomerSegmentFilter) {
    setSegment(next)
    setPage(0)
    resetView()
  }

  function openProfileDialog(mode: 'create' | 'edit') {
    setDialogKey((k) => k + 1)
    setProfileDialog(mode)
  }

  function onProfileSaved(saved: AdminCustomerDetail) {
    setProfileDialog(null)
    setReloadKey((k) => k + 1)
    if (saved.id === selectedId) {
      setDetail(saved)
      setMemo(saved.memo ?? '')
    } else {
      // 새로 등록한 고객은 상세를 바로 연다
      openDetail(saved.id)
    }
  }

  function openExisting(id: number) {
    setProfileDialog(null)
    if (id !== selectedId) openDetail(id)
  }

  function submitKeyword() {
    setKeyword(keywordInput)
    setPage(0)
    resetView()
  }

  function movePage(delta: number) {
    setPage((p) => p + delta)
    resetView()
  }

  async function submitMemo() {
    if (brandId === null || detail === null || saving) return
    setSaving(true)
    setMemoError('')
    setMemoSaved(false)
    try {
      const saved = await saveCustomerMemo(brandId, detail.id, memo)
      setDetail(saved)
      setMemo(saved.memo ?? '')
      setMemoSaved(true)
      setReloadKey((k) => k + 1)
    } catch (e) {
      setMemoError(errorMessage(e, '메모를 저장하지 못했습니다.'))
    } finally {
      setSaving(false)
    }
  }

  const items = data?.items ?? []
  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1
  const memoChanged = detail !== null && memo.trim() !== (detail.memo ?? '')
  const memoTooLong = memo.trim().length > CUSTOMER_MEMO_MAX

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">고객 관리</h1>
        {brands && brands.length > 0 && (
          <div className="flex items-center gap-2">
          <Button size="sm" onClick={() => openProfileDialog('create')} disabled={brandId === null}>고객 등록</Button>
          <select
            aria-label="브랜드 선택"
            className={SELECT_CLASS}
            value={brandId ?? ''}
            onChange={(e) => changeBrand(e.target.value)}
          >
            {brands.map((b) => (
              <option key={b.id} value={b.id}>{b.name}</option>
            ))}
          </select>
          </div>
        )}
      </div>

      {brandsError ? (
        <p className="py-8 text-center text-sm text-red-500">브랜드 목록을 불러오지 못했습니다.</p>
      ) : brands === null ? (
        <Skeleton className="h-24 w-full" />
      ) : brands.length === 0 ? (
        <Card>
          <CardContent>
            <p className="py-8 text-center text-sm text-gray-400">
              브랜드가 없습니다. 브랜드 관리에서 브랜드를 먼저 만드세요.
            </p>
          </CardContent>
        </Card>
      ) : (
        <>
          <Card>
            <CardContent className="space-y-3">
              <div className="flex flex-wrap items-center gap-2">
                <select
                  aria-label="고객 유형 필터"
                  className={SELECT_CLASS}
                  value={type}
                  onChange={(e) => changeType(e.target.value as CustomerTypeFilter)}
                >
                  {CUSTOMER_TYPE_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>{o.label}</option>
                  ))}
                </select>
                <select
                  aria-label="거래처 구분 필터"
                  className={SELECT_CLASS}
                  value={segment}
                  onChange={(e) => changeSegment(e.target.value as CustomerSegmentFilter)}
                >
                  {CUSTOMER_SEGMENT_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>{o.label}</option>
                  ))}
                </select>
                <Input
                  className="min-w-40 flex-1 sm:max-w-72"
                  placeholder="이름·회사명·전화·사업자번호 검색"
                  aria-label="고객 검색"
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && submitKeyword()}
                />
                <Button size="sm" variant="outline" onClick={submitKeyword}>검색</Button>
                <Button
                  size="sm"
                  variant="outline"
                  className="ml-auto"
                  onClick={() => { resetView(); setReloadKey((k) => k + 1) }}
                >
                  새로고침
                </Button>
              </div>
              <p className="text-xs text-gray-400">
                주문서의 보내는 분 휴대폰으로 고객을 묶어요. 유선 번호 거래처는 [고객 등록]으로 먼저 등록하면 그 번호 주문이 연결돼요. 가입 전 고객은 비회원이고, 회원가입하거나 카카오로 로그인하면 같은 번호의 비회원이 회원으로 바뀌어요. 탈퇴하면 주문 기록은 남고 비회원으로 돌아가요.
              </p>
            </CardContent>
          </Card>

          <Card>
            <CardContent>
              {loadError ? (
                <p className="py-8 text-center text-sm text-red-500">{loadError}</p>
              ) : data === null ? (
                <div className="space-y-2">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : items.length === 0 ? (
                <p className="py-8 text-center text-sm text-gray-400">
                  {data.total === 0 && !keyword && type === 'ALL' && segment === 'ALL' ? '아직 고객이 없습니다.' : '조건에 맞는 고객이 없습니다.'}
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>유형</TableHead>
                        <TableHead>구분</TableHead>
                        <TableHead>이름</TableHead>
                        <TableHead>전화</TableHead>
                        <TableHead className="text-right">결제 주문</TableHead>
                        <TableHead className="text-right">결제 합계</TableHead>
                        <TableHead>최근 주문</TableHead>
                        <TableHead>메모</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {items.map((c) => (
                        <TableRow
                          key={c.id}
                          className="cursor-pointer hover:bg-gray-50"
                          tabIndex={0}
                          onClick={() => openDetail(c.id)}
                          onKeyDown={(e) => e.key === 'Enter' && openDetail(c.id)}
                        >
                          <TableCell className="whitespace-nowrap">
                            <Badge map={CUSTOMER_TYPE_LABEL} value={c.type} />
                            <TypeNote loginMethod={c.loginMethod} withdrawn={!!c.withdrawnAt} />
                          </TableCell>
                          <TableCell className="whitespace-nowrap">
                            <Badge map={CUSTOMER_SEGMENT_LABEL} value={c.segment} />
                          </TableCell>
                          <TableCell className="whitespace-nowrap font-medium">
                            {c.name}
                            {c.companyName && c.companyName !== c.name && (
                              <span className="ml-1 text-xs font-normal text-gray-500">{c.companyName}</span>
                            )}
                          </TableCell>
                          <TableCell className="whitespace-nowrap">{phone(c.phone)}</TableCell>
                          <TableCell className="whitespace-nowrap text-right">{c.orderCount.toLocaleString('ko-KR')}건</TableCell>
                          <TableCell className="whitespace-nowrap text-right">{won(c.paidAmount)}</TableCell>
                          <TableCell className="whitespace-nowrap">{date(c.lastOrderAt)}</TableCell>
                          <TableCell className="max-w-56 truncate text-gray-500">{c.memoPreview ?? ''}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              )}

              {data && data.total > 0 && (
                <div className="mt-3 flex items-center justify-between text-xs text-gray-500">
                  <span>총 {data.total.toLocaleString('ko-KR')}명</span>
                  <div className="flex items-center gap-2">
                    <Button size="sm" variant="outline" disabled={page === 0} onClick={() => movePage(-1)}>
                      이전
                    </Button>
                    <span>{page + 1} / {totalPages}</span>
                    <Button size="sm" variant="outline" disabled={page + 1 >= totalPages} onClick={() => movePage(1)}>
                      다음
                    </Button>
                  </div>
                </div>
              )}
            </CardContent>
          </Card>
        </>
      )}

      <Sheet open={selectedId !== null} onOpenChange={(open) => { if (!open) closeDetail() }}>
        <SheetContent className="overflow-y-auto data-[side=right]:sm:max-w-lg">
          <SheetHeader>
            <SheetTitle>고객 정보</SheetTitle>
          </SheetHeader>
          <div className="px-4 pb-6">
            {detailError ? (
              <p className="py-8 text-center text-sm text-red-500">{detailError}</p>
            ) : detail === null ? (
              <div className="space-y-2">
                <Skeleton className="h-6 w-1/2" />
                <Skeleton className="h-24 w-full" />
                <Skeleton className="h-24 w-full" />
              </div>
            ) : (
              <div className="space-y-5">
                <div className="flex items-center gap-2">
                  <span className="text-base font-semibold">{detail.name}</span>
                  <Badge map={CUSTOMER_TYPE_LABEL} value={detail.type} />
                  <Badge map={CUSTOMER_SEGMENT_LABEL} value={detail.profile.segment} />
                  <Button size="sm" variant="outline" className="ml-auto" onClick={() => openProfileDialog('edit')}>
                    정보 수정
                  </Button>
                </div>

                <dl>
                  <InfoRow label="전화">
                    <a href={`tel:${detail.phone}`} className="text-green-700 underline-offset-2 hover:underline">
                      {phone(detail.phone)}
                    </a>
                  </InfoRow>
                  {detail.profile.companyName && <InfoRow label="회사명">{detail.profile.companyName}</InfoRow>}
                  {detail.profile.contactName && <InfoRow label="담당자">{detail.profile.contactName}</InfoRow>}
                  {detail.profile.bizNo && (
                    <InfoRow label="사업자번호">
                      {detail.profile.bizNo.replace(/^(\d{3})(\d{2})(\d{5})$/, '$1-$2-$3')}
                    </InfoRow>
                  )}
                  {detail.profile.email && <InfoRow label="이메일">{detail.profile.email}</InfoRow>}
                  {detail.profile.paymentTerms && (
                    <InfoRow label="결제조건">{PAYMENT_TERMS_LABEL[detail.profile.paymentTerms]}</InfoRow>
                  )}
                  <InfoRow label="결제 주문">
                    {detail.orderCount.toLocaleString('ko-KR')}건 · {won(detail.paidAmount)}
                  </InfoRow>
                  <InfoRow label="등록">{dateTime(detail.createdAt)}</InfoRow>
                  <InfoRow label="최근 주문">{dateTime(detail.lastOrderAt)}</InfoRow>
                  {detail.loginMethod && (
                    <>
                      <InfoRow label="가입 방식">{LOGIN_METHOD_LABEL[detail.loginMethod]}</InfoRow>
                      {detail.loginId && <InfoRow label="아이디">{detail.loginId}</InfoRow>}
                      <InfoRow label="가입일">{dateTime(detail.joinedAt)}</InfoRow>
                      <InfoRow label="광고 수신">
                        {detail.marketingAgreed ? `동의 · ${date(detail.marketingAgreedAt)}` : '미동의'}
                      </InfoRow>
                    </>
                  )}
                  {detail.withdrawnAt && <InfoRow label="탈퇴 이력">{dateTime(detail.withdrawnAt)}</InfoRow>}
                  {detail.profile.updatedAt && (
                    <InfoRow label="정보 수정">
                      {detail.profile.updatedByName ?? '관리자'} · {dateTime(detail.profile.updatedAt)}
                    </InfoRow>
                  )}
                </dl>

                {brandId !== null && (
                  <CustomerPoints
                    key={`points-${detail.id}`}
                    brandId={brandId}
                    customerId={detail.id}
                    member={detail.type === 'MEMBER'}
                  />
                )}

                {brandId !== null && <CustomerStatement key={`statement-${detail.id}`} brandId={brandId} customerId={detail.id} />}

                <section className="space-y-2">
                  <label htmlFor="customer-memo" className="text-sm font-medium">메모</label>
                  <textarea
                    id="customer-memo"
                    rows={5}
                    value={memo}
                    onChange={(e) => { setMemo(e.target.value); setMemoSaved(false) }}
                    placeholder="성향·주의사항을 적어 두세요. 예) 리본 문구를 꼭 다시 확인해 달라고 함, 문자보다 전화 선호"
                    className="w-full resize-y rounded-md border border-gray-200 px-3 py-2 text-sm outline-none focus:border-gray-400"
                  />
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span className="text-gray-400">
                      {detail.memoUpdatedAt
                        ? `마지막 수정 ${detail.memoUpdatedByName ?? '관리자'} · ${dateTime(detail.memoUpdatedAt)}`
                        : '아직 메모가 없어요'}
                    </span>
                    <span className={memoTooLong ? 'text-red-600' : 'text-gray-400'}>
                      {memo.trim().length.toLocaleString('ko-KR')}/{CUSTOMER_MEMO_MAX.toLocaleString('ko-KR')}
                    </span>
                  </div>
                  {memoError && <p className="text-sm text-red-600">{memoError}</p>}
                  <div className="flex items-center gap-2">
                    <Button size="sm" disabled={saving || !memoChanged || memoTooLong} onClick={submitMemo}>
                      {saving ? '저장 중…' : '메모 저장'}
                    </Button>
                    {memoSaved && !memoChanged && <span className="text-xs text-emerald-600">저장했어요</span>}
                  </div>
                </section>

                <section className="space-y-2">
                  <p className="text-sm font-medium">주문 {detail.orders.length > 0 ? `(최근 ${detail.orders.length}건)` : ''}</p>
                  {detail.orders.length === 0 ? (
                    <p className="text-sm text-gray-400">주문이 없습니다.</p>
                  ) : (
                    <ul className="divide-y divide-gray-100 rounded-md border border-gray-100">
                      {detail.orders.map((o) => (
                        <li key={o.id} className="flex items-center justify-between gap-2 px-3 py-2 text-sm">
                          <div className="min-w-0">
                            <Link
                              href={`/orders?brandId=${brandId}&keyword=${encodeURIComponent(o.orderNo)}`}
                              className="font-medium text-green-700 hover:underline"
                            >
                              {o.orderNo}
                            </Link>
                            <p className="truncate text-xs text-gray-500">
                              {dateTime(o.createdAt)} · {o.itemSummary}
                            </p>
                          </div>
                          <div className="shrink-0 text-right">
                            <Badge map={ORDER_STATUS_LABEL} value={o.status} />
                            <p className="mt-0.5 text-xs text-gray-500">{won(o.totalAmount)}</p>
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}
                </section>

                {brandId !== null && (
                  <CustomerConversations key={detail.id} brandId={brandId} customerId={detail.id} />
                )}
              </div>
            )}
          </div>
        </SheetContent>
      </Sheet>

      {profileDialog !== null && brandId !== null && (profileDialog === 'create' || detail !== null) && (
        <CustomerProfileDialog
          key={dialogKey}
          brandId={brandId}
          detail={profileDialog === 'edit' ? detail : null}
          onClose={() => setProfileDialog(null)}
          onSaved={onProfileSaved}
          onOpenExisting={openExisting}
        />
      )}
    </div>
  )
}
