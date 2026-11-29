import { Sparkles } from 'lucide-react'

export function ChatAvatar() {
  return (
    <span className="mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-full bg-brand-100 text-brand-700">
      <Sparkles className="size-4" aria-hidden />
    </span>
  )
}
