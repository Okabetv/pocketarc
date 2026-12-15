import AsyncStorage from '@react-native-async-storage/async-storage';

import { canManageArt, downloadArt, type InstalledGame } from '../../modules/retrodex-engine';

/**
 * Cover art from SteamGridDB (community artwork, the same source used by
 * Playnite and LaunchBox). Images are downloaded to the phone, never hosted
 * by Retrodex. Needs an API key, set at build time in the EAS environment
 * variable EXPO_PUBLIC_STEAMGRIDDB_KEY; without it this does nothing.
 */
const KEY = process.env.EXPO_PUBLIC_STEAMGRIDDB_KEY ?? '';
const API = 'https://www.steamgriddb.com/api/v2';
const STATE_KEY = 'retrodex.coverArt.v2';
/** Wait this long before searching again for a game that had no art. */
const RETRY_MS = 3 * 24 * 3600 * 1000;

type Image = { url: string; width: number; height: number; author?: { name?: string } };
type ArtState = Record<string, { tried: number; index: number }>;

export function onlineArtAvailable(): boolean {
  return KEY.length > 0 && canManageArt();
}

async function api<T>(path: string): Promise<T[]> {
  const res = await fetch(`${API}${path}`, { headers: { Authorization: `Bearer ${KEY}` } });
  if (!res.ok) throw new Error(`SteamGridDB: HTTP ${res.status}`);
  const body = (await res.json()) as { success: boolean; data?: T[] };
  return body.success && Array.isArray(body.data) ? body.data : [];
}

/** Search terms for a game title: as written, then without the "Pokémon" prefix. */
function searchTerms(title: string): string[] {
  const clean = title.replace(/[_]+/g, ' ').replace(/\s+/g, ' ').trim();
  const accented = clean.replace(/^pokemon\b/i, 'Pokémon');
  const short = clean.replace(/^pok[eé]mon\s*[:\-–]?\s*/i, '').trim();
  const plain = short.replace(/[^\p{L}\p{N}\s]/gu, ' ').replace(/\s+/g, ' ').trim();
  return [...new Set([clean, accented, short, plain].filter((t) => t.length > 1))];
}

async function findGameId(title: string): Promise<number | null> {
  for (const term of searchTerms(title)) {
    const results = await api<{ id: number; name: string }>(
      `/search/autocomplete/${encodeURIComponent(term)}`
    );
    console.log(`[Retrodex] cover search "${term}": ${results.slice(0, 3).map((r) => r.name).join(', ') || 'nothing'}`);
    if (results.length > 0) return results[0].id;
  }
  return null;
}

const FILTERS = 'types=static&nsfw=false&humor=false&epilepsy=false';
const isWide = (i: Image) => i.width > i.height;

/** The index-th choice (wrapping) of each kind: [hero, grid] for the Library. */
async function pickArt(gameId: number, index: number): Promise<{ hero?: Image; grid?: Image }> {
  const [heroes, grids] = await Promise.all([
    api<Image>(`/heroes/game/${gameId}?${FILTERS}`),
    api<Image>(`/grids/game/${gameId}?${FILTERS}`),
  ]);
  const wideGrids = grids.filter(isWide);
  const tallGrids = grids.filter((g) => !isWide(g));
  // Featured game: wide banner first. Cartridges (4:3 thumbnails): wide
  // cover first, then the banner, and a tall box art only as a last resort.
  const heroChoices = [...heroes, ...wideGrids, ...tallGrids];
  const gridChoices = [...wideGrids, ...heroes, ...tallGrids];
  const at = (list: Image[]) => (list.length ? list[index % list.length] : undefined);
  return { hero: at(heroChoices), grid: at(gridChoices) };
}

async function loadState(): Promise<ArtState> {
  try {
    return JSON.parse((await AsyncStorage.getItem(STATE_KEY)) ?? '{}') as ArtState;
  } catch {
    return {};
  }
}

async function saveState(state: ArtState) {
  await AsyncStorage.setItem(STATE_KEY, JSON.stringify(state));
}

const credit = (i?: Image) => (i?.author?.name ? `${i.author.name} · SteamGridDB` : 'SteamGridDB');

/**
 * Downloads the index-th art choice for a game. Resolves true if something
 * was saved, false if the game or its art is not on SteamGridDB. Throws on
 * network or storage errors.
 */
async function fetchArt(game: InstalledGame, index: number): Promise<boolean> {
  const id = await findGameId(game.title);
  if (id == null) return false;
  const { hero, grid } = await pickArt(id, index);
  let saved = false;
  if (hero) saved = !!(await downloadArt(game.path, 'hero', hero.url, credit(hero))) || saved;
  if (grid) saved = !!(await downloadArt(game.path, 'grid', grid.url, credit(grid))) || saved;
  return saved;
}

/**
 * Downloads art for games that have none yet (one search per game, retried
 * after a few days if nothing was found). Resolves true if any art was saved.
 */
export async function fetchMissingArt(games: InstalledGame[]): Promise<boolean> {
  if (!onlineArtAvailable()) return false;
  const state = await loadState();
  let changed = false;
  for (const game of games) {
    if (game.heroArt || game.gridArt) continue;
    const entry = state[game.path];
    if (entry?.tried && Date.now() - entry.tried < RETRY_MS) continue;
    const index = entry?.index ?? 0;
    try {
      const saved = await fetchArt(game, index);
      changed = saved || changed;
      // Wait before searching again only when SteamGridDB has nothing for
      // this game; after an error (no network…) try again next time.
      state[game.path] = { tried: saved ? 0 : Date.now(), index };
    } catch (e) {
      console.warn('[Retrodex] cover art', game.title, e);
    }
  }
  await saveState(state);
  return changed;
}

/** Replaces a game's downloaded art with the next choice on SteamGridDB. */
export async function nextArt(game: InstalledGame): Promise<boolean> {
  const state = await loadState();
  const index = (state[game.path]?.index ?? 0) + 1;
  state[game.path] = { tried: Date.now(), index };
  await saveState(state);
  return fetchArt(game, index);
}

/** Cover for the featured game: picked by the user, then downloaded, then the game's title screen. */
export function heroCover(game: InstalledGame): string | undefined {
  return game.customArt ?? game.heroArt ?? game.gridArt ?? game.cover;
}

/** Cover for a cartridge. */
export function cartridgeCover(game: InstalledGame): string | undefined {
  return game.customArt ?? game.gridArt ?? game.heroArt ?? game.cover;
}

/** Credit line for the downloaded art shown on the featured game, if any. */
export function heroCredit(game: InstalledGame): string | undefined {
  if (game.customArt) return undefined;
  if (game.heroArt) return game.heroCredit;
  if (game.gridArt) return game.gridCredit;
  return undefined;
}
