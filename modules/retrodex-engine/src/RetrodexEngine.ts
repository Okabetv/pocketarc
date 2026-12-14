import { Platform } from 'react-native';
import { requireOptionalNativeModule, type EventSubscription } from 'expo-modules-core';

export type InstalledGame = {
  /** Folder name inside the games directory. */
  folder: string;
  /** Absolute path of the game folder (contains Game.ini). */
  path: string;
  /** Title read from Game.ini, or the folder name. */
  title: string;
};

export type GameArchive = {
  /** File name, e.g. "ReUnion.zip". */
  name: string;
  /** Absolute path of the archive. */
  path: string;
  /** Size in bytes. */
  size: number;
};

export type ExtractProgress = { path: string; done: number; total: number };

type NativeEngine = {
  getGamesDirectory(): string;
  isEngineInstalled(): boolean;
  listGames(): InstalledGame[];
  listArchives?(): GameArchive[];
  extractArchive?(path: string): Promise<string>;
  launchGame(path: string): void;
  addListener(event: 'onExtractProgress', listener: (e: ExtractProgress) => void): EventSubscription;
};

// Optional: the module is missing on web and in builds made before phase 2.
const native =
  Platform.OS === 'android' ? requireOptionalNativeModule<NativeEngine>('RetrodexEngine') : null;

/** True when this build contains the mkxp-z engine. */
export function isEngineAvailable(): boolean {
  try {
    return !!native && native.isEngineInstalled();
  } catch {
    return false;
  }
}

/** Absolute path of the folder where games are copied (one subfolder per game). */
export function getGamesDirectory(): string | null {
  return native ? native.getGamesDirectory() : null;
}

/** Games found in the games folder (subfolders that contain Game.ini). */
export function listGames(): InstalledGame[] {
  return native ? native.listGames() : [];
}

/** .zip files waiting in the games folder. */
export function listArchives(): GameArchive[] {
  return native?.listArchives ? native.listArchives() : [];
}

/**
 * Extracts games/<name>.zip into games/<name>/ (deleting the zip when done).
 * Resolves with the game folder path.
 */
export async function extractArchive(
  path: string,
  onProgress?: (done: number, total: number) => void
): Promise<string> {
  if (!native?.extractArchive) throw new Error('Engine not available in this build');
  const sub = onProgress
    ? native.addListener('onExtractProgress', (e) => {
        if (e.path === path) onProgress(e.done, e.total);
      })
    : null;
  try {
    return await native.extractArchive(path);
  } finally {
    sub?.remove();
  }
}

/** Starts the engine on the given game folder (opens a full-screen activity). */
export function launchGame(path: string): void {
  if (!native) throw new Error('Engine not available in this build');
  native.launchGame(path);
}
