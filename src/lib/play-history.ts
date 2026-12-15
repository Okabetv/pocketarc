import AsyncStorage from '@react-native-async-storage/async-storage';

const STORAGE_KEY = 'retrodex.lastPlayed';

/** When each game was last started, keyed by game folder path (milliseconds). */
export type PlayHistory = Record<string, number>;

export async function loadPlayHistory(): Promise<PlayHistory> {
  try {
    const raw = await AsyncStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as PlayHistory) : {};
  } catch {
    return {};
  }
}

export async function markPlayed(path: string): Promise<PlayHistory> {
  const history = { ...(await loadPlayHistory()), [path]: Date.now() };
  await AsyncStorage.setItem(STORAGE_KEY, JSON.stringify(history));
  return history;
}

/** Whole days between [time] and today, counted on calendar days. */
export function daysAgo(time: number, now = Date.now()): number {
  const day = (t: number) => {
    const d = new Date(t);
    return Date.UTC(d.getFullYear(), d.getMonth(), d.getDate());
  };
  return Math.round((day(now) - day(time)) / 86_400_000);
}
