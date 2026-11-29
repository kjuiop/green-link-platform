export function createSessionStore<T>(key: string, empty: T) {
  const listeners = new Set<() => void>()
  let lastRaw: string | null | undefined
  let lastValue: T = empty

  function notify() {
    listeners.forEach((listener) => listener())
  }

  function getSnapshot(): T {
    const raw = sessionStorage.getItem(key)
    if (raw === lastRaw) return lastValue
    lastRaw = raw
    try {
      lastValue = raw ? (JSON.parse(raw) as T) : empty
    } catch {
      lastValue = empty
    }
    return lastValue
  }

  return {
    subscribe(listener: () => void) {
      listeners.add(listener)
      return () => {
        listeners.delete(listener)
      }
    },
    getSnapshot,
    getServerSnapshot: () => empty,
    set(next: T) {
      sessionStorage.setItem(key, JSON.stringify(next))
      notify()
    },
    reset() {
      sessionStorage.removeItem(key)
      notify()
    },
  }
}
