import { describe, expect, it } from 'vitest';

import {
  formatInternationalPhone,
  IVORIAN_PHONE_PATTERN,
  toInternationalPhone,
  toLocalPhoneDigits,
} from './phone.util';

describe('phone utils', () => {
  it('extracts the 10 local digits from any common notation', () => {
    expect(toLocalPhoneDigits('07 12 34 56 78')).toBe('0712345678');
    expect(toLocalPhoneDigits('+225 07 12 34 56 78')).toBe('0712345678');
  });

  it('builds the international and display forms', () => {
    expect(toInternationalPhone('07 12 34 56 78')).toBe('+2250712345678');
    expect(formatInternationalPhone('+2250712345678')).toBe('+225 07 12 34 56 78');
  });

  it('accepts only Moov (01), MTN (05) and Orange (07) numbers', () => {
    expect(IVORIAN_PHONE_PATTERN.test('0712345678')).toBe(true);
    expect(IVORIAN_PHONE_PATTERN.test('0212345678')).toBe(false);
    expect(IVORIAN_PHONE_PATTERN.test('071234567')).toBe(false);
  });
});
