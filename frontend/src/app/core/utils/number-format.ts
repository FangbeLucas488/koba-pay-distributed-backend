const NON_BREAKING_SPACE = '\u00A0';

/** Groups digits by thousands with a non-breaking space: 245000 -> "245 000". */
export function groupThousands(value: number | string): string {
  const digitsOnly = String(Math.trunc(Number(value))).replace('-', '');
  const grouped = digitsOnly.replace(/\B(?=(\d{3})+(?!\d))/g, NON_BREAKING_SPACE);
  return Number(value) < 0 ? `-${grouped}` : grouped;
}
