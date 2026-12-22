export const AGENT_WORK_TYPE_OPTIONS = [
  {
    code: 'SERVICE_TO_SERVICE',
    label: 'Service-to-Service',
    shortDescription: 'Work and earning arrangement based on individual services/jobs.',
  },
  {
    code: 'HOURLY',
    label: 'Hourly Based',
    shortDescription: 'Work arrangement based on approved hourly terms.',
  },
  {
    code: 'WEEKLY',
    label: 'Weekly Based',
    shortDescription: 'Work arrangement based on approved weekly terms.',
  },
  {
    code: 'MONTHLY',
    label: 'Monthly Based',
    shortDescription: 'Work arrangement based on approved monthly terms.',
  },
] as const;

export function workTypeDisplayLabel(workType: string | null | undefined): string {
  const norm = (workType ?? 'SERVICE_TO_SERVICE').toUpperCase();
  return AGENT_WORK_TYPE_OPTIONS.find((item) => item.code === norm)?.label ?? 'Service-to-Service';
}
