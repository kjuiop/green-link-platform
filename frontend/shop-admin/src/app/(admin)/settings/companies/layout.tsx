import { SuperAdminGuard } from '@/components/layout/SuperAdminGuard'

export default function SettingsCompaniesLayout({ children }: { children: React.ReactNode }) {
  return <SuperAdminGuard>{children}</SuperAdminGuard>
}
