package io.github.nelloascioneweb.retrodex.engine

import java.io.File

/**
 * xdelta3 (VCDIFF) ROM patches, decoded by librdxdelta.so (xdelta3 + liblzma,
 * built by .github/workflows/emulators.yml from emulators/xdelta). The ROM is
 * memory-mapped and the result written as it is decoded, so big DS patches
 * do not need the whole ROM in memory.
 */
object XDelta {
  class WrongRomException(message: String) : Exception(message)
  class BadPatchException(message: String) : Exception(message)

  private val loaded: Boolean by lazy {
    try {
      System.loadLibrary("rdxdelta")
      true
    } catch (e: UnsatisfiedLinkError) {
      false
    }
  }

  /** False in builds made before the library was added. */
  val available: Boolean get() = loaded

  /** Writes [out] = [rom] + [patch]. On failure [out] is deleted. */
  fun apply(rom: File, patch: File, out: File) {
    check(loaded) { "xdelta library missing" }
    val error = try {
      nativeApply(rom.absolutePath, patch.absolutePath, out.absolutePath)
    } catch (e: Throwable) {
      out.delete()
      throw e
    }
    if (error == null) return
    out.delete()
    val kind = error.substringBefore(':')
    val message = error.substringAfter(':')
    when (kind) {
      "source" -> throw WrongRomException(message)
      "patch" -> throw BadPatchException(message)
      else -> throw java.io.IOException(message)
    }
  }

  @JvmStatic
  private external fun nativeApply(rom: String, patch: String, out: String): String?
}
