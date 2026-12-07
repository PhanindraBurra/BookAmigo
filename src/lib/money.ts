const MAX_SAFE_PAISE = 1_000_000_000; // ₹1,00,00,000 (1 Crore INR)

export function assertValidPaise(paise: number, allowNegative = false): number {
  if (!Number.isInteger(paise) || !Number.isFinite(paise)) {
    throw new Error('Amount must be a finite integer in paise.');
  }
  if (!allowNegative && paise < 0) {
    throw new Error('Amount cannot be negative.');
  }
  if (Math.abs(paise) > MAX_SAFE_PAISE) {
    throw new Error('Amount exceeds maximum safe limit.');
  }
  return paise;
}

export function toPaise(rupees: number): number {
  if (!Number.isFinite(rupees)) {
    throw new Error('Rupee amount must be finite.');
  }
  return assertValidPaise(Math.round(rupees * 100), rupees < 0);
}

export function toRupees(paise: number): number {
  assertValidPaise(paise, true);
  return paise / 100;
}

export function formatINR(paise: number): string {
  assertValidPaise(paise, true);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: paise % 100 === 0 ? 0 : 2,
    maximumFractionDigits: 2,
  }).format(paise / 100);
}

export function formatRs(paise: number): string {
  return formatINR(paise);
}

export function formatRsShort(paise: number): string {
  assertValidPaise(paise, true);
  const rs = paise / 100;
  if (rs >= 100_000) return `₹${(rs / 100_000).toFixed(1)}L`;
  if (rs >= 1_000) return `₹${(rs / 1_000).toFixed(1)}k`;
  return `₹${Math.round(rs)}`;
}

export function formatHours(hours: number): string {
  if (!Number.isFinite(hours) || hours <= 0) return '0 hrs';
  return hours === 1 ? '1 hr' : `${hours} hrs`;
}

export function rupeesInputValue(paise: number | null | undefined): string {
  if (paise === null || paise === undefined || !Number.isFinite(paise)) return '';
  return String(paise / 100);
}
