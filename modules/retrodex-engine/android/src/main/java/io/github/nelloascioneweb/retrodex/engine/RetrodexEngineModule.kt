package io.github.nelloascioneweb.retrodex.engine

import android.content.Intent
import com.mkxpz.MainActivity
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.io.File

/**
 * Bridge between the Expo app and the mkxp-z engine activity.
 *
 * Games live in the app's external files folder, under "games/<name>/"
 * (on the phone: Android/data/io.github.nelloascioneweb.retrodex/files/games),
 * which can be filled from a PC over USB without extra permissions.
 */
class RetrodexEngineModule : Module() {
  private val context
    get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()

  private fun gamesDir(): File {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    return File(base, "games").apply { mkdirs() }
  }

  private fun readTitle(ini: File): String? = try {
    ini.readLines(Charsets.UTF_8)
      .map { it.trim().trimStart('﻿') }
      .firstOrNull { it.startsWith("Title=", ignoreCase = true) }
      ?.substringAfter('=')
      ?.trim()
      ?.takeIf { it.isNotEmpty() }
  } catch (e: Exception) {
    null
  }

  override fun definition() = ModuleDefinition {
    Name("RetrodexEngine")

    Function("getGamesDirectory") {
      gamesDir().absolutePath
    }

    Function("isEngineInstalled") {
      File(context.applicationInfo.nativeLibraryDir, "libmkxp-z.so").exists()
    }

    Function("listGames") {
      val games: List<Map<String, String>> = gamesDir().listFiles()
        ?.filter { it.isDirectory && File(it, "Game.ini").isFile }
        ?.sortedBy { it.name.lowercase() }
        ?.map { dir ->
          mapOf(
            "folder" to dir.name,
            "path" to dir.absolutePath,
            "title" to (readTitle(File(dir, "Game.ini")) ?: dir.name)
          )
        }
        ?: emptyList()
      games
    }

    Function("launchGame") { path: String ->
      val dir = File(path)
      if (!File(dir, "Game.ini").isFile) {
        throw IllegalArgumentException("Game.ini not found in $path")
      }
      val intent = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_GAME_PATH, dir.absolutePath)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }
  }
}
