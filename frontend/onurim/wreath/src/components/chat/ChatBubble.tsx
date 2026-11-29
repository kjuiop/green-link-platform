import { Sparkles } from 'lucide-react'
import type { ChatMessage } from '@/lib/conversation'

export function EvidenceLine({ text }: { text: string }) {
  return <p className="mt-1 text-xs text-gray-500">원문: {text}</p>
}

export function ChatBubble({ message }: { message: ChatMessage }) {
  if (message.role === 'user') {
    return (
      <div className="flex justify-end">
        <p className="max-w-[80%] rounded-2xl rounded-tr-sm bg-brand-600 px-4 py-2.5 text-sm text-white lg:max-w-[70%] lg:text-base">
          {message.text}
        </p>
      </div>
    )
  }
  return (
    <div className="flex items-start gap-2 lg:gap-3">
      <span className="mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-full bg-brand-100 text-brand-700">
        <Sparkles className="size-4" aria-hidden />
      </span>
      <div className="max-w-[85%] rounded-2xl rounded-tl-sm bg-white px-4 py-2.5 text-sm shadow-sm lg:max-w-none lg:bg-transparent lg:px-0 lg:text-base lg:leading-relaxed lg:shadow-none">
        <p>{message.text}</p>
        {message.evidence && <EvidenceLine text={message.evidence} />}
      </div>
    </div>
  )
}
