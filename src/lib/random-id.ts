/**
 * Random UUID v4 for anonymous ids (error reports, players online).
 * Every nibble is forced to 0–15: on some Android emulators (arm64 code
 * translated to x86) Math.random() misbehaves and the old code produced ids
 * like "NaN…" that the server refused.
 */
export function randomUuid(): string {
  const hex = Array.from({ length: 32 }, () => (((Math.random() * 16) | 0) & 15).toString(16));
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
