import { Vendor, RegionDto } from '@/types/vendor'
import { PageResult } from '@/types/page'
import { authHeaders, authBearerHeader, fetchWithAuth } from './fetchWithAuth'

type BackendVendor = {
  id: number
  companyId?: number
  companyName: string
  businessNo?: string
  faxNumber?: string
  companyPhone?: string
  managerName: string
  phone: string
  email?: string
  address: string
  detailAddress?: string
  loginId: string
  status: string
  createdAt?: string
  companyType?: string
  regions?: RegionDto[]
  capabilities?: string[]
  businessRegUrl?: string
  bankBookUrl?: string
  bankName?: string
  accountNumber?: string
  accountHolder?: string
  businessStatus?: string
}

type CreateVendorPayload = {
  companyName: string
  businessNo?: string
  faxNumber?: string
  companyPhone?: string
  address: string
  detailAddress?: string
  managerName: string
  phone: string
  email?: string
  loginId: string
  password: string
  companyType?: string
}

type UpdateVendorPayload = {
  companyName: string
  businessNo?: string
  faxNumber?: string
  companyPhone?: string
  address: string
  detailAddress?: string
  managerName: string
  phone: string
  email?: string
  companyType?: string
  regions?: RegionDto[]
  capabilities?: string[]
  bankName?: string
  accountNumber?: string
  accountHolder?: string
  businessStatus?: string
}

function toFrontend(v: BackendVendor): Vendor {
  return {
    id: String(v.id),
    companyId: v.companyId ?? undefined,
    name: v.companyName,
    businessNumber: v.businessNo ?? undefined,
    faxNumber: v.faxNumber ?? undefined,
    companyPhone: v.companyPhone ?? undefined,
    managerName: v.managerName,
    phone: v.phone,
    email: v.email ?? undefined,
    address: v.address,
    detailAddress: v.detailAddress ?? undefined,
    loginId: v.loginId,
    status: v.status as Vendor['status'],
    createdAt: v.createdAt ?? undefined,
    companyType: (v.companyType as Vendor['companyType']) ?? undefined,
    regions: v.regions ?? [],
    capabilities: v.capabilities ?? [],
    businessRegUrl: v.businessRegUrl ?? undefined,
    bankBookUrl: v.bankBookUrl ?? undefined,
    bankName: v.bankName ?? undefined,
    accountNumber: v.accountNumber ?? undefined,
    accountHolder: v.accountHolder ?? undefined,
    businessStatus: (v.businessStatus as Vendor['businessStatus']) ?? 'OPEN',
  }
}

export async function fetchVendors(status?: string): Promise<Vendor[]> {
  const query = new URLSearchParams({ page: '0', size: '1000' })
  if (status && status !== 'ALL') query.set('status', status)
  const res = await fetchWithAuth(`/api/vendors?${query}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('업체 목록을 불러오지 못했습니다.')
  const data: PageResult<BackendVendor> = await res.json()
  return data.content.map(toFrontend)
}

export async function fetchVendorsPaged(status?: string, page = 0, size = 20): Promise<PageResult<Vendor>> {
  const query = new URLSearchParams({ page: String(page), size: String(size) })
  if (status && status !== 'ALL') query.set('status', status)
  const res = await fetchWithAuth(`/api/vendors?${query}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('업체 목록을 불러오지 못했습니다.')
  const data: PageResult<BackendVendor> = await res.json()
  return { ...data, content: data.content.map(toFrontend) }
}

export async function fetchVendor(id: string): Promise<Vendor> {
  const res = await fetchWithAuth(`/api/vendors/${id}`, { headers: authHeaders() })
  if (!res.ok) throw new Error('업체 정보를 불러오지 못했습니다.')
  return toFrontend(await res.json())
}

export async function createVendor(payload: CreateVendorPayload): Promise<Vendor> {
  const res = await fetchWithAuth('/api/vendors', {
    method: 'POST',
    headers: authHeaders(),
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '업체 등록에 실패했습니다.')
  }
  return toFrontend(await res.json())
}

export async function updateVendor(id: string, payload: UpdateVendorPayload): Promise<Vendor> {
  const res = await fetchWithAuth(`/api/vendors/${id}`, {
    method: 'PUT',
    headers: authHeaders(),
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '업체 수정에 실패했습니다.')
  }
  return toFrontend(await res.json())
}

export async function updateVendorStatus(id: string, action: 'activate' | 'suspend'): Promise<Vendor> {
  const res = await fetchWithAuth(`/api/vendors/${id}/status`, {
    method: 'PUT',
    headers: authHeaders(),
    body: JSON.stringify({ action }),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '상태 변경에 실패했습니다.')
  }
  return toFrontend(await res.json())
}

export async function deleteVendor(id: string): Promise<void> {
  const res = await fetchWithAuth(`/api/vendors/${id}`, {
    method: 'DELETE',
    headers: authHeaders(),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '업체 삭제에 실패했습니다.')
  }
}

export async function uploadVendorDocument(
  vendorId: string,
  docType: 'businessReg' | 'bankBook',
  file: File
): Promise<{ businessRegUrl: string | null; bankBookUrl: string | null }> {
  const formData = new FormData()
  formData.append('file', file)
  const res = await fetchWithAuth(`/api/vendors/${vendorId}/documents?type=${docType}`, {
    method: 'POST',
    headers: authBearerHeader(),
    body: formData,
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '문서 업로드에 실패했습니다.')
  }
  return res.json()
}

export type VendorRecentPhoto = {
  id: number
  photoUrl: string
  uploadedAt: string | null
}

export async function fetchVendorRecentPhotos(vendorId: string, limit = 5): Promise<VendorRecentPhoto[]> {
  const res = await fetchWithAuth(`/api/vendors/${vendorId}/recent-photos?limit=${limit}`, { headers: authHeaders() })
  if (!res.ok) return []
  const data: Array<{ id: number; photoUrl: string; uploadedAt: string | null }> = await res.json()
  return data.map((p) => ({ id: p.id, photoUrl: p.photoUrl, uploadedAt: p.uploadedAt }))
}

export async function changeVendorPassword(vendorId: string, newPassword: string): Promise<void> {
  const res = await fetchWithAuth(`/api/vendors/${vendorId}/password`, {
    method: 'PUT',
    headers: authHeaders(),
    body: JSON.stringify({ newPassword }),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(data.message ?? '비밀번호 변경에 실패했습니다.')
  }
}
