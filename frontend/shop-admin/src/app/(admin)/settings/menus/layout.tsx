import { SuperAdminGuard } from '@/components/layout/SuperAdminGuard'

export default function SettingsMenusLayout({ children }: { children: React.ReactNode }) {
  return <SuperAdminGuard>{children}</SuperAdminGuard>
}
