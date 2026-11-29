export interface CompanyOverview {
  companyId: number
  companyName: string | null
  onurimEnabled: boolean
  approvedCount: number
  pendingCount: number
  suspendedCount: number
  brandCount: number
  partnerAdmins: { name: string | null; loginId: string | null }[]
}
