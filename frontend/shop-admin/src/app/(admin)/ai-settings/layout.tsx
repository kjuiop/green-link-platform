import { ManagerGuard } from '@/components/layout/ManagerGuard'

export default function AiSettingsLayout({ children }: { children: React.ReactNode }) {
  return <ManagerGuard>{children}</ManagerGuard>
}
