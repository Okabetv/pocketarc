package io.github.nelloascioneweb.retrodex.engine

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.mkxpz.MainActivity
import expo.modules.kotlin.Promise
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.io.File
import java.io.IOException
import java.nio.charset.Charset
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * Bridge between the Expo app and the mkxp-z engine activity.
 *
 * Games live in the app's external files folder, under "games/<name>/"
 * (on the phone: Android/data/io.github.nelloascioneweb.retrodex/files/games),
 * which can be filled from a PC over USB without extra permissions.
 */
class RetrodexEngineModule : Module() {
  private var pendingPick: Promise? = null

  private class CountingStream(input: InputStream) : FilterInputStream(input) {
    var count = 0L
    override fun read(): Int = super.read().also { if (it >= 0) count++ }
    override fun read(b: ByteArray, off: Int, len: Int): Int =
      super.read(b, off, len).also { if (it > 0) count += it }
  }

  /** Folder that contains Game.ini: [dir] itself or a subfolder (max 3 levels). */
  private fun findGameFolder(dir: File, depth: Int = 0): File? {
    if (File(dir, "Game.ini").isFile) return dir
    if (depth >= 3) return null
    return dir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }
      ?.firstNotNullOfOrNull { findGameFolder(it, depth + 1) }
  }

  /** Streams a zip (from the system file picker) into [dest]. */
  private fun extractZipStream(uri: Uri, dest: File, charset: java.nio.charset.Charset, size: Long, key: String) {
    val resolver = context.contentResolver
    val root = dest.canonicalFile
    root.mkdirs()
    val raw = resolver.openInputStream(uri) ?: throw IOException("Cannot open the file")
    val counting = CountingStream(raw.buffered(1024 * 1024))
    ZipInputStream(counting, charset).use { zip ->
      val buffer = ByteArray(256 * 1024)
      var files = 0
      var lastReport = 0L
      while (true) {
        val entry = zip.nextEntry ?: break
        val name = entry.name.replace('\\', '/')
        val out = File(root, name).canonicalFile
        if (!out.path.startsWith(root.path + File.separator)) {
          throw IOException("Invalid path in archive: $name")
        }
        if (entry.isDirectory) {
          out.mkdirs()
        } else {
          out.parentFile?.mkdirs()
          out.outputStream().use { output ->
            while (true) {
              val n = zip.read(buffer)
              if (n < 0) break
              output.write(buffer, 0, n)
            }
          }
          files++
        }
        if (counting.count - lastReport > 8L * 1024 * 1024) {
          lastReport = counting.count
          sendEvent("onExtractProgress", mapOf("path" to key, "done" to counting.count.toDouble(), "total" to size.toDouble(), "files" to files))
        }
      }
    }
  }
  private val context
    get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()

  /** Folder for games copied by hand over USB (Android/data/<package>/files/games). */
  private fun gamesDir(): File {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    return File(base, "games").apply { mkdirs() }
  }

  /**
   * Folder for games imported by the app. Internal storage: always owned by the
   * app (folders created from a PC inside Android/data can be unreadable).
   */
  private fun importedGamesDir(): File = File(context.filesDir, "games").apply { mkdirs() }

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
   * Picture to show as the game's cover: the title screen in Graphics/Titles
   * (a file named like "title" if there is one, otherwise the largest image).
   * Null when the graphics are packed in an encrypted archive.
   */
  private fun findCover(game: File): String? {
    val titles = File(game, "Graphics/Titles").takeIf { it.isDirectory }
      ?: game.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("Graphics", true) }
        ?.listFiles()?.firstOrNull { it.isDirectory && it.name.equals("Titles", true) }
      ?: return null
    val images = titles.listFiles()
      ?.filter { it.isFile && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "bmp") }
      ?: return null
    return (images.firstOrNull { it.nameWithoutExtension.equals("title", true) }
      ?: images.filter { it.nameWithoutExtension.contains("title", true) }.maxByOrNull { it.length() }
      ?: images.maxByOrNull { it.length() })?.absolutePath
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

    // Opens the system file picker for a .zip; resolves with {uri, name, size} or null.
    AsyncFunction("pickZip") { promise: Promise ->
      if (pendingPick != null) {
        promise.reject("ERR_PICK_PENDING", "A file picker is already open", null)
        return@AsyncFunction
      }
      val activity = appContext.currentActivity ?: throw Exceptions.MissingActivity()
      val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("*/*")
        .putExtra(
          Intent.EXTRA_MIME_TYPES,
          arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
        )
      pendingPick = promise
      activity.startActivityForResult(intent, PICK_ZIP_REQUEST)
    }

    OnActivityResult { _, payload ->
      if (payload.requestCode != PICK_ZIP_REQUEST) return@OnActivityResult
      val promise = pendingPick ?: return@OnActivityResult
      pendingPick = null
      val uri = payload.data?.data
      if (payload.resultCode != Activity.RESULT_OK || uri == null) {
        promise.resolve(null)
        return@OnActivityResult
      }
      var name = "game.zip"
      var size = 0L
      context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
          val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sz = c.getColumnIndex(OpenableColumns.SIZE)
          if (n >= 0) name = c.getString(n) ?: name
          if (sz >= 0 && !c.isNull(sz)) size = c.getLong(sz)
        }
      }
      promise.resolve(mapOf("uri" to uri.toString(), "name" to name, "size" to size.toDouble()))
    }

    // Extracts a picked zip into games/<zip name>/; resolves with the game folder path.
    AsyncFunction("importZip") { uriString: String, name: String, size: Double ->
      val uri = Uri.parse(uriString)
      val folderName = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 ._-]"), "_").trim().ifEmpty { "game" }
      val dest = File(importedGamesDir(), folderName)
      try {
        extractZipStream(uri, dest, Charsets.UTF_8, size.toLong(), uriString)
      } catch (e: IllegalArgumentException) {
        extractZipStream(uri, dest, Charset.forName("IBM437"), size.toLong(), uriString)
      }
      val game = findGameFolder(dest) ?: throw IOException("Game.ini not found in the archive")
      game.absolutePath
    }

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
      val games: List<Map<String, String>> = listOf(importedGamesDir(), gamesDir())
        .flatMap { it.listFiles()?.toList() ?: emptyList() }
        .filter { it.isDirectory }
        .sortedBy { it.name.lowercase() }
        .mapNotNull { findGameFolder(it) }
        .map { dir ->
          mapOf(
            "folder" to dir.name,
            "path" to dir.absolutePath,
            "title" to (readTitle(File(dir, "Game.ini")) ?: dir.name)
          ) + (findCover(dir)?.let { mapOf("cover" to it) } ?: emptyMap())
        }
      games
    }

    // Deletes an installed game: its top folder inside one of the games folders.
    // Refuses any path outside them.
    AsyncFunction("deleteGame") { path: String ->
      val target = File(path).canonicalFile
      val top = listOf(importedGamesDir(), gamesDir()).map { it.canonicalFile }
        .firstNotNullOfOrNull { root ->
          generateSequence(target) { it.parentFile }.firstOrNull { it.parentFile == root }
        } ?: throw IllegalArgumentException("Not an installed game: $path")
      if (!top.deleteRecursively()) throw IOException("Could not delete $top")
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

  companion object {
    private const val PICK_ZIP_REQUEST = 0x52444558 and 0xFFFF
  }
}
