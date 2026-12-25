import { ManagerGuard } from '@/components/layout/ManagerGuard'

// 파트너는 자기 회사 신청서, 슈퍼관리자는 신청 심사(#1157)
export default function OnurimLayout({ children }: { children: React.ReactNode }) {
  return <ManagerGuard>{children}</ManagerGuard>
}
