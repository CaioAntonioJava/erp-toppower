import { afterEach, expect, it, vi } from 'vitest'
import { addDaysIso, firstOfMonthIso, todayIso } from '../../lib/date'

afterEach(() => { vi.useRealTimers() })

it('mantém o dia de São Paulo após as 21h, inclusive na virada do ano', () => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date('2027-01-01T02:59:59Z'))
  expect(todayIso()).toBe('2026-12-31')
  expect(firstOfMonthIso()).toBe('2026-12-01')
  expect(addDaysIso(1)).toBe('2027-01-01')
  vi.advanceTimersByTime(1000)
  expect(todayIso()).toBe('2027-01-01')
})
