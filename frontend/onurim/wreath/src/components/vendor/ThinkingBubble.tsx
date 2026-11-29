import { ChatAvatar } from '@/components/vendor/ChatAvatar'

export function ThinkingBubble({ label = '꽃집을 찾는 중…' }: { label?: string }) {
  return (
    <div className="flex items-start gap-2 lg:gap-3" role="status" aria-live="polite">
      <ChatAvatar />
      <div className="flex items-center gap-2 rounded-2xl rounded-tl-sm bg-white px-4 py-2.5 text-sm text-gray-500 shadow-sm lg:bg-transparent lg:px-0 lg:text-base lg:shadow-none">
        <span className="flex gap-1" aria-hidden>
          <span className="size-1.5 rounded-full bg-gray-400 motion-safe:animate-bounce" />
          <span className="size-1.5 rounded-full bg-gray-400 [animation-delay:150ms] motion-safe:animate-bounce" />
          <span className="size-1.5 rounded-full bg-gray-400 [animation-delay:300ms] motion-safe:animate-bounce" />
        </span>
        {label}
      </div>
    </div>
  )
}
