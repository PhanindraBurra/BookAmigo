export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger';

export interface StatusMeta {
  label: string;
  tone: StatusTone;
}

export const STATUS_META: Record<string, StatusMeta> = {
  PENDING: { label: 'Pending', tone: 'warning' },
  PENDING_PAYMENT: { label: 'Payment Pending', tone: 'warning' },
  AWAITING_AGENT: { label: 'Awaiting Professional', tone: 'info' },
  ACCEPTED: { label: 'Accepted', tone: 'info' },
  REJECTED: { label: 'Rejected', tone: 'danger' },
  CONFIRMED: { label: 'Confirmed', tone: 'info' },
  ASSIGNED: { label: 'Assigned', tone: 'info' },
  ON_THE_WAY: { label: 'On the Way', tone: 'info' },
  ARRIVED: { label: 'Arrived', tone: 'info' },
  IN_PROGRESS: { label: 'In Progress', tone: 'info' },
  COMPLETED: { label: 'Completed', tone: 'success' },
  CANCELLED: { label: 'Cancelled', tone: 'neutral' },
  DISPUTED: { label: 'Disputed', tone: 'danger' },
  APPROVED: { label: 'Approved', tone: 'success' },
  SUSPENDED: { label: 'Suspended', tone: 'danger' },
  PAID: { label: 'Paid', tone: 'success' },
  FAILED: { label: 'Failed', tone: 'danger' },
  REFUNDED: { label: 'Refunded', tone: 'neutral' },
  PROCESSING: { label: 'Processing', tone: 'info' },
};

export function getStatusMeta(status: string | null | undefined): StatusMeta {
  if (!status) return { label: 'Unknown', tone: 'neutral' };
  return STATUS_META[status.toUpperCase()] ?? { label: status, tone: 'neutral' };
}

export function statusLabel(status: string | null | undefined): string {
  return getStatusMeta(status).label;
}

export function statusColor(status: string | null | undefined): string {
  const tone = getStatusMeta(status).tone;
  switch (tone) {
    case 'success':
      return 'bg-[#E7F4EC] text-[#17633A]';
    case 'warning':
      return 'bg-[#FFF2C7] text-[#8A5A00]';
    case 'danger':
      return 'bg-[#FCE8E8] text-[#9B3030]';
    case 'info':
      return 'bg-[#E7ECF8] text-[#132352]';
    default:
      return 'bg-[#EDE4D3] text-[#4D4638]';
  }
}
