import { AuthGuard } from '@/components/auth/AuthGuard'

export default function PrintLayout({ children }: { children: React.ReactNode }) {
  return <AuthGuard>{children}</AuthGuard>
}
