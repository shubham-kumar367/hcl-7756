export const DAYS_OF_WEEK: { value: number; label: string }[] = [
  { value: 1, label: 'Monday' },
  { value: 2, label: 'Tuesday' },
  { value: 3, label: 'Wednesday' },
  { value: 4, label: 'Thursday' },
  { value: 5, label: 'Friday' },
  { value: 6, label: 'Saturday' },
  { value: 7, label: 'Sunday' },
];

export function dayOfWeekLabel(day: number): string {
  return DAYS_OF_WEEK.find((d) => d.value === day)?.label ?? `Day ${day}`;
}

export function todayIsoDate(): string {
  const now = new Date();
  const offsetMs = now.getTimezoneOffset() * 60000;
  return new Date(now.getTime() - offsetMs).toISOString().slice(0, 10);
}

export function addDaysIsoDate(days: number): string {
  const target = new Date();
  target.setDate(target.getDate() + days);
  const offsetMs = target.getTimezoneOffset() * 60000;
  return new Date(target.getTime() - offsetMs).toISOString().slice(0, 10);
}

export function formatSlotTime(isoDateTime: string): string {
  const date = new Date(isoDateTime);
  if (Number.isNaN(date.getTime())) {
    return isoDateTime.slice(11, 16);
  }
  return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}
