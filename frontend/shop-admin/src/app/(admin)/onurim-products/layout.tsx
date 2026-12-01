import { ManagerGuard } from '@/components/layout/ManagerGuard'

export default function OnurimProductsLayout({ children }: { children: React.ReactNode }) {
  return <ManagerGuard>{children}</ManagerGuard>
}
