import { Platform } from 'react-native';
import { requireOptionalNativeModule } from 'expo-modules-core';

export type InstalledGame = {
  /** Folder name inside the games directory. */
  folder: string;
  /** Absolute path of the game folder (contains Game.ini). */
  path: string;
  /** Title read from Game.ini, or the folder name. */
  title: string;
};

type NativeEngine = {
  getGamesDirectory(): string;
  isEngineInstalled(): boolean;
  listGames(): InstalledGame[];
  launchGame(path: string): void;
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

/** Starts the engine on the given game folder (opens a full-screen activity). */
export function launchGame(path: string): void {
  if (!native) throw new Error('Engine not available in this build');
  native.launchGame(path);
}
