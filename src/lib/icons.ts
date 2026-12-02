export const SERVICE_CATEGORY_ICONS: Record<string, string> = {
  ac: 'Wind',
  electrical: 'Zap',
  plumbing: 'Droplets',
  cleaning: 'Sparkles',
  appliances: 'Wrench',
  painting: 'Paintbrush',
  carpentry: 'Hammer',
  'pest-control': 'Bug',
  salon: 'Scissors',
};

export function getCategoryIconName(slug: string | null | undefined): string {
  if (!slug) return 'Wrench';
  return SERVICE_CATEGORY_ICONS[slug.toLowerCase()] ?? 'Wrench';
}

export const getServiceIcon = getCategoryIconName;
