'use client'

import { useEffect, useState } from 'react'
import Link from 'next/link'
import { ClipboardList, PackageSearch, Sparkles } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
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
import { fetchDashboardSummary } from '@/lib/api/dashboardApi'
import { useSession } from '@/lib/useSession'
import { cn } from '@/lib/utils'
import type { Brand } from '@/types/brand'
import type { DashboardSummary } from '@/types/dashboard'
import { ONURIM_PROGRESS_LABEL, ORDER_STATUS_LABEL } from '@/types/order'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'

// 온우림 상품 관리는 슈퍼관리자 전용 메뉴라 superOnly 항목은 슈퍼관리자에게만 보인다 (#1216)
const QUICK_LINKS = [
  { href: '/orders', label: '주문 관리', desc: '들어온 주문을 확인합니다', icon: ClipboardList, superOnly: false },
  { href: '/onurim-products', label: '판매 상품', desc: '판매가와 노출 상품을 정합니다', icon: PackageSearch, superOnly: true },
  { href: '/ai-settings', label: 'AI 설정', desc: '부고·청첩 문구 AI 읽기를 설정합니다', icon: Sparkles, superOnly: false },
]

function won(value: number): string {
  return `${value.toLocaleString('ko-KR')}원`
}

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(5, 16)
}

/** 숫자 카드. href 가 있으면 그 조건의 주문 목록으로 간다 */
function StatCard({
  title,
  value,
  sub,
  href,
  tone = 'text-gray-900',
}: {
  title: string
  value: string
  sub?: string
  href?: string
  tone?: string
}) {
  const body = (
    <Card className={cn('h-full', href && 'transition-colors hover:bg-gray-50')}>
      <CardHeader className="pb-2">
        <CardTitle className="text-sm font-medium text-gray-600">{title}</CardTitle>
      </CardHeader>
      <CardContent>
        <p className={cn('text-2xl font-bold', tone)}>{value}</p>
        {sub && <p className="mt-1 text-xs text-gray-500">{sub}</p>}
      </CardContent>
    </Card>
  )
  return href ? <Link href={href}>{body}</Link> : body
}

export default function DashboardPage() {
  const { session } = useSession()
  const isSuper = session?.role === 'SUPER_ADMIN'
  const quickLinks = QUICK_LINKS.filter((link) => isSuper || !link.superOnly)
  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandId, setBrandId] = useState<number | null>(null)
  const [summary, setSummary] = useState<DashboardSummary | null>(null)
  const [error, setError] = useState(false)

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchBrands()
      .then((result) => {
        if (cancelled) return
        setBrands(result)
        setBrandId((current) => current ?? result[0]?.id ?? null)
      })
      .catch(() => { if (!cancelled) setError(true) })
    return () => { cancelled = true }
  }, [session])

  useEffect(() => {
    if (brandId === null) return
    let cancelled = false
    fetchDashboardSummary(brandId)
      .then((result) => {
        if (cancelled) return
        setSummary(result)
        setError(false)
      })
      .catch(() => { if (!cancelled) setError(true) })
    return () => { cancelled = true }
  }, [brandId])

  const ordersHref = (query: string) => `/orders?brandId=${brandId}&${query}`
  const loading = summary === null

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">대시보드</h1>
        {brands && brands.length > 1 && (
          <select
            aria-label="브랜드 선택"
            className={SELECT_CLASS}
            value={brandId ?? ''}
            onChange={(e) => {
              setSummary(null)
              setBrandId(Number(e.target.value))
            }}
          >
            {brands.map((b) => (
              <option key={b.id} value={b.id}>{b.name}</option>
            ))}
          </select>
        )}
      </div>

      {error ? (
        <Card>
          <CardContent className="py-8 text-center text-sm text-red-500">대시보드 정보를 불러오지 못했습니다.</CardContent>
        </Card>
      ) : brands === null ? (
        // 브랜드 목록을 받기 전에는 카드를 그리지 않는다(브랜드가 없으면 카드가 잠깐 보였다 사라짐)
        <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
          {[0, 1, 2, 3].map((i) => (
            <Skeleton key={i} className="h-24 w-full" />
          ))}
        </div>
      ) : brands.length === 0 ? (
        <Card>
          <CardContent className="space-y-3 py-8 text-center text-sm text-gray-500">
            <p>브랜드가 없습니다. 브랜드 관리에서 브랜드를 먼저 만드세요.</p>
            <Link
              href="/brands"
              className="inline-flex rounded-md bg-green-700 px-3 py-1.5 text-sm font-medium text-white hover:bg-green-800"
            >
              브랜드 관리로 이동
            </Link>
          </CardContent>
        </Card>
      ) : (
        <>
          <div className={cn('grid grid-cols-2 gap-4', isSuper ? 'lg:grid-cols-4' : 'lg:grid-cols-3')}>
            <StatCard
              title="오늘 주문"
              value={loading ? '-' : `${summary.todayOrders}건`}
              sub={loading ? undefined : `매출 ${won(summary.todayPaidAmount)}`}
              tone="text-blue-600"
            />
            <StatCard
              title="확인 필요"
              value={loading ? '-' : `${summary.attention}건`}
              sub={
                loading
                  ? undefined
                  : `발주 실패 ${summary.orderFailed} · 거절·취소 ${summary.rejectedOrCancelled} · 지연 ${summary.delayed}`
              }
              href={brandId !== null ? ordersHref('progress=ATTENTION') : undefined}
              tone={!loading && summary.attention > 0 ? 'text-red-600' : 'text-gray-900'}
            />
            <StatCard
              title="진행 중"
              value={loading ? '-' : `${summary.paymentPending + summary.waiting + summary.preparing}건`}
              sub={
                loading
                  ? undefined
                  : `결제 대기 ${summary.paymentPending} · 수락 대기 ${summary.waiting} · 준비 중 ${summary.preparing}`
              }
              tone="text-yellow-600"
            />
            {isSuper && (
              <StatCard
                title="판매 중 상품"
                value={loading ? '-' : `${summary.exposedProducts}개`}
                sub={loading || summary.reverseMarginProducts === 0 ? undefined : `역마진 ${summary.reverseMarginProducts}개 (노출 안 됨)`}
                href="/onurim-products"
              />
            )}
          </div>

          {brandId !== null && (
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-sm">처리할 주문</CardTitle>
              </CardHeader>
              <CardContent className="grid grid-cols-3 gap-2">
                {[
                  { label: '오늘 배송', value: summary?.todayDelivery, query: 'tab=RECEIVED&delivery=today', tone: 'text-blue-600' },
                  { label: '미확인', value: summary?.unchecked, query: 'unchecked=1', tone: 'text-amber-600' },
                  { label: '미발주', value: summary?.notDispatched, query: 'tab=RECEIVED&status=NOT_DISPATCHED', tone: 'text-gray-900' },
                ].map((c) => (
                  <Link
                    key={c.label}
                    href={ordersHref(c.query)}
                    className="rounded-md border border-gray-100 px-3 py-2 transition-colors hover:bg-gray-50"
                  >
                    <span className="block text-xs text-gray-500">{c.label}</span>
                    <span className={cn('text-xl font-bold', c.value ? c.tone : 'text-gray-300')}>
                      {loading ? '-' : `${c.value ?? 0}건`}
                    </span>
                  </Link>
                ))}
              </CardContent>
            </Card>
          )}

          <Card>
            <CardHeader className="flex flex-row items-center justify-between">
              <CardTitle className="text-sm">최근 주문</CardTitle>
              {brandId !== null && (
                <Link href={`/orders?brandId=${brandId}`} className="text-xs text-gray-500 underline">
                  전체 보기
                </Link>
              )}
            </CardHeader>
            <CardContent>
              {loading ? (
                <div className="space-y-2">
                  <Skeleton className="h-8 w-full" />
                  <Skeleton className="h-8 w-full" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ) : summary.recentOrders.length === 0 ? (
                <p className="py-6 text-center text-sm text-gray-400">주문이 없습니다.</p>
              ) : (
                <div className="overflow-x-auto">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>주문번호</TableHead>
                        <TableHead>주문자</TableHead>
                        <TableHead>상품</TableHead>
                        <TableHead className="text-right">금액</TableHead>
                        <TableHead>상태</TableHead>
                        <TableHead>주문 시각</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {summary.recentOrders.map((order) => {
                        const status = ORDER_STATUS_LABEL[order.status]
                        const progress = order.status === 'ORDERED' && order.onurimStatus
                          ? ONURIM_PROGRESS_LABEL[order.onurimStatus]
                          : null
                        return (
                          <TableRow key={order.id}>
                            <TableCell className="whitespace-nowrap font-mono text-xs">{order.orderNo}</TableCell>
                            <TableCell className="whitespace-nowrap">{order.ordererName}</TableCell>
                            <TableCell className="whitespace-nowrap">{order.itemSummary}</TableCell>
                            <TableCell className="whitespace-nowrap text-right">{won(order.totalAmount)}</TableCell>
                            <TableCell className="space-x-1 whitespace-nowrap">
                              <Badge className={cn('whitespace-nowrap', status?.className ?? 'bg-gray-100 text-gray-700')}>
                                {status?.label ?? order.status}
                              </Badge>
                              {progress && <Badge className={cn('whitespace-nowrap', progress.className)}>{progress.label}</Badge>}
                              {order.delayed && <Badge className="whitespace-nowrap bg-red-600 text-white">지연</Badge>}
                            </TableCell>
                            <TableCell className="whitespace-nowrap text-xs text-gray-500">{dateTime(order.createdAt)}</TableCell>
                          </TableRow>
                        )
                      })}
                    </TableBody>
                  </Table>
                </div>
              )}
            </CardContent>
          </Card>
        </>
      )}

      <div className={cn('grid gap-4', quickLinks.length === 3 ? 'sm:grid-cols-3' : 'sm:grid-cols-2')}>
        {quickLinks.map(({ href, label, desc, icon: Icon }) => (
          <Link key={href} href={href}>
            <Card className="h-full transition-colors hover:bg-gray-50">
              <CardContent className="flex items-center gap-3 py-4">
                <Icon className="h-5 w-5 shrink-0 text-green-700" />
                <div>
                  <p className="text-sm font-medium">{label}</p>
                  <p className="text-xs text-gray-500">{desc}</p>
                </div>
              </CardContent>
            </Card>
          </Link>
        ))}
      </div>
    </div>
  )
}
