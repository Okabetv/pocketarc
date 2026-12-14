package io.github.nelloascioneweb.retrodex.engine

import android.content.Intent
import com.mkxpz.MainActivity
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.io.File
import java.io.IOException
import java.nio.charset.Charset
import java.util.zip.ZipFile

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

  /**
   * Extracts [zip] into [dest]. If the archive keeps the game inside a folder,
   * that folder level is removed, so Game.ini always ends up in [dest].
   * Existing files are overwritten (a half-finished copy gets completed).
   */
  private fun extractZip(zip: File, dest: File, onProgress: (Int, Int) -> Unit) {
    try {
      extractZip(zip, dest, Charsets.UTF_8, onProgress)
    } catch (e: IllegalArgumentException) {
      // Old Windows zips store non-UTF-8 file names (code page 437).
      extractZip(zip, dest, Charset.forName("IBM437"), onProgress)
    }
  }

  private fun extractZip(zip: File, dest: File, charset: Charset, onProgress: (Int, Int) -> Unit) {
    ZipFile(zip, charset).use { zf ->
      val entries = zf.entries().toList().filter { !it.isDirectory }
      val names = entries.map { it.name.replace('\\', '/') }
      val prefix = if (names.any { it.equals("Game.ini", ignoreCase = true) }) {
        ""
      } else {
        names.filter { it.substringAfterLast('/').equals("Game.ini", ignoreCase = true) }
          .minByOrNull { it.length }
          ?.substringBeforeLast('/')
          ?.plus("/")
          ?: ""
      }
      val root = dest.canonicalFile
      root.mkdirs()
      val buffer = ByteArray(256 * 1024)
      entries.forEachIndexed { index, entry ->
        val name = names[index]
        if (name.startsWith(prefix)) {
          val out = File(root, name.removePrefix(prefix)).canonicalFile
          if (!out.path.startsWith(root.path + File.separator)) {
            throw IOException("Invalid path in archive: $name")
          }
          out.parentFile?.mkdirs()
          zf.getInputStream(entry).use { input ->
            out.outputStream().use { output ->
              while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                output.write(buffer, 0, n)
              }
            }
          }
        }
        if (index % 50 == 0 || index == entries.size - 1) onProgress(index + 1, entries.size)
      }
    }
  }

  override fun definition() = ModuleDefinition {
    Name("RetrodexEngine")

    Events("onExtractProgress")

    Function("listArchives") {
      val archives: List<Map<String, Any>> = gamesDir().listFiles()
        ?.filter { it.isFile && it.name.endsWith(".zip", ignoreCase = true) }
        ?.sortedBy { it.name.lowercase() }
        ?.map { mapOf("name" to it.name, "path" to it.absolutePath, "size" to it.length().toDouble()) }
        ?: emptyList()
      archives
    }

    // Extracts games/<name>.zip into games/<name>/ and deletes the zip on success.
    AsyncFunction("extractArchive") { path: String ->
      val zip = File(path)
      if (!zip.isFile) throw IllegalArgumentException("File not found: $path")
      val dest = File(zip.parentFile, zip.name.substringBeforeLast('.'))
      extractZip(zip, dest) { done, total ->
        sendEvent("onExtractProgress", mapOf("path" to path, "done" to done, "total" to total))
      }
      if (!File(dest, "Game.ini").isFile) {
        throw IOException("Game.ini not found in the archive")
      }
      zip.delete()
      dest.absolutePath
    }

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
