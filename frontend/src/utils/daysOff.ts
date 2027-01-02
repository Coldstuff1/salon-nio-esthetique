import type { Schemas } from '@/api/http'
import { isoWeekday, salonInstant } from '@/utils/dates'

/** The first time off that touches the period between two instants, if any. */
export function timeOffDuring(
  timeOff: Schemas['TimeOff'][],
  startsAt: string,
  endsAt: string,
): Schemas['TimeOff'] | undefined {
  const start = Date.parse(startsAt)
  const end = Date.parse(endsAt)
  return timeOff.find((t) => Date.parse(t.startsAt) < end && start < Date.parse(t.endsAt))
}

/** The end (ISO) of something that starts at an instant and lasts some minutes. */
export function endOf(startsAt: string, minutes: number): string {
  return new Date(Date.parse(startsAt) + minutes * 60_000).toISOString()
}

/** Whether the employee has weekly hours on a salon day (`YYYY-MM-DD`). */
export function worksOn(week: Schemas['Availability'][], day: string): boolean {
  return week.some((w) => w.dayOfWeek === isoWeekday(day))
}

/**
 * Whether time off touches the hours an employee can book on a salon day: their weekly hours, or on a weekday
 * without any, from the earliest start to the latest end of their week (backend `AvailabilityService.hoursOn`).
 */
export function hasTimeOff(
  timeOff: Schemas['TimeOff'][],
  week: Schemas['Availability'][],
  day: string,
): boolean {
  const own = week.filter((w) => w.dayOfWeek === isoWeekday(day))
  if (!week.length) return false
  const windows = own.length
    ? own
    : [
        {
          startTime: week.map((w) => w.startTime).sort()[0]!,
          endTime: week.map((w) => w.endTime).sort().at(-1)!,
        },
      ]
  return windows.some((w) => timeOffDuring(timeOff, salonInstant(day, w.startTime), salonInstant(day, w.endTime)))
}
