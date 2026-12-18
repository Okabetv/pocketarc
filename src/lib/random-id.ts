/**
 * Random UUID v4 for anonymous ids (error reports, players online).
 * Every nibble is forced to 0–15: on some Android emulators (arm64 code
 * translated to x86) Math.random() returns huge numbers and the old code
 * produced ids hundreds of characters long that the server refused.
 */
let calls = 0;

export function randomUuid(): string {
  // Math.random() mixed with a clock-seeded xorshift, so that even where
  // Math.random() is broken two phones don't end up with the same id.
  let x = (Date.now() ^ (Math.random() * 0x7fffffff) ^ Math.imul(++calls, 0x9e3779b9)) | 1;
  const next = () => {
    x ^= x << 13;
    x ^= x >>> 17;
    x ^= x << 5;
    return x;
  };
  const hex = Array.from({ length: 32 }, () => ((((Math.random() * 16) | 0) ^ next()) & 15).toString(16));
  hex[12] = '4';
  hex[16] = ((parseInt(hex[16], 16) & 3) | 8).toString(16);
  const h = hex.join('');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

/** True for an id made by randomUuid() (used to replace broken saved ids). */
export function isUuid(id: string | null | undefined): id is string {
  return !!id && UUID.test(id);
}
