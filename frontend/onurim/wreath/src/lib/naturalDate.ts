const WEEKDAYS = '일월화수목금토'

function pad(n: number): string {
  return String(n).padStart(2, '0')
}

function startOfDay(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate())
}

function addDays(date: Date, days: number): Date {
  const next = new Date(date)
  next.setDate(next.getDate() + days)
  return next
}

function parseDay(text: string, today: Date): Date | null {
  const monthDay = text.match(/(\d{1,2})\s*월\s*(\d{1,2})\s*일/)
  if (monthDay) {
    const month = Number(monthDay[1]) - 1
    const day = Number(monthDay[2])
    let candidate = new Date(today.getFullYear(), month, day)
    if (candidate.getMonth() !== month) return null
    if (candidate < today) candidate = new Date(today.getFullYear() + 1, month, day)
    return candidate
  }

  if (/모레/.test(text)) return addDays(today, 2)
  if (/내일/.test(text)) return addDays(today, 1)
  if (/오늘/.test(text)) return today

  const weekday = text.match(/([일월화수목금토])요일/)
  if (weekday) {
    const target = WEEKDAYS.indexOf(weekday[1])
    const thisMonday = addDays(today, -((today.getDay() + 6) % 7))
    const targetOffset = (target + 6) % 7
    if (/다음\s*주/.test(text)) return addDays(thisMonday, 7 + targetOffset)
    if (/이번\s*주/.test(text)) {
      const day = addDays(thisMonday, targetOffset)
      return day < today ? addDays(day, 7) : day
    }
    const diff = (target - today.getDay() + 7) % 7
    return addDays(today, diff)
  }
  return null
}

function parseTime(text: string): { hour: number; minute: number; nextDay: boolean } | null {
  const colon = text.match(/(\d{1,2}):(\d{2})/)
  const korean = text.match(/(\d{1,2})\s*시\s*(?:(\d{1,2})\s*분|(반))?/)
  let hour: number
  let minute: number
  if (colon) {
    hour = Number(colon[1])
    minute = Number(colon[2])
  } else if (korean) {
    hour = Number(korean[1])
    minute = korean[3] ? 30 : Number(korean[2] ?? 0)
  } else {
    return null
  }
  if (hour > 24 || minute > 59) return null

  const am = /오전|아침|새벽/.test(text)
  const pm = /오후|낮|저녁|밤/.test(text)
  let nextDay = false

  if (hour >= 13) {
    if (hour === 24) {
      hour = 0
      nextDay = true
    }
  } else if (am) {
    if (hour === 12) hour = 0
  } else if (pm) {
    if (hour === 12) {
      if (/밤/.test(text)) {
        hour = 0
        nextDay = true
      }
    } else {
      hour += 12
    }
  } else if (hour >= 1 && hour <= 11) {
    return null
  }
  return { hour, minute, nextDay }
}

export function parseNaturalDate(text: string, now: Date = new Date()): string | null {
  const today = startOfDay(now)
  const day = parseDay(text, today)
  const time = parseTime(text)
  if (!day || !time) return null
  const date = time.nextDay ? addDays(day, 1) : day
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(time.hour)}:${pad(time.minute)}`
}
