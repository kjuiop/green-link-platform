import { AuthGuard } from '@/components/auth/AuthGuard'

export default function PopupLayout({ children }: { children: React.ReactNode }) {
  return <AuthGuard>{children}</AuthGuard>
}
