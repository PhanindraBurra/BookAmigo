import { formatINR } from './money';

export interface StartingRateItem {
  categorySlug: string;
  startingPricePaise: number;
}

export function formatStartingRate(paise: number): string {
  return `Starts at ${formatINR(paise)}`;
}
