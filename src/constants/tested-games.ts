/**
 * Games checked end to end on Retrodex (import, maps, battles, menus, sound)
 * on the emulator and on real phones. Shown in the first-run guide and in
 * Settings. Names without the franchise word on purpose (see AGENTS.md).
 * `patch`: a translation patch tested with it (language code).
 */
export type TestedGame = { name: string; version?: string; patch?: string };

export const TESTED_GAMES: TestedGame[] = [
  { name: 'Re:Union', patch: 'ITA' },
  { name: 'Opalo', version: '2.11', patch: 'ITA' },
  { name: 'Reborn', version: '19.5' },
  { name: 'Xenoverse' },
  { name: 'Fire Ash' },
  { name: 'Unbreakable Ties' },
];
