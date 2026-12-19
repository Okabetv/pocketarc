package io.github.nelloascioneweb.retrodex.engine;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.zip.CRC32;

/**
 * Applies ROM hack patches in the formats used by GBA and DS hacks:
 * IPS, UPS and BPS (byuu/Near). xdelta (VCDIFF) patches are applied by
 * the native xdelta3 decoder instead.
 *
 * The ROM is never changed: the patched game is written to a new file.
 * UPS and BPS carry the CRC32 of the ROM they were made for, so a wrong ROM
 * (other region, other revision, already patched) is refused with a clear
 * reason instead of producing a game that crashes later.
 *
 * Plain Java with no Android classes, so it can be tested on a PC
 * (modules/retrodex-engine/test/RomPatchTest.java).
 */
public final class RomPatch {
  private RomPatch() {}

  public enum Format { IPS, UPS, BPS, VCDIFF }

  /** The patch was made for another ROM. */
  public static final class WrongRomException extends IOException {
    /** CRC32 the patch expects (-1 when the format has none). */
    public final long expectedCrc;
    public final long actualCrc;
    /** True when the ROM already is the patched game. */
    public final boolean alreadyPatched;

    WrongRomException(long expectedCrc, long actualCrc, boolean alreadyPatched) {
      super(alreadyPatched
          ? "The ROM is already patched"
          : String.format("Patch made for ROM CRC32 %08X, this ROM is %08X", expectedCrc, actualCrc));
      this.expectedCrc = expectedCrc;
      this.actualCrc = actualCrc;
      this.alreadyPatched = alreadyPatched;
    }
  }

  /** The patch file is damaged or not a patch. */
  public static final class BadPatchException extends IOException {
    BadPatchException(String message) { super(message); }
  }

  /** Recognises a patch from its first bytes; null when it is not one. */
  public static Format detect(byte[] head) {
    if (startsWith(head, "PATCH")) return Format.IPS;
    if (startsWith(head, "UPS1")) return Format.UPS;
    if (startsWith(head, "BPS1")) return Format.BPS;
    // VCDIFF magic: 'V'|0x80, 'C'|0x80, 'D'|0x80, version 0 (xdelta3 also writes 0x00).
    if (head.length >= 4 && (head[0] & 0xff) == 0xD6 && (head[1] & 0xff) == 0xC3 && (head[2] & 0xff) == 0xC4) {
      return Format.VCDIFF;
    }
    return null;
  }

  /** CRC32 the patch expects from the ROM (UPS/BPS), or -1. */
  public static long expectedSourceCrc(byte[] patch) {
    Format f = detect(patch);
    if ((f == Format.UPS || f == Format.BPS) && patch.length >= 12) {
      return readLe32(patch, patch.length - 12);
    }
    return -1;
  }

  /** CRC32 of a whole file. */
  public static long crc32(File file) throws IOException {
    try (RandomAccessFile raf = new RandomAccessFile(file, "r"); FileChannel ch = raf.getChannel()) {
      CRC32 crc = new CRC32();
      ByteBuffer buf = ByteBuffer.allocateDirect(1 << 20);
      while (ch.read(buf) > 0) {
        buf.flip();
        crc.update(buf);
        buf.clear();
      }
      return crc.getValue();
    }
  }

  /**
   * Applies an IPS, UPS or BPS patch to rom and writes the result to out.
   * The patch is read in memory (hack patches are a few MB at most); the
   * ROM and the result are memory-mapped, so DS ROMs of 256 MB work too.
   */
  public static void apply(File rom, byte[] patch, File out) throws IOException {
    Format f = detect(patch);
    if (f == null) throw new BadPatchException("Not an IPS, UPS or BPS patch");
    if (f == Format.VCDIFF) throw new BadPatchException("xdelta patches are applied natively");
    File tmp = new File(out.getPath() + ".part");
    tmp.delete();
    try (RandomAccessFile in = new RandomAccessFile(rom, "r");
         FileChannel src = in.getChannel()) {
      long romSize = src.size();
      if (romSize > Integer.MAX_VALUE) throw new IOException("ROM too large");
      MappedByteBuffer source = src.map(FileChannel.MapMode.READ_ONLY, 0, romSize);
      switch (f) {
        case IPS: applyIps(source, patch, tmp); break;
        case UPS: applyUps(source, patch, tmp); break;
        case BPS: applyBps(source, patch, tmp); break;
        default: throw new IllegalStateException();
      }
    } catch (IOException | RuntimeException e) {
      tmp.delete();
      throw e;
    }
    if (out.exists() && !out.delete()) throw new IOException("Cannot replace " + out);
    if (!tmp.renameTo(out)) throw new IOException("Cannot write " + out);
  }

  // ---------------------------------------------------------------- IPS

  private static void applyIps(ByteBuffer source, byte[] p, File outFile) throws IOException {
    int size = source.capacity();
    // First pass: final size (records may write past the end of the ROM).
    int pos = 5;
    long end = size;
    long truncate = -1;
    while (true) {
      if (pos + 3 > p.length) throw new BadPatchException("IPS: unexpected end");
      int offset = ((p[pos] & 0xff) << 16) | ((p[pos + 1] & 0xff) << 8) | (p[pos + 2] & 0xff);
      if (offset == 0x454F46 /* "EOF" */) {
        pos += 3;
        if (pos + 3 <= p.length) {
          truncate = ((p[pos] & 0xff) << 16) | ((p[pos + 1] & 0xff) << 8) | (p[pos + 2] & 0xff);
        }
        break;
      }
      if (pos + 5 > p.length) throw new BadPatchException("IPS: unexpected end");
      int len = ((p[pos + 3] & 0xff) << 8) | (p[pos + 4] & 0xff);
      pos += 5;
      if (len == 0) {
        if (pos + 3 > p.length) throw new BadPatchException("IPS: unexpected end");
        int rle = ((p[pos] & 0xff) << 8) | (p[pos + 1] & 0xff);
        pos += 3;
        end = Math.max(end, (long) offset + rle);
      } else {
        if (pos + len > p.length) throw new BadPatchException("IPS: unexpected end");
        pos += len;
        end = Math.max(end, (long) offset + len);
      }
    }
    long outSize = truncate >= 0 ? truncate : end;
    try (RandomAccessFile raf = new RandomAccessFile(outFile, "rw"); FileChannel ch = raf.getChannel()) {
      raf.setLength(outSize);
      MappedByteBuffer out = ch.map(FileChannel.MapMode.READ_WRITE, 0, outSize);
      ByteBuffer s = source.duplicate();
      s.limit((int) Math.min(size, outSize));
      out.put(s);
      pos = 5;
      while (true) {
        int offset = ((p[pos] & 0xff) << 16) | ((p[pos + 1] & 0xff) << 8) | (p[pos + 2] & 0xff);
        if (offset == 0x454F46) break;
        int len = ((p[pos + 3] & 0xff) << 8) | (p[pos + 4] & 0xff);
        pos += 5;
        if (len == 0) {
          int rle = ((p[pos] & 0xff) << 8) | (p[pos + 1] & 0xff);
          byte value = p[pos + 2];
          pos += 3;
          for (int i = 0; i < rle; i++) {
            if (offset + i < outSize) out.put(offset + i, value);
          }
        } else {
          for (int i = 0; i < len; i++) {
            if (offset + i < outSize) out.put(offset + i, p[pos + i]);
          }
          pos += len;
        }
      }
      out.force();
    }
  }

  // ---------------------------------------------------------------- UPS

  private static void applyUps(ByteBuffer source, byte[] p, File outFile) throws IOException {
    checkFooter(p);
    long[] cursor = {4};
    long sourceSize = readVarint(p, cursor);
    long targetSize = readVarint(p, cursor);
    long sourceCrc = readLe32(p, p.length - 12);
    long targetCrc = readLe32(p, p.length - 8);
    long actual = crc(source);
    if (source.capacity() != sourceSize || actual != sourceCrc) {
      // UPS can also be applied backwards; Retrodex only goes forwards.
      throw new WrongRomException(sourceCrc, actual, source.capacity() == targetSize && actual == targetCrc);
    }
    if (targetSize > Integer.MAX_VALUE) throw new BadPatchException("UPS: target too large");
    int tSize = (int) targetSize;
    int sSize = source.capacity();
    try (RandomAccessFile raf = new RandomAccessFile(outFile, "rw"); FileChannel ch = raf.getChannel()) {
      raf.setLength(tSize);
      MappedByteBuffer out = ch.map(FileChannel.MapMode.READ_WRITE, 0, tSize);
      ByteBuffer s = source.duplicate();
      s.limit(Math.min(sSize, tSize));
      out.put(s);
      int end = p.length - 12;
      long off = 0;
      int pos = (int) cursor[0];
      while (pos < end) {
        cursor[0] = pos;
        off += readVarint(p, cursor);
        pos = (int) cursor[0];
        while (true) {
          if (pos >= end) throw new BadPatchException("UPS: unexpected end");
          int x = p[pos++] & 0xff;
          if (off < tSize) {
            int sb = off < sSize ? source.get((int) off) & 0xff : 0;
            out.put((int) off, (byte) (sb ^ x));
          }
          off++;
          if (x == 0) break;
        }
      }
      out.force();
      out.rewind();
      long got = crc(out);
      if (got != targetCrc) throw new BadPatchException(String.format("UPS: result CRC32 %08X, expected %08X", got, targetCrc));
    }
  }

  // ---------------------------------------------------------------- BPS

  private static void applyBps(ByteBuffer source, byte[] p, File outFile) throws IOException {
    checkFooter(p);
    long[] cursor = {4};
    long sourceSize = readVarint(p, cursor);
    long targetSize = readVarint(p, cursor);
    long metadataSize = readVarint(p, cursor);
    cursor[0] += metadataSize;
    long sourceCrc = readLe32(p, p.length - 12);
    long targetCrc = readLe32(p, p.length - 8);
    long actual = crc(source);
    if (source.capacity() != sourceSize || actual != sourceCrc) {
      throw new WrongRomException(sourceCrc, actual, source.capacity() == targetSize && actual == targetCrc);
    }
    if (targetSize > Integer.MAX_VALUE) throw new BadPatchException("BPS: target too large");
    int tSize = (int) targetSize;
    int sSize = source.capacity();
    try (RandomAccessFile raf = new RandomAccessFile(outFile, "rw"); FileChannel ch = raf.getChannel()) {
      raf.setLength(tSize);
      MappedByteBuffer out = ch.map(FileChannel.MapMode.READ_WRITE, 0, tSize);
      int end = p.length - 12;
      int outOff = 0;
      long srcRel = 0;
      long tgtRel = 0;
      while (cursor[0] < end) {
        long action = readVarint(p, cursor);
        int cmd = (int) (action & 3);
        long length = (action >> 2) + 1;
        if (outOff + length > tSize) throw new BadPatchException("BPS: writes past the end");
        switch (cmd) {
          case 0: // SourceRead
            if (outOff + length > sSize) throw new BadPatchException("BPS: reads past the ROM");
            for (long i = 0; i < length; i++, outOff++) out.put(outOff, source.get(outOff));
            break;
          case 1: { // TargetRead
            int pos = (int) cursor[0];
            if (pos + length > end) throw new BadPatchException("BPS: unexpected end");
            for (long i = 0; i < length; i++, outOff++) out.put(outOff, p[pos + (int) i]);
            cursor[0] += length;
            break;
          }
          case 2: { // SourceCopy
            long d = readVarint(p, cursor);
            srcRel += ((d & 1) != 0 ? -1 : 1) * (d >> 1);
            if (srcRel < 0 || srcRel + length > sSize) throw new BadPatchException("BPS: bad source copy");
            for (long i = 0; i < length; i++, outOff++) out.put(outOff, source.get((int) srcRel++));
            break;
          }
          default: { // TargetCopy (may overlap the bytes it is writing)
            long d = readVarint(p, cursor);
            tgtRel += ((d & 1) != 0 ? -1 : 1) * (d >> 1);
            if (tgtRel < 0 || tgtRel >= outOff) throw new BadPatchException("BPS: bad target copy");
            for (long i = 0; i < length; i++, outOff++) out.put(outOff, out.get((int) tgtRel++));
            break;
          }
        }
      }
      if (outOff != tSize) throw new BadPatchException("BPS: result is " + outOff + " bytes, expected " + tSize);
      out.force();
      out.rewind();
      long got = crc(out);
      if (got != targetCrc) throw new BadPatchException(String.format("BPS: result CRC32 %08X, expected %08X", got, targetCrc));
    }
  }

  // ---------------------------------------------------------------- helpers

  private static void checkFooter(byte[] p) throws BadPatchException {
    if (p.length < 16) throw new BadPatchException("Patch too short");
    CRC32 crc = new CRC32();
    crc.update(p, 0, p.length - 4);
    if (crc.getValue() != readLe32(p, p.length - 4)) {
      throw new BadPatchException("The patch file is damaged (checksum)");
    }
  }

  /** byuu's variable-length number (UPS/BPS). */
  static long readVarint(byte[] p, long[] cursor) throws BadPatchException {
    long data = 0;
    long shift = 1;
    while (true) {
      if (cursor[0] >= p.length) throw new BadPatchException("Unexpected end of patch");
      int x = p[(int) cursor[0]++] & 0xff;
      data += (x & 0x7f) * shift;
      if ((x & 0x80) != 0) return data;
      shift <<= 7;
      data += shift;
      if (shift > (1L << 56)) throw new BadPatchException("Bad number in patch");
    }
  }

  static long readLe32(byte[] p, int at) {
    return (p[at] & 0xffL) | ((p[at + 1] & 0xffL) << 8) | ((p[at + 2] & 0xffL) << 16) | ((p[at + 3] & 0xffL) << 24);
  }

  private static long crc(ByteBuffer b) {
    CRC32 crc = new CRC32();
    ByteBuffer d = b.duplicate();
    d.clear();
    crc.update(d);
    return crc.getValue();
  }

  private static boolean startsWith(byte[] head, String magic) {
    if (head.length < magic.length()) return false;
    for (int i = 0; i < magic.length(); i++) {
      if (head[i] != (byte) magic.charAt(i)) return false;
    }
    return true;
  }
}
