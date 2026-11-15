/** Ivorian mobile numbers: 10 digits starting with 01 (Moov), 05 (MTN) or 07 (Orange). */
export const IVORIAN_PHONE_PATTERN = /^(01|05|07)\d{8}$/;

const IVORIAN_COUNTRY_CODE = '+225';

type RawPhone = string | null | undefined;

/** Keeps only the 10 local digits: "+225 07 00 00 00 00" -> "0700000000". */
export function toLocalPhoneDigits(rawPhone: RawPhone): string {
  const digitsOnly = (rawPhone ?? '').replace(/\D/g, '');
  return digitsOnly.startsWith('225') && digitsOnly.length > 10 ? digitsOnly.slice(3) : digitsOnly;
}

/** Returns the international form sent to the API: "+2250700000000". */
export function toInternationalPhone(rawPhone: RawPhone): string {
  return `${IVORIAN_COUNTRY_CODE}${toLocalPhoneDigits(rawPhone)}`;
}

/** Groups the 10 local digits by pairs: "0712345678" -> "07 12 34 56 78". */
export function formatLocalPhone(rawPhone: RawPhone): string {
  return toLocalPhoneDigits(rawPhone).replace(/(\d{2})(?=\d)/g, '$1 ');
}

/** Display form with the country code: "+2250712345678" -> "+225 07 12 34 56 78". */
export function formatInternationalPhone(rawPhone: RawPhone): string {
  const localPhone = formatLocalPhone(rawPhone);
  return localPhone ? `${IVORIAN_COUNTRY_CODE} ${localPhone}` : '';
}
