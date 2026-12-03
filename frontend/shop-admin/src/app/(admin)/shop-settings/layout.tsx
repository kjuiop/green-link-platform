import { ManagerGuard } from '@/components/layout/ManagerGuard'

export default function ShopSettingsLayout({ children }: { children: React.ReactNode }) {
  return <ManagerGuard>{children}</ManagerGuard>
}
