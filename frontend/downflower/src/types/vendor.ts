export type VendorStatus = 'ACTIVE' | 'INACTIVE' | 'PENDING'
export type CompanyType = 'ORDERING' | 'VENDOR' | 'BOTH'
export type BusinessStatus = 'OPEN' | 'CLOSED'

export interface RegionDto {
  sido: string
  sigungu: string
}

export interface Vendor {
  id: string
  companyId?: number
  name: string
  businessNumber?: string
  faxNumber?: string
  companyPhone?: string
  managerName: string
  phone: string
  email?: string
  address: string
  detailAddress?: string
  loginId: string
  status: VendorStatus
  createdAt?: string
  companyType?: CompanyType
  regions?: RegionDto[]
  capabilities?: string[]
  businessRegUrl?: string
  bankBookUrl?: string
  bankName?: string
  accountNumber?: string
  accountHolder?: string
  businessStatus?: BusinessStatus
}
