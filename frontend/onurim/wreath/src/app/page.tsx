import type { Metadata } from 'next'
import { HomeView } from '@/components/home/HomeView'
import { pageMetadata } from '@/lib/site'

export const metadata: Metadata = pageMetadata('/', null)

export default function HomePage() {
  return <HomeView />
}
