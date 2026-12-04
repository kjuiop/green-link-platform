import { SuperAdminGuard } from '@/components/layout/SuperAdminGuard'

export default function SettingsSiteLayout({ children }: { children: React.ReactNode }) {
  return <SuperAdminGuard>{children}</SuperAdminGuard>
}
