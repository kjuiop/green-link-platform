'use client'

import Link from 'next/link'
import { useEffect, useState } from 'react'
import { Badge } from '@/components/ui/badge'
import { Card, CardContent } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { fetchCompanyOverviews } from '@/lib/api/companyApi'
import type { CompanyOverview } from '@/types/company'

export default function CompaniesPage() {
  const [companies, setCompanies] = useState<CompanyOverview[] | null>(null)
  const [loadError, setLoadError] = useState(false)

  useEffect(() => {
    let cancelled = false
    fetchCompanyOverviews()
      .then((result) => { if (!cancelled) setCompanies(result) })
      .catch(() => { if (!cancelled) setLoadError(true) })
    return () => { cancelled = true }
  }, [])

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-bold">업체 계정 관리</h1>
        <p className="mt-1 text-xs text-gray-500">
          쇼핑몰 관리자가 등록된 회사 목록입니다. 회사 정보는 온우림에서 관리하며, 이 화면에서는 현황을 확인하고 관리자 목록으로 이동할 수 있습니다.
        </p>
      </div>

      <Card>
        <CardContent>
          {loadError ? (
            <p className="py-8 text-center text-sm text-red-500">업체 목록을 불러오지 못했습니다.</p>
          ) : companies === null ? (
            <div className="space-y-2">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : companies.length === 0 ? (
            <p className="py-8 text-center text-sm text-gray-400">등록된 업체가 없습니다.</p>
          ) : (
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>회사</TableHead>
                    <TableHead>파트너 관리자</TableHead>
                    <TableHead className="text-right">승인</TableHead>
                    <TableHead className="text-right">대기</TableHead>
                    <TableHead className="text-right">중지</TableHead>
                    <TableHead className="text-right">브랜드</TableHead>
                    <TableHead>온우림</TableHead>
                    <TableHead className="text-right">관리자</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {companies.map((c) => (
                    <TableRow key={c.companyId}>
                      <TableCell className="whitespace-nowrap font-medium">{c.companyName ?? `#${c.companyId}`}</TableCell>
                      <TableCell className="text-xs text-gray-600">
                        {c.partnerAdmins.length === 0
                          ? <span className="text-gray-400">-</span>
                          : c.partnerAdmins.map((p) => `${p.name ?? '-'} (${p.loginId ?? '-'})`).join(', ')}
                      </TableCell>
                      <TableCell className="text-right">{c.approvedCount}</TableCell>
                      <TableCell className="text-right">{c.pendingCount}</TableCell>
                      <TableCell className="text-right">{c.suspendedCount}</TableCell>
                      <TableCell className="text-right">{c.brandCount}</TableCell>
                      <TableCell>
                        <Badge className={c.onurimEnabled ? 'bg-blue-100 text-blue-700' : 'bg-gray-100 text-gray-600'}>
                          {c.onurimEnabled ? '이용' : '미이용'}
                        </Badge>
                      </TableCell>
                      <TableCell className="whitespace-nowrap text-right">
                        <Link
                          href={`/admins?companyId=${c.companyId}`}
                          className="text-xs font-medium text-green-700 hover:underline"
                        >
                          관리자 보기
                        </Link>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
