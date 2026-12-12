'use client'

import { Suspense } from 'react'
import { OrderDocumentPrint } from '@/components/orders/OrderDocumentPrint'

/** #1129 주문 거래명세표 출력 */
export default function StatementPrintPage() {
  return (
    <Suspense>
      <OrderDocumentPrint kind="statement" />
    </Suspense>
  )
}
