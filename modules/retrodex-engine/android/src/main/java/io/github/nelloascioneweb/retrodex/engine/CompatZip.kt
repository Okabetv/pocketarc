package io.github.nelloascioneweb.retrodex.engine

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream
import java.io.Closeable
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Enumeration
import java.util.zip.ZipEntry
import org.apache.commons.compress.archivers.zip.ZipFile as CommonsZipFile

/*
 * Zip reading through Apache Commons Compress instead of java.util.zip, with
 * the same shape as the java.util.zip classes the import code uses. Android's
 * own reader only knows Stored and Deflate: zips made by Windows Explorer for
 * files over 2 GB (Deflate64) or by 7-Zip (BZip2, LZMA) failed with
 * "invalid compression method".
 */

/** Stream reader, like java.util.zip.ZipInputStream. */
internal class ZipInputStream(input: InputStream, charset: Charset) :
  FilterInputStream(ZipArchiveInputStream(input, charset.name(), true, true, true)) {
  private val zip get() = `in` as ZipArchiveInputStream

  /** The next entry, positioned so that read() returns its data. */
  val nextEntry: ZipArchiveEntry?
    get() = zip.nextZipEntry
}

/** Random-access reader, like java.util.zip.ZipFile. */
internal class ZipFile private constructor(private val zf: CommonsZipFile) : Closeable {
  constructor(file: File, charset: Charset) : this(CommonsZipFile(file, charset.name()))

  /** Reads through [channel], which it closes when closed. */
  constructor(channel: SeekableByteChannel, charset: Charset) :
    this(CommonsZipFile(channel, "picked file", charset.name(), true))

  fun entries(): Enumeration<ZipArchiveEntry> = zf.entries

  fun getInputStream(entry: ZipEntry): InputStream = zf.getInputStream(entry as ZipArchiveEntry)

  override fun close() = zf.close()
}

/**
 * The entry name read with [charset], strictly: Commons Compress puts "?" in
 * place of bytes that are not valid UTF-8, so a name from an old Windows zip
 * would come out wrong instead of failing. Here it throws
 * IllegalArgumentException, as java.util.zip did, and the callers retry with
 * the legacy code page.
 */
internal fun strictEntryName(entry: ZipEntry, charset: Charset): String {
  if (entry !is ZipArchiveEntry || charset != Charsets.UTF_8 || entry.generalPurposeBit.usesUTF8ForNames()) {
    return entry.name
  }
  val raw = entry.rawName ?: return entry.name
  return try {
    Charsets.UTF_8.newDecoder()
      .onMalformedInput(CodingErrorAction.REPORT)
      .onUnmappableCharacter(CodingErrorAction.REPORT)
      .decode(ByteBuffer.wrap(raw)).toString()
  } catch (e: CharacterCodingException) {
    throw IllegalArgumentException("Zip entry name is not UTF-8", e)
  }
}
