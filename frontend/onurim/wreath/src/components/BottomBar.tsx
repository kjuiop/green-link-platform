import type { ReactNode } from 'react'

export function BottomBar({ children, className = '' }: { children: ReactNode; className?: string }) {
  return (
    <div className="sticky bottom-0 border-t border-gray-100 bg-white p-4 lg:border-t-0 lg:px-5 lg:pb-6">
      <div className={`lg:rounded-3xl lg:border lg:border-gray-200 lg:p-4 lg:shadow-md ${className}`}>{children}</div>
    </div>
  )
}
