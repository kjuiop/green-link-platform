export type OnurimCompanyType = 'ORDERING' | 'VENDOR' | 'BOTH'
export type OnurimApplicationStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export interface OnurimApplication {
  id: number
  status: OnurimApplicationStatus
  desiredType: OnurimCompanyType
  approvedType: OnurimCompanyType | null
  rejectReason: string | null
  processedAt: string | null
  createdAt: string
}

export interface OnurimRegion {
  sido: string
  sigungu: string
}

export interface OnurimApplyForm {
  desiredType: OnurimCompanyType
  companyPhone: string
  address: string
  detailAddress: string
  taxInvoiceEmail: string
  memo: string
  faxNumber: string
  bankName: string
  accountNumber: string
  accountHolder: string
  regions: OnurimRegion[]
}

export interface OnurimDocumentRequirement {
  needsBusinessReg: boolean
  needsBankBook: boolean
}

export interface OnurimApplyDocuments {
  businessDoc: File | null
  bankDoc: File | null
}

// #1157 슈퍼관리자 심사
export interface OnurimApplicationDetail {
  id: number
  companyId: number
  companyName: string | null
  applicantName: string | null
  desiredType: OnurimCompanyType
  status: OnurimApplicationStatus
  companyPhone: string | null
  address: string | null
  detailAddress: string | null
  taxInvoiceEmail: string | null
  memo: string | null
  faxNumber: string | null
  bankName: string | null
  accountNumber: string | null
  accountHolder: string | null
  regions: { sido: string; sigungu: string | null }[]
  businessRegUrl: string | null
  bankBookUrl: string | null
  approvedType: OnurimCompanyType | null
  rejectReason: string | null
  processedAt: string | null
  createdAt: string
}

export interface OnurimApplicationPage {
  content: OnurimApplicationDetail[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}
