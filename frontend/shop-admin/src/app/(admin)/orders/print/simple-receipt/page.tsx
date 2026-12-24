'use client'

import { Suspense } from 'react'
import { OrderDocumentPrint } from '@/components/orders/OrderDocumentPrint'

/** #1129 주문 간이영수증 출력 */
export default function SimpleReceiptPrintPage() {
  return (
    <Suspense>
      <OrderDocumentPrint kind="simple-receipt" />
    </Suspense>
  )
}
