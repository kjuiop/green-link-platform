'use client'

import { useState, useEffect, useCallback } from 'react'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogFooter } from '@/components/ui/dialog'
import { Pagination } from '@/components/ui/Pagination'
import { Vendor, VendorStatus, CompanyType, BusinessStatus, RegionDto } from '@/types/vendor'
import RegionSelector from '@/components/vendor/RegionSelector'
import { PageResult } from '@/types/page'
import { fetchVendorsPaged, createVendor, updateVendor, updateVendorStatus, deleteVendor, uploadVendorDocument, changeVendorPassword } from '@/lib/api/vendorApi'
import { fetchCompanyFeatures, updateCompanyFeature, type CompanyFeature } from '@/lib/api/companyFeatureApi'
import { Search } from 'lucide-react'

const PAGE_SIZE = 20

const CAPABILITY_OPTIONS = [
  { value: 'ANNIVERSARY', label: '축하' },
  { value: 'MEMORIAL',    label: '근조' },
  { value: 'ORCHID_EAST', label: '동양란' },
  { value: 'ORCHID_WEST', label: '서양란' },
  { value: 'FLOWER',      label: '꽃' },
  { value: 'INDOOR',      label: '관엽' },
  { value: 'RICE_WREATH', label: '쌀화환' },
  { value: 'BONSAI',      label: '분재' },
]

const STATUS_FILTERS = [
  { label: '전체', value: 'ALL' },
  { label: '활성', value: 'ACTIVE' },
  { label: '대기', value: 'PENDING' },
  { label: '정지', value: 'INACTIVE' },
] as const

type FilterStatus = 'ALL' | VendorStatus

const STATUS_LABELS: Record<VendorStatus, string> = {
  ACTIVE: '활성',
  INACTIVE: '정지',
  PENDING: '대기',
}

const COMPANY_TYPE_LABELS: Record<CompanyType, string> = {
  ORDERING: '발주',
  VENDOR: '수주',
  BOTH: '발주+수주',
}

const emptyForm = {
  name: '', businessNumber: '', faxNumber: '', companyPhone: '', managerName: '', phone: '',
  email: '', address: '', detailAddress: '', loginId: '', password: '', companyType: 'VENDOR' as CompanyType,
  bankName: '', accountNumber: '', accountHolder: '', businessStatus: 'OPEN' as BusinessStatus,
}

function formatPhone(value: string) {
  const digits = value.replace(/\D/g, '').slice(0, 11)
  if (digits.length <= 3) return digits
  if (digits.length <= 7) return `${digits.slice(0, 3)}-${digits.slice(3)}`
  return `${digits.slice(0, 3)}-${digits.slice(3, 7)}-${digits.slice(7)}`
}

export default function VendorsPage() {
  const [result, setResult] = useState<PageResult<Vendor> | null>(null)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [query, setQuery] = useState('')
  const [statusFilter, setStatusFilter] = useState<FilterStatus>('ALL')
  const [appliedQuery, setAppliedQuery] = useState('')
  const [appliedStatus, setAppliedStatus] = useState<FilterStatus>('ALL')
  const [selected, setSelected] = useState<Set<string>>(new Set())
  const [staged, setStaged] = useState<Record<string, VendorStatus>>({})
  const [saving, setSaving] = useState(false)
  const [pageError, setPageError] = useState('')

  const [modalOpen, setModalOpen] = useState(false)
  const [editTarget, setEditTarget] = useState<Vendor | null>(null)
  const [form, setForm] = useState(emptyForm)
  const [modalError, setModalError] = useState('')
  const [modalSaving, setModalSaving] = useState(false)

  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)

  const [modalRegions, setModalRegions] = useState<RegionDto[]>([])
  const [modalCapabilities, setModalCapabilities] = useState<string[]>([])
  const [newPassword, setNewPassword] = useState('')
  const [businessRegUrl, setBusinessRegUrl] = useState<string | null>(null)
  const [bankBookUrl, setBankBookUrl] = useState<string | null>(null)
  const [docUploading, setDocUploading] = useState<'businessReg' | 'bankBook' | null>(null)
  const [features, setFeatures] = useState<CompanyFeature[]>([])
  const [featuresError, setFeaturesError] = useState('')
  const [featureSaving, setFeatureSaving] = useState<string | null>(null)

  const load = useCallback((status: FilterStatus, p: number) => {
    setLoading(true)
    setPageError('')
    fetchVendorsPaged(status !== 'ALL' ? status : undefined, p, PAGE_SIZE)
      .then(setResult)
      .catch((e) => setPageError(e.message))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => { load(appliedStatus, page) }, [page, appliedStatus, load])

  const handleSearch = () => {
    setAppliedQuery(query)
    setAppliedStatus(statusFilter)
    setPage(0)
    setSelected(new Set())
    setStaged({})
  }

  const handleReset = () => {
    setQuery(''); setStatusFilter('ALL')
    setAppliedQuery(''); setAppliedStatus('ALL')
    setPage(0)
    setSelected(new Set())
    setStaged({})
  }

  const vendors = result?.content ?? []

  const filtered = vendors.filter((v) => {
    if (!appliedQuery) return true
    return (
      v.name.includes(appliedQuery) ||
      v.managerName.includes(appliedQuery) ||
      v.phone.includes(appliedQuery)
    )
  })

  const allChecked = filtered.length > 0 && filtered.every((v) => selected.has(v.id))
  const someChecked = filtered.some((v) => selected.has(v.id))

  const toggleAll = () => {
    if (allChecked) {
      setSelected((prev) => { const next = new Set(prev); filtered.forEach((v) => next.delete(v.id)); return next })
    } else {
      setSelected((prev) => { const next = new Set(prev); filtered.forEach((v) => next.add(v.id)); return next })
    }
  }

  const toggleOne = (id: string) => {
    setSelected((prev) => {
      const next = new Set(prev)
      next.has(id) ? next.delete(id) : next.add(id)
      return next
    })
  }

  const handleStatusChange = (vendor: Vendor, status: VendorStatus) => {
    setStaged((prev) => ({ ...prev, [vendor.id]: status }))
  }

  const handleStagedSave = async () => {
    if (Object.keys(staged).length === 0) return
    setSaving(true)
    setPageError('')
    try {
      await Promise.all(
        Object.entries(staged).map(([id, status]) =>
          updateVendorStatus(id, status === 'ACTIVE' ? 'activate' : 'suspend')
        )
      )
      load(appliedStatus, page)
      setStaged({})
      setSelected(new Set())
    } catch (e: unknown) {
      setPageError(e instanceof Error ? e.message : '상태 변경에 실패했습니다.')
    } finally {
      setSaving(false)
    }
  }

  const openRegister = () => {
    setEditTarget(null)
    setForm(emptyForm)
    setModalRegions([])
    setModalCapabilities([])
    setModalError('')
    setNewPassword('')
    setBusinessRegUrl(null)
    setBankBookUrl(null)
    setModalOpen(true)
  }

  const openEdit = (vendor: Vendor) => {
    setEditTarget(vendor)
    setForm({
      name: vendor.name,
      businessNumber: vendor.businessNumber ?? '',
      faxNumber: vendor.faxNumber ?? '',
      companyPhone: vendor.companyPhone ?? '',
      managerName: vendor.managerName,
      phone: vendor.phone,
      email: vendor.email ?? '',
      address: vendor.address,
      detailAddress: vendor.detailAddress ?? '',
      loginId: vendor.loginId,
      password: '',
      companyType: vendor.companyType ?? 'VENDOR',
      bankName: vendor.bankName ?? '',
      accountNumber: vendor.accountNumber ?? '',
      accountHolder: vendor.accountHolder ?? '',
      businessStatus: vendor.businessStatus ?? 'OPEN',
    })
    setModalRegions(vendor.regions ?? [])
    setModalCapabilities(vendor.capabilities ?? [])
    setModalError('')
    setNewPassword('')
    setBusinessRegUrl(vendor.businessRegUrl ?? null)
    setBankBookUrl(vendor.bankBookUrl ?? null)
    setFeatures([])
    setFeaturesError('')
    if (vendor.companyId != null) {
      fetchCompanyFeatures(vendor.companyId)
        .then(setFeatures)
        .catch((e) => setFeaturesError(e instanceof Error ? e.message : '기능 허용 정보를 불러오지 못했습니다.'))
    }
    setModalOpen(true)
  }

  const toggleFeature = async (feature: CompanyFeature) => {
    if (!editTarget || editTarget.companyId == null) return
    setFeatureSaving(feature.code)
    setFeaturesError('')
    try {
      const updated = await updateCompanyFeature(editTarget.companyId, feature.code, !feature.enabled)
      setFeatures((prev) => prev.map((f) => (f.code === updated.code ? updated : f)))
    } catch (e) {
      setFeaturesError(e instanceof Error ? e.message : '기능 허용 변경에 실패했습니다.')
    } finally {
      setFeatureSaving(null)
    }
  }

  const handleDocUpload = async (type: 'businessReg' | 'bankBook', file: File) => {
    if (!editTarget) return
    setDocUploading(type)
    setModalError('')
    try {
      const result = await uploadVendorDocument(editTarget.id, type, file)
      if (type === 'businessReg') setBusinessRegUrl(result.businessRegUrl ?? null)
      else setBankBookUrl(result.bankBookUrl ?? null)
    } catch (e: unknown) {
      setModalError(e instanceof Error ? e.message : '문서 업로드에 실패했습니다.')
    } finally {
      setDocUploading(null)
    }
  }

  const handleSave = async () => {
    if (!form.name || !form.managerName || !form.phone || !form.loginId) return
    if (!editTarget && !form.password) return

    setModalSaving(true)
    setModalError('')
    try {
      if (editTarget) {
        await updateVendor(editTarget.id, {
          companyName: form.name,
          businessNo: form.businessNumber || undefined,
          faxNumber: form.faxNumber || undefined,
          companyPhone: form.companyPhone || undefined,
          address: form.address,
          detailAddress: form.detailAddress || undefined,
          managerName: form.managerName,
          phone: form.phone,
          email: form.email || undefined,
          companyType: form.companyType,
          regions: modalRegions,
          capabilities: modalCapabilities,
          bankName: form.bankName || undefined,
          accountNumber: form.accountNumber || undefined,
          accountHolder: form.accountHolder || undefined,
          businessStatus: form.businessStatus,
        })
      } else {
        await createVendor({
          companyName: form.name,
          businessNo: form.businessNumber || undefined,
          faxNumber: form.faxNumber || undefined,
          companyPhone: form.companyPhone || undefined,
          address: form.address,
          detailAddress: form.detailAddress || undefined,
          managerName: form.managerName,
          phone: form.phone,
          email: form.email || undefined,
          loginId: form.loginId,
          password: form.password,
          companyType: form.companyType,
        })
      }
      if (editTarget && newPassword.trim()) {
        await changeVendorPassword(editTarget.id, newPassword.trim())
      }
      load(appliedStatus, editTarget ? page : 0)
      if (!editTarget) setPage(0)
      setModalOpen(false)
    } catch (e: unknown) {
      setModalError(e instanceof Error ? e.message : '저장에 실패했습니다.')
    } finally {
      setModalSaving(false)
    }
  }

  const handleDeleteConfirm = async () => {
    if (!editTarget) return
    setDeleting(true)
    try {
      await deleteVendor(editTarget.id)
      setDeleteConfirmOpen(false)
      setModalOpen(false)
      load(appliedStatus, page)
    } catch (e: unknown) {
      setModalError(e instanceof Error ? e.message : '삭제에 실패했습니다.')
      setDeleteConfirmOpen(false)
    } finally {
      setDeleting(false)
    }
  }

  const handlePageChange = (p: number) => {
    setPage(p)
    setSelected(new Set())
    setStaged({})
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold">업체 계정관리</h1>
        <Button className="bg-green-700 hover:bg-green-800" onClick={openRegister}>업체 등록</Button>
      </div>

      {pageError && (
        <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-600">{pageError}</p>
      )}

      <div className="rounded-lg border bg-white p-4">
        <div className="flex flex-wrap gap-3">
          {STATUS_FILTERS.map(({ label, value }) => (
            <label key={value} className="flex cursor-pointer items-center gap-1.5">
              <input
                type="radio"
                name="statusFilter"
                checked={statusFilter === value}
                onChange={() => setStatusFilter(value)}
                className="accent-green-700"
              />
              <span className="text-sm text-gray-700">{label}</span>
            </label>
          ))}
        </div>
        <div className="mt-3 flex gap-2">
          <div className="relative flex-1">
            <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
            <input
              type="text"
              placeholder="업체명, 담당자명, 연락처로 검색"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && handleSearch()}
              className="w-full rounded-md border px-3 py-2 pl-9 text-sm placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-green-700"
            />
          </div>
          <button onClick={handleSearch} className="rounded-md bg-green-700 px-4 py-2 text-sm font-medium text-white hover:bg-green-800">검색</button>
          <button onClick={handleReset} className="rounded-md border px-4 py-2 text-sm font-medium text-gray-500 hover:bg-gray-50">초기화</button>
        </div>
      </div>

      {/* 데스크톱 테이블 */}
      <div className="hidden rounded-lg border bg-white md:block">
        <div className="flex items-center justify-end border-b px-4 py-2">
          <button
            onClick={handleStagedSave}
            disabled={saving || Object.keys(staged).length === 0}
            className="rounded-md bg-green-700 px-4 py-2 text-sm font-medium text-white hover:bg-green-800 disabled:opacity-50"
          >
            {saving ? '저장 중...' : '저장'}
          </button>
        </div>
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead className="w-10">
                <input
                  type="checkbox"
                  checked={allChecked}
                  ref={(el) => { if (el) el.indeterminate = someChecked && !allChecked }}
                  onChange={toggleAll}
                  className="accent-green-700"
                />
              </TableHead>
              <TableHead>업체명</TableHead>
              <TableHead>거래유형</TableHead>
              <TableHead>담당자명</TableHead>
              <TableHead>연락처</TableHead>
              <TableHead>주소</TableHead>
              <TableHead>아이디</TableHead>
              <TableHead>영업상태</TableHead>
              <TableHead>상태</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={9} className="py-10 text-center text-sm text-gray-400">
                  불러오는 중...
                </TableCell>
              </TableRow>
            ) : filtered.length === 0 ? (
              <TableRow>
                <TableCell colSpan={9} className="py-10 text-center text-sm text-gray-400">
                  검색 결과가 없습니다.
                </TableCell>
              </TableRow>
            ) : (
              filtered.map((vendor) => (
                <TableRow key={vendor.id} className={selected.has(vendor.id) ? 'bg-blue-50' : ''}>
                  <TableCell>
                    <input
                      type="checkbox"
                      checked={selected.has(vendor.id)}
                      onChange={() => toggleOne(vendor.id)}
                      className="accent-green-700"
                    />
                  </TableCell>
                  <TableCell>
                    <button onClick={() => openEdit(vendor)} className="font-medium text-blue-700 hover:underline">
                      {vendor.name}
                    </button>
                  </TableCell>
                  <TableCell className="text-sm">
                    {vendor.companyType ? COMPANY_TYPE_LABELS[vendor.companyType] : '—'}
                  </TableCell>
                  <TableCell className="text-sm">{vendor.managerName}</TableCell>
                  <TableCell className="text-sm">{vendor.phone}</TableCell>
                  <TableCell className="text-sm">{vendor.address}</TableCell>
                  <TableCell className="font-mono text-xs text-gray-500">{vendor.loginId}</TableCell>
                  <TableCell>
                    <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                      vendor.businessStatus === 'CLOSED'
                        ? 'bg-gray-100 text-gray-500'
                        : 'bg-green-100 text-green-700'
                    }`}>
                      {vendor.businessStatus === 'CLOSED' ? '휴무중' : '영업중'}
                    </span>
                  </TableCell>
                  <TableCell>
                    <select
                      value={staged[vendor.id] ?? vendor.status}
                      onChange={(e) => handleStatusChange(vendor, e.target.value as VendorStatus)}
                      className="rounded border border-gray-300 bg-white px-2 py-1 text-xs focus:outline-none focus:ring-1 focus:ring-green-700"
                    >
                      <option value="ACTIVE">활성</option>
                      <option value="INACTIVE">정지</option>
                      <option value="PENDING" disabled>대기</option>
                    </select>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
        {result && result.totalPages > 1 && (
          <div className="border-t px-4 py-3">
            <Pagination
              page={result.page}
              totalPages={result.totalPages}
              totalElements={result.totalElements}
              size={result.size}
              onPageChange={handlePageChange}
            />
          </div>
        )}
      </div>

      {/* 모바일 카드 */}
      <div className="space-y-3 md:hidden">
        {Object.keys(staged).length > 0 && (
          <div className="flex justify-end">
            <button
              onClick={handleStagedSave}
              disabled={saving}
              className="rounded-md bg-green-700 px-4 py-2 text-sm font-medium text-white hover:bg-green-800 disabled:opacity-50"
            >
              {saving ? '저장 중...' : '변경 저장'}
            </button>
          </div>
        )}
        {loading ? (
          <div className="rounded-lg border bg-white py-10 text-center text-sm text-gray-400">
            불러오는 중...
          </div>
        ) : filtered.length === 0 ? (
          <div className="rounded-lg border bg-white py-10 text-center text-sm text-gray-400">
            검색 결과가 없습니다.
          </div>
        ) : (
          filtered.map((vendor) => (
            <div key={vendor.id} className="rounded-lg border bg-white p-4">
              <div className="flex items-center justify-between gap-2">
                <button onClick={() => openEdit(vendor)} className="truncate font-medium text-blue-700">
                  {vendor.name}
                </button>
                <select
                  value={staged[vendor.id] ?? vendor.status}
                  onChange={(e) => handleStatusChange(vendor, e.target.value as VendorStatus)}
                  className="shrink-0 rounded border border-gray-300 bg-white px-2 py-1 text-xs focus:outline-none focus:ring-1 focus:ring-green-700"
                >
                  <option value="ACTIVE">활성</option>
                  <option value="INACTIVE">정지</option>
                  <option value="PENDING" disabled>대기</option>
                </select>
              </div>
              <div className="mt-1.5 space-y-0.5 text-xs text-gray-500">
                <div>{vendor.managerName} · {vendor.phone}</div>
                {vendor.companyType && (
                  <div className="text-gray-400">거래유형: {COMPANY_TYPE_LABELS[vendor.companyType]}</div>
                )}
                {vendor.address && <div className="truncate">{vendor.address}</div>}
                <div className="font-mono text-gray-400">{vendor.loginId}</div>
                <div className="flex items-center gap-2">
                  <span className={`font-medium ${vendor.status === 'ACTIVE' ? 'text-green-600' : vendor.status === 'PENDING' ? 'text-yellow-600' : 'text-red-500'}`}>
                    {STATUS_LABELS[vendor.status]}
                  </span>
                  <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                    vendor.businessStatus === 'CLOSED' ? 'bg-gray-100 text-gray-500' : 'bg-green-100 text-green-700'
                  }`}>
                    {vendor.businessStatus === 'CLOSED' ? '휴무중' : '영업중'}
                  </span>
                </div>
              </div>
            </div>
          ))
        )}
        {result && result.totalPages > 1 && (
          <Pagination
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            size={result.size}
            onPageChange={handlePageChange}
          />
        )}
      </div>

      {/* 등록/수정 모달 */}
      <Dialog open={modalOpen} onOpenChange={setModalOpen}>
        <DialogContent className="flex max-h-[90vh] max-w-3xl flex-col p-0">
          <DialogHeader className="shrink-0 border-b px-6 py-4">
            <DialogTitle>{editTarget ? `${editTarget.name} 수정` : '업체 등록'}</DialogTitle>
          </DialogHeader>
          <div className="flex-1 overflow-y-auto px-6 py-4">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              {/* 업체명 */}
              <div className="space-y-1.5">
                <Label>업체명 *</Label>
                <Input placeholder="업체명" value={form.name} onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))} />
              </div>
              {/* 거래유형 */}
              <div className="space-y-1.5">
                <Label>거래유형</Label>
                <select
                  value={form.companyType}
                  onChange={(e) => setForm((f) => ({ ...f, companyType: e.target.value as CompanyType }))}
                  className="w-full rounded-md border px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
                >
                  <option value="VENDOR">수주</option>
                  <option value="ORDERING">발주</option>
                  <option value="BOTH">발주+수주</option>
                </select>
              </div>
              {/* 사업자번호 */}
              <div className="space-y-1.5">
                <Label>사업자번호</Label>
                <Input placeholder="000-00-00000" value={form.businessNumber} onChange={(e) => setForm((f) => ({ ...f, businessNumber: e.target.value }))} />
              </div>
              {/* 팩스번호 */}
              <div className="space-y-1.5">
                <Label>팩스번호</Label>
                <Input placeholder="02-0000-0000" value={form.faxNumber} onChange={(e) => setForm((f) => ({ ...f, faxNumber: e.target.value }))} />
              </div>
              {/* 업체 연락처 */}
              <div className="space-y-1.5">
                <Label>업체 연락처</Label>
                <Input placeholder="02-0000-0000 / 010-0000-0000" inputMode="numeric" value={form.companyPhone} onChange={(e) => setForm((f) => ({ ...f, companyPhone: formatPhone(e.target.value) }))} />
              </div>
              {/* 이메일 */}
              <div className="space-y-1.5">
                <Label>이메일</Label>
                <Input type="email" placeholder="example@email.com" value={form.email} onChange={(e) => setForm((f) => ({ ...f, email: e.target.value }))} />
              </div>
              {/* 담당자명 */}
              <div className="space-y-1.5">
                <Label>담당자명 *</Label>
                <Input placeholder="담당자 성함" value={form.managerName} onChange={(e) => setForm((f) => ({ ...f, managerName: e.target.value }))} />
              </div>
              {/* 담당자 연락처 */}
              <div className="space-y-1.5">
                <Label>담당자 연락처 *</Label>
                <Input placeholder="010-0000-0000" inputMode="numeric" value={form.phone} onChange={(e) => setForm((f) => ({ ...f, phone: formatPhone(e.target.value) }))} />
              </div>
              {/* 주소 (full width) */}
              <div className="col-span-1 space-y-1.5 sm:col-span-2">
                <Label>주소</Label>
                <Input placeholder="업체 주소" value={form.address} onChange={(e) => setForm((f) => ({ ...f, address: e.target.value }))} />
              </div>
              {/* 상세주소 (full width) */}
              <div className="col-span-1 space-y-1.5 sm:col-span-2">
                <Label>상세주소</Label>
                <Input placeholder="건물명, 동/호수 등" value={form.detailAddress} onChange={(e) => setForm((f) => ({ ...f, detailAddress: e.target.value }))} />
              </div>
              {/* 아이디 */}
              <div className="space-y-1.5">
                <Label>아이디 *</Label>
                <Input placeholder="영문·숫자 조합 6자 이상" value={form.loginId} onChange={(e) => setForm((f) => ({ ...f, loginId: e.target.value }))} disabled={!!editTarget} />
              </div>
              {/* 비밀번호 */}
              <div className="space-y-1.5">
                {editTarget ? (
                  <>
                    <Label>비밀번호 변경 <span className="text-xs font-normal text-gray-400">(변경 시에만 입력)</span></Label>
                    <Input type="password" placeholder="새 비밀번호" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} />
                  </>
                ) : (
                  <>
                    <Label>초기 비밀번호 *</Label>
                    <Input type="password" placeholder="8자 이상" value={form.password} onChange={(e) => setForm((f) => ({ ...f, password: e.target.value }))} />
                  </>
                )}
              </div>
              {/* 사업자등록증·통장사본 (수정 모드에서만) */}
              {editTarget && (
                <>
                  <div className="space-y-1.5">
                    <Label>사업자등록증</Label>
                    <Input
                      type="file"
                      accept="image/*,.pdf"
                      disabled={docUploading !== null}
                      onChange={(e) => { const f = e.target.files?.[0]; if (f) handleDocUpload('businessReg', f) }}
                      className="text-sm"
                    />
                    {docUploading === 'businessReg' && <p className="text-xs text-gray-400">업로드 중...</p>}
                    {businessRegUrl && docUploading !== 'businessReg' && (
                      businessRegUrl.toLowerCase().endsWith('.pdf') ? (
                        <a href={businessRegUrl} target="_blank" rel="noreferrer" className="text-xs text-blue-600 underline">PDF 보기</a>
                      ) : (
                        <img src={businessRegUrl} alt="사업자등록증" className="mt-1 h-20 rounded border object-cover" />
                      )
                    )}
                  </div>
                  <div className="space-y-1.5">
                    <Label>통장사본</Label>
                    <Input
                      type="file"
                      accept="image/*,.pdf"
                      disabled={docUploading !== null}
                      onChange={(e) => { const f = e.target.files?.[0]; if (f) handleDocUpload('bankBook', f) }}
                      className="text-sm"
                    />
                    {docUploading === 'bankBook' && <p className="text-xs text-gray-400">업로드 중...</p>}
                    {bankBookUrl && docUploading !== 'bankBook' && (
                      bankBookUrl.toLowerCase().endsWith('.pdf') ? (
                        <a href={bankBookUrl} target="_blank" rel="noreferrer" className="text-xs text-blue-600 underline">PDF 보기</a>
                      ) : (
                        <img src={bankBookUrl} alt="통장사본" className="mt-1 h-20 rounded border object-cover" />
                      )
                    )}
                  </div>
                </>
              )}
              {/* 계좌 정보 (수정 모드에서만) */}
              {editTarget && (
                <>
                  <div className="col-span-1 space-y-1.5 sm:col-span-2">
                    <p className="text-sm font-medium text-gray-700">계좌 정보</p>
                  </div>
                  <div className="space-y-1.5">
                    <Label>은행명</Label>
                    <Input
                      placeholder="농협, 국민, 신한 등"
                      value={form.bankName}
                      onChange={(e) => setForm((f) => ({ ...f, bankName: e.target.value }))}
                    />
                  </div>
                  <div className="space-y-1.5">
                    <Label>계좌번호</Label>
                    <Input
                      placeholder="000-0000-0000-00"
                      value={form.accountNumber}
                      onChange={(e) => setForm((f) => ({ ...f, accountNumber: e.target.value }))}
                    />
                  </div>
                  <div className="space-y-1.5">
                    <Label>예금주</Label>
                    <Input
                      placeholder="예금주 성명"
                      value={form.accountHolder}
                      onChange={(e) => setForm((f) => ({ ...f, accountHolder: e.target.value }))}
                    />
                  </div>
                  <div className="space-y-1.5">
                    <Label>영업상태</Label>
                    <select
                      value={form.businessStatus}
                      onChange={(e) => setForm((f) => ({ ...f, businessStatus: e.target.value as BusinessStatus }))}
                      className="w-full rounded-md border px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700"
                    >
                      <option value="OPEN">영업중</option>
                      <option value="CLOSED">휴무중</option>
                    </select>
                  </div>
                  <div className="col-span-1 space-y-2 sm:col-span-2">
                    <p className="text-sm font-medium text-gray-700">기능 허용</p>
                    <p className="text-xs text-gray-500">토글은 저장 버튼과 별개로 즉시 반영됩니다.</p>
                    {features.map((f) => (
                      <label
                        key={f.code}
                        className={`flex items-center justify-between rounded-md border px-3 py-2 text-sm ${
                          f.available ? '' : 'bg-gray-50 text-gray-400'
                        }`}
                      >
                        <span>
                          {f.label}
                          {!f.available && <span className="ml-2 text-xs">(이 회사 유형에서는 사용할 수 없음)</span>}
                        </span>
                        <input
                          type="checkbox"
                          className="h-4 w-4 accent-green-700"
                          checked={f.enabled}
                          disabled={featureSaving === f.code || (!f.available && !f.enabled)}
                          onChange={() => toggleFeature(f)}
                        />
                      </label>
                    ))}
                    {featuresError && <p className="text-xs text-red-600">{featuresError}</p>}
                  </div>
                </>
              )}
              {/* 서비스 지역·가능상품 (full width) */}
              {(form.companyType === 'VENDOR' || form.companyType === 'BOTH') && (
                <>
                  <div className="col-span-1 space-y-1.5 sm:col-span-2">
                    <Label className="text-xs">서비스 지역</Label>
                    <RegionSelector selected={modalRegions} onChange={setModalRegions} />
                  </div>
                  <div className="col-span-1 space-y-1.5 sm:col-span-2">
                    <Label className="text-xs">가능상품</Label>
                    <div className="flex flex-wrap gap-2">
                      {CAPABILITY_OPTIONS.map((opt) => {
                        const active = modalCapabilities.includes(opt.value)
                        return (
                          <button
                            key={opt.value}
                            type="button"
                            onClick={() =>
                              setModalCapabilities((prev) =>
                                active ? prev.filter((v) => v !== opt.value) : [...prev, opt.value]
                              )
                            }
                            className={`rounded-full border px-3 py-1 text-xs font-medium transition-colors ${
                              active
                                ? 'border-green-700 bg-green-700 text-white'
                                : 'border-gray-300 bg-white text-gray-600 hover:border-green-500'
                            }`}
                          >
                            {opt.label}
                          </button>
                        )
                      })}
                    </div>
                  </div>
                </>
              )}
            </div>
            {modalError && (
              <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-600">{modalError}</p>
            )}
          </div>
          <DialogFooter className="shrink-0 gap-2 border-t px-6 py-4">
            {editTarget && (
              <Button
                variant="outline"
                className="mr-auto border-red-200 text-red-600 hover:bg-red-50 hover:text-red-700"
                onClick={() => setDeleteConfirmOpen(true)}
              >
                삭제
              </Button>
            )}
            <Button variant="outline" onClick={() => setModalOpen(false)}>취소</Button>
            <Button
              className="bg-green-700 hover:bg-green-800"
              disabled={modalSaving || !form.name || !form.managerName || !form.phone || !form.loginId || (!editTarget && !form.password)}
              onClick={handleSave}
            >
              {modalSaving ? '저장 중...' : editTarget ? '저장' : '등록'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 삭제 확인 모달 */}
      <Dialog open={deleteConfirmOpen} onOpenChange={setDeleteConfirmOpen}>
        <DialogContent className="max-w-sm">
          <DialogHeader>
            <DialogTitle>업체 삭제</DialogTitle>
          </DialogHeader>
          <p className="text-sm text-gray-600">
            <span className="font-medium">{editTarget?.name}</span> 업체를 삭제하시겠습니까?
            <br />
            삭제된 업체는 복구할 수 없습니다.
          </p>
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setDeleteConfirmOpen(false)}>취소</Button>
            <Button
              className="bg-red-600 hover:bg-red-700"
              disabled={deleting}
              onClick={handleDeleteConfirm}
            >
              {deleting ? '삭제 중...' : '삭제'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  )
}
