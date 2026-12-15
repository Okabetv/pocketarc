package io.github.nelloascioneweb.retrodex.engine

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.TreeMap
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Applies "adaptive" translation patches on the phone.
 *
 * Some translators ship a Windows installer (a .bat that runs a PowerShell
 * script) instead of files to copy. The installer reads the game the player
 * has, recognises its version by SHA-256, and either copies ready-made files
 * or adapts the translation to that version: it rewrites lines of
 * Scripts.rxdata, pairs the sentences of Data/messages.dat with the
 * translated ones, renames maps and recolours zones of the translated
 * pictures. This class does the same, reading the installer's data folder
 * ("dati": impronte.txt, regole_codice.txt, regole_mappe.txt,
 * versioni_verificate.txt, liste_spagnole.dat, file/, zone/).
 *
 * It keeps the installer's own backup folder and log, so a game patched on a
 * PC and a game patched here are handled the same way.
 */
class AdaptivePatch(
  private val game: File,
  private val data: File,
  private val resolve: (String) -> File,
  private val say: (String) -> Unit = {}
) {
  class Stop(val code: String, message: String) : Exception(message)

  class Result(
    val version: String?,
    val readyFiles: Boolean,
    val filesChanged: Int,
    val unknownSentences: Int,
    val notes: Int,
    val reportPath: String
  )

  // ---------- Ruby Marshal 4.8 (the subset RPG Maker data uses) ----------
  class UserDef(val name: ByteArray, val data: ByteArray)

  private class Reader(private val b: ByteArray) {
    var p = 2
    private val symbols = ArrayList<ByteArray>()
    private val objects = ArrayList<Any?>()
    /** Position of the '"' tag, start of the bytes, length. */
    val strings = ArrayList<IntArray>()

    init {
      if (b.size < 3 || b[0].toInt() != 4 || b[1].toInt() != 8) throw Stop("ERR_PATCH_DATA", "Unknown data format")
    }

    private fun int(): Int {
      val c = b[p++].toInt()
      if (c == 0) return 0
      if (c > 4) return c - 5
      if (c < -4) return c + 5
      val n = Math.abs(c)
      var v = 0L
      for (i in 0 until n) v = v or ((b[p++].toLong() and 0xFF) shl (8 * i))
      if (c < 0) v -= 1L shl (8 * n)
      return v.toInt()
    }

    private fun bytes(): ByteArray {
      val n = int()
      if (n < 0 || p + n > b.size) throw Stop("ERR_PATCH_DATA", "Damaged data")
      val r = b.copyOfRange(p, p + n)
      p += n
      return r
    }

    private fun symbol(): ByteArray {
      return when (b[p++].toInt().toChar()) {
        ':' -> bytes().also { symbols.add(it) }
        ';' -> symbols[int()]
        else -> throw Stop("ERR_PATCH_DATA", "Unexpected symbol")
      }
    }

    private fun pairs(symbolKeys: Boolean) {
      val n = int()
      for (i in 0 until n) {
        if (symbolKeys) symbol() else read()
        read()
      }
    }

    fun read(): Any? {
      val t = b[p++].toInt().toChar()
      when (t) {
        '0' -> return null
        'T' -> return true
        'F' -> return false
        'i' -> return int()
        ':', ';' -> { p--; return Symbol(symbol()) }
        '@' -> return objects[int()]
        '"' -> {
          val h = p - 1
          val q = p
          val n = int()
          val start = p
          p = q
          val s = bytes()
          objects.add(s)
          strings.add(intArrayOf(h, start, n))
          return s
        }
        '[' -> {
          val n = int()
          val l = ArrayList<Any?>(n)
          objects.add(l)
          for (i in 0 until n) l.add(read())
          return l
        }
        'u' -> {
          val name = symbol()
          val u = UserDef(name, bytes())
          objects.add(u)
          return u
        }
        'I' -> { val o = read(); pairs(true); return o }
        '{' -> { val o = Opaque(); objects.add(o); pairs(false); return o }
        '}' -> { val o = Opaque(); objects.add(o); pairs(false); read(); return o }
        'o', 'S' -> { val o = Opaque(); symbol(); objects.add(o); pairs(true); return o }
        'e', 'C' -> { symbol(); return read() }
        'U' -> { val o = Opaque(); symbol(); objects.add(o); read(); return o }
        'f', 'c', 'm', 'M' -> { val o = Opaque(bytes()); objects.add(o); return o }
        '/' -> { val o = Opaque(bytes()); p++; objects.add(o); return o }
        'l' -> { p++; val n = int(); p += 2 * n; val o = Opaque(); objects.add(o); return o }
      }
      throw Stop("ERR_PATCH_DATA", "Unknown data type: ${t.code}")
    }
  }

  private class Symbol(val name: ByteArray)
  /** An object this patch never changes (hash, object, float...). */
  private class Opaque(val raw: ByteArray? = null)

  private fun load(x: ByteArray): Any? {
    val r = Reader(x)
    val o = r.read()
    if (r.p != x.size) throw Stop("ERR_PATCH_DATA", "Extra data at the end of the file")
    return o
  }

  private object Writer {
    fun int(v: Int): ByteArray {
      if (v == 0) return byteArrayOf(0)
      if (v in 1..122) return byteArrayOf((v + 5).toByte())
      if (v in -123..-1) return byteArrayOf((v - 5).toByte())
      val r = ArrayList<Byte>()
      var x = v.toLong()
      var n = 0
      while (n < 4) {
        r.add((x and 255).toByte())
        x = x shr 8
        n++
        if (x == 0L || x == -1L) break
      }
      r.add(0, (if (v > 0) n else -n).toByte())
      return r.toByteArray()
    }

    fun dump(o: Any?): ByteArray {
      val m = ByteArrayOutputStream()
      val symbols = ArrayList<String>()
      m.write(4); m.write(8)
      fun w(x: ByteArray) = m.write(x, 0, x.size)
      fun put(o: Any?) {
        when (o) {
          null -> m.write('0'.code)
          is Boolean -> m.write(if (o) 'T'.code else 'F'.code)
          is Int -> { m.write('i'.code); w(int(o)) }
          is ByteArray -> { m.write('"'.code); w(int(o.size)); w(o) }
          is List<*> -> { m.write('['.code); w(int(o.size)); for (x in o) put(x) }
          is UserDef -> {
            m.write('u'.code)
            val n = String(o.name, Charsets.UTF_8)
            val i = symbols.indexOf(n)
            if (i < 0) { symbols.add(n); m.write(':'.code); w(int(o.name.size)); w(o.name) }
            else { m.write(';'.code); w(int(i)) }
            w(int(o.data.size)); w(o.data)
          }
          else -> throw Stop("ERR_PATCH_DATA", "Unexpected data while writing")
        }
      }
      put(o)
      return m.toByteArray()
    }
  }

  private fun dump(o: Any?): ByteArray = Writer.dump(o).also { load(it) }

  private object Zlib {
    fun open(x: ByteArray): ByteArray {
      val inf = Inflater(true)
      inf.setInput(x, 2, x.size - 2)
      val out = ByteArrayOutputStream(x.size * 4)
      val buf = ByteArray(64 * 1024)
      while (!inf.finished()) {
        val n = inf.inflate(buf)
        if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
        out.write(buf, 0, n)
      }
      inf.end()
      return out.toByteArray()
    }

    fun close(x: ByteArray): ByteArray {
      val out = ByteArrayOutputStream(x.size / 2 + 64)
      out.write(0x78); out.write(0x9C)
      val def = Deflater(Deflater.DEFAULT_COMPRESSION, true)
      def.setInput(x)
      def.finish()
      val buf = ByteArray(64 * 1024)
      while (!def.finished()) out.write(buf, 0, def.deflate(buf))
      def.end()
      var a = 1L
      var b = 0L
      for (c in x) { a = (a + (c.toInt() and 0xFF)) % 65521; b = (b + a) % 65521 }
      val s = (b shl 16) or a
      for (i in 3 downTo 0) out.write(((s shr (8 * i)) and 0xFF).toInt())
      return out.toByteArray()
    }
  }

  // ---------- PNG (decoded by hand: exact pixel values are compared) ----------
  private class Png(val w: Int, val h: Int, val px: IntArray) {
    companion object {
      private fun u(b: ByteArray, i: Int): Int =
        ((b[i].toInt() and 255) shl 24) or ((b[i + 1].toInt() and 255) shl 16) or ((b[i + 2].toInt() and 255) shl 8) or (b[i + 3].toInt() and 255)

      fun read(b: ByteArray): Png? {
        if (b.size < 33 || u(b, 0) != 0x89504E47.toInt()) return null
        var w = 0; var h = 0; var bit = 0; var type = 0
        var pal: ByteArray? = null
        var tr: ByteArray? = null
        val d = ByteArrayOutputStream()
        var i = 8
        while (i + 8 <= b.size) {
          val n = u(b, i)
          val t = String(b, i + 4, 4, Charsets.US_ASCII)
          val q = i + 8
          when (t) {
            "IHDR" -> {
              w = u(b, q); h = u(b, q + 4); bit = b[q + 8].toInt() and 255; type = b[q + 9].toInt() and 255
              if (b[q + 12].toInt() != 0 || bit == 16) return null
            }
            "PLTE" -> pal = b.copyOfRange(q, q + n)
            "tRNS" -> tr = b.copyOfRange(q, q + n)
            "IDAT" -> d.write(b, q, n)
          }
          if (t == "IEND") break
          i = q + n + 4
        }
        val x = Zlib.open(d.toByteArray())
        val ch = when (type) { 6 -> 4; 2 -> 3; 4 -> 2; else -> 1 }
        val bpp = Math.max(1, ch * bit / 8)
        val row = (w * ch * bit + 7) / 8
        var pr = ByteArray(row)
        var cu = ByteArray(row)
        val px = IntArray(w * h)
        var s = 0
        fun ub(a: ByteArray, k: Int) = a[k].toInt() and 255
        for (y in 0 until h) {
          val f = x[s++].toInt() and 255
          for (k in 0 until row) {
            val a = if (k >= bpp) ub(cu, k - bpp) else 0
            val bb = ub(pr, k)
            val c = if (k >= bpp) ub(pr, k - bpp) else 0
            var v = x[s++].toInt() and 255
            when (f) {
              1 -> v += a
              2 -> v += bb
              3 -> v += (a + bb) / 2
              4 -> {
                val e = a + bb - c
                val pa = Math.abs(e - a); val pb = Math.abs(e - bb); val pc = Math.abs(e - c)
                v += if (pa <= pb && pa <= pc) a else if (pb <= pc) bb else c
              }
            }
            cu[k] = v.toByte()
          }
          for (c in 0 until w) {
            var r: Int; var g: Int; var bl: Int; var al = 255
            if (bit == 8 && type != 3) {
              val o = c * ch
              r = ub(cu, o)
              if (ch >= 3) {
                g = ub(cu, o + 1); bl = ub(cu, o + 2)
                if (ch == 4) al = ub(cu, o + 3)
                else if (tr != null && r == ub(tr, 1) && g == ub(tr, 3) && bl == ub(tr, 5)) al = 0
              } else {
                g = r; bl = r
                if (ch == 2) al = ub(cu, o + 1)
                else if (tr != null && r == ub(tr, 1)) al = 0
              }
            } else {
              val v = if (bit == 8) ub(cu, c) else (ub(cu, c * bit / 8) shr (8 - bit - (c * bit % 8))) and ((1 shl bit) - 1)
              if (type == 3) {
                val p = pal ?: return null
                r = ub(p, v * 3); g = ub(p, v * 3 + 1); bl = ub(p, v * 3 + 2)
                if (tr != null && v < tr.size) al = ub(tr, v)
              } else {
                r = v * 255 / ((1 shl bit) - 1); g = r; bl = r
                if (tr != null && v == ub(tr, 1)) al = 0
              }
            }
            px[y * w + c] = (r shl 24) or (g shl 16) or (bl shl 8) or al
          }
          val tmp = pr; pr = cu; cu = tmp
        }
        return Png(w, h, px)
      }

      private val crcTable = IntArray(256).also { t ->
        for (i in 0 until 256) {
          var c = i
          for (k in 0 until 8) c = if (c and 1 != 0) (0xEDB88320.toInt() xor (c ushr 1)) else (c ushr 1)
          t[i] = c
        }
      }

      private fun crc(x: ByteArray, from: Int, n: Int): Int {
        var r = -1
        for (i in from until from + n) r = crcTable[(r xor x[i].toInt()) and 255] xor (r ushr 8)
        return r.inv()
      }

      private fun be(x: ByteArray, i: Int, v: Int) {
        x[i] = (v ushr 24).toByte(); x[i + 1] = (v ushr 16).toByte(); x[i + 2] = (v ushr 8).toByte(); x[i + 3] = v.toByte()
      }

      private fun chunk(o: ByteArrayOutputStream, t: String, d: ByteArray) {
        val x = ByteArray(d.size + 12)
        be(x, 0, d.size)
        t.toByteArray(Charsets.US_ASCII).copyInto(x, 4)
        d.copyInto(x, 8)
        be(x, d.size + 8, crc(x, 4, d.size + 4))
        o.write(x, 0, x.size)
      }
    }

    fun write(): ByteArray {
      val o = ByteArrayOutputStream()
      o.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 13, 10, 26, 10))
      val head = ByteArray(13)
      be(head, 0, w); be(head, 4, h); head[8] = 8; head[9] = 6
      chunk(o, "IHDR", head)
      val x = ByteArray(h * (w * 4 + 1))
      var s = 0
      for (y in 0 until h) {
        s++
        for (c in 0 until w) { be(x, s, px[y * w + c]); s += 4 }
      }
      chunk(o, "IDAT", Zlib.close(x))
      chunk(o, "IEND", ByteArray(0))
      return o.toByteArray()
    }
  }

  // ---------- sentence matching ----------
  companion object {
    const val BACKUP = "Originale spagnolo (non cancellare)"
    const val LOG = "registro.txt"
    const val REPORT = "Retrodex patch report.txt"

    /** True when the zip entry names look like an adaptive patch. */
    fun dataPrefix(names: List<String>): String? {
      val wanted = listOf("impronte.txt", "regole_codice.txt", "versioni_verificate.txt")
      val norm = names.map { it.replace('\\', '/') }
      val hit = norm.firstOrNull { it.lowercase().endsWith("dati/impronte.txt") } ?: return null
      val prefix = hit.substring(0, hit.length - "impronte.txt".length)
      val lower = norm.map { it.lowercase() }.toSet()
      return if (wanted.all { (prefix + it).lowercase() in lower }) prefix else null
    }

    private val CODE = Regex("""\\(?:[A-Za-z]+\[[^\]]*\]|[A-Za-z]|[^A-Za-z\s])|\{\d+[^}]*\}|<[^>]+>|#\{[^}]*\}""")

    private fun sha(x: ByteArray): String =
      MessageDigest.getInstance("SHA-256").digest(x).joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun flat(s: String): String {
      val o = StringBuilder()
      for (c in Normalizer.normalize(s, Normalizer.Form.NFD)) {
        if (Character.getType(c) == Character.NON_SPACING_MARK.toInt()) continue
        o.append(if (c.isLetterOrDigit()) c.lowercaseChar() else ' ')
      }
      return o.toString().replace(Regex(" +"), " ").trim()
    }

    private fun codes(s: String): String =
      CODE.findAll(s).map { it.value }.filter { it != "\\n" }.sorted().joinToString("|")

    private fun dist(a: String, b: String): Int {
      if (Math.abs(a.length - b.length) > 1) return 9
      var p = IntArray(b.length + 1) { it }
      var q = IntArray(b.length + 1)
      for (i in 1..a.length) {
        q[0] = i
        for (j in 1..b.length) q[j] = minOf(minOf(q[j - 1], p[j]) + 1, p[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        val t = p; p = q; q = t
      }
      return p[b.length]
    }

    /** The same sentence with one typo fixed. */
    private fun typo(a: String, b: String): Boolean {
      val x = a.split(' ')
      val y = b.split(' ')
      if (x.size != y.size || x.size < 4) return false
      var d = 0
      for (i in x.indices) if (x[i] != y[i]) {
        if (++d > Math.max(1, x.size / 12)) return false
        if (x[i].length < 4 || y[i].length < 4 || x[i].any { it.isDigit() } || y[i].any { it.isDigit() } || dist(x[i], y[i]) > 1) return false
      }
      return true
    }

    private fun clean(s: String) = CODE.replace(s, " ")
  }

  private class Index {
    val exact = HashMap<String, String>()
    private val flatMap = HashMap<String, Pair<String, String>>()
    private val words = HashMap<Int, MutableList<String>>()

    fun put(k: String, v: String) {
      if (exact.containsKey(k)) return
      exact[k] = v
      val f = flat(clean(k))
      if (f.length < 8 || flatMap.containsKey(f)) return
      flatMap[f] = Pair(codes(k), v)
      words.getOrPut(f.split(' ').size) { ArrayList() }.add(f)
    }

    fun find(k: String): String? {
      exact[k]?.let { return it }
      val f = flat(clean(k))
      if (f.length < 8) return null
      val c = codes(k)
      flatMap[f]?.let { return if (it.first == c) it.second else null }
      val list = words[f.split(' ').size] ?: return null
      for (x in list) {
        val e = flatMap[x]!!
        if (Math.abs(x.length - f.length) <= 4 && e.first == c && typo(x, f)) return e.second
      }
      return null
    }
  }

  // ---------- the installer ----------
  private val unknown = ArrayList<String>()
  private val notes = ArrayList<String>()
  private val log = TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER)
  private val changed = TreeMap<String, ByteArray>(String.CASE_INSENSITIVE_ORDER)
  private val sources = TreeMap<String, ByteArray?>(String.CASE_INSENSITIVE_ORDER)
  private val mapNames = HashMap<String, String>()

  private fun s(o: Any?): String = if (o is ByteArray) String(o, Charsets.UTF_8) else ""
  private fun b(s: String): ByteArray = s.toByteArray(Charsets.UTF_8)
  /** Paths come from the patch's lists: never let one leave its folder. */
  private fun safe(r: String): String {
    val parts = r.replace('\\', '/').split('/')
    if (r.startsWith("/") || parts.any { it == ".." } || r.contains(':')) throw Stop("ERR_PATCH_DATA", "Invalid path in the patch: $r")
    return r
  }
  private fun gamePath(r: String): File = resolve(safe(r))
  private fun backupPath(r: String): File = File(File(game, BACKUP), safe(r))
  private fun dataFile(r: String): File = File(data, safe(r))

  private fun lines(f: String): List<String> =
    dataFile(f).readText(Charsets.UTF_8).removePrefix("\uFEFF").lines().map { it.removeSuffix("\r") }.filter { it.isNotEmpty() }

  private fun unescape(s: String) = s.replace("<<n>>", "\n").replace("<<t>>", "\t")

  private fun readLog() {
    val p = File(File(game, BACKUP), LOG)
    if (p.isFile) for (l in p.readText(Charsets.UTF_8).removePrefix("\uFEFF").lines()) {
      val c = l.removeSuffix("\r").split('\t')
      if (c.size == 2) log[c[0]] = c[1]
    }
  }

  /**
   * The original file to start from: when the file in the game was written by
   * an earlier install of this patch, the kept original is used.
   */
  private fun source(r: String): ByteArray? {
    if (sources.containsKey(r)) return sources[r]
    val f = gamePath(r)
    if (!f.isFile) return null
    var x = f.readBytes()
    val h = log[r]
    if (h != null && h == sha(x) && backupPath(r).isFile) x = backupPath(r).readBytes()
    sources[r] = x
    return x
  }

  private fun isText(s: String) = s.trim().isNotEmpty() && s.any { it.isLetter() }

  @Suppress("UNCHECKED_CAST")
  private fun pairs(u: UserDef): Pair<MutableList<Any?>, MutableList<Any?>> {
    val l = load(u.data) as List<Any?>
    return Pair(l[0] as MutableList<Any?>, l[1] as MutableList<Any?>)
  }

  private class Counter { var total = 0; var ok = 0 }

  private fun merge(t: UserDef, r: UserDef?, index: Index, where: String, n: Counter): UserDef {
    val (k, v) = pairs(t)
    var rk: MutableList<Any?> = ArrayList()
    var rv: MutableList<Any?> = rk
    if (r != null) pairs(r).let { rk = it.first; rv = it.second }
    val ref = HashMap<String, Any?>()
    for (j in rk.indices) ref[s(rk[j])] = rv[j]
    val seen = HashSet<String>()
    for (j in k.indices) {
      val x = s(k[j])
      seen.add(x)
      val counts = isText(x)
      if (counts) n.total++
      if (ref.containsKey(x)) { v[j] = ref[x]; if (counts) n.ok++; continue }
      val z = index.find(x)
      if (z != null) { v[j] = b(z); if (counts) n.ok++ }
      else if (counts) unknown.add("$where\t$x")
    }
    for (j in rk.indices) if (!seen.contains(s(rk[j]))) { k.add(rk[j]); v.add(rv[j]) }
    return UserDef(t.name, dump(listOf(k, v)))
  }

  @Suppress("UNCHECKED_CAST")
  private fun messages(src: ByteArray) {
    say("messages")
    val t = load(src) as? MutableList<Any?>
    val it = load(dataFile("file/Data/messages.dat").readBytes()) as MutableList<Any?>
    val es = load(dataFile("liste_spagnole.dat").readBytes()) as MutableList<Any?>
    if (t == null || t.size != it.size || t[0] !is MutableList<*>) {
      throw Stop("ERR_PATCH_VERSION", "The texts of this game version have a different shape")
    }
    val tm = t[0] as MutableList<Any?>
    val im = it[0] as MutableList<Any?>
    val common = Index()
    for (i in im.size - 1 downTo 1) {
      val u = im[i] as? UserDef ?: continue
      val (k, v) = pairs(u)
      for (j in k.indices) common.put(s(k[j]), s(v[j]))
    }
    run {
      val (k, v) = pairs(im[0] as UserDef)
      for (j in k.indices) common.put(s(k[j]), s(v[j]))
    }
    val maps = Counter()
    for (i in 0 until Math.max(tm.size, im.size)) {
      if (i >= tm.size) tm.add(im[i])
      else if (tm[i] is UserDef) tm[i] = merge(tm[i] as UserDef, if (i < im.size) im[i] as? UserDef else null, common, "Map $i", maps)
      else if (tm[i] == null && i < im.size) tm[i] = im[i]
    }
    if (maps.total == 0 || maps.ok * 2 < maps.total) {
      throw Stop("ERR_PATCH_WRONG_GAME", "Only ${maps.ok} of ${maps.total} sentences recognised")
    }
    say("dialogues ${maps.ok}/${maps.total}")
    for (sec in 1 until t.size) {
      val tu = t[sec] as? UserDef ?: continue
      val iu = it[sec] as? UserDef ?: continue
      val x = Index()
      val (k, v) = pairs(iu)
      for (j in k.indices) x.put(s(k[j]), s(v[j]))
      t[sec] = merge(tu, iu, x, "Section $sec", Counter())
    }
    val head = mapOf(2 to 1, 3 to 1, 6 to 5, 8 to 7, 9 to 7, 11 to 10)
    val orig = load(src) as List<Any?> // names still in the original language
    for (sec in 1 until t.size) {
      val a = t[sec] as? MutableList<Any?> ?: continue
      val e = es.getOrNull(sec) as? List<Any?> ?: continue
      val bl = it[sec] as? List<Any?> ?: continue
      val where = HashMap<String, Int>()
      for (i in e.indices.reversed()) if (e[i] is ByteArray) where[s(e[i])] = i
      if (sec == 21) for (i in e.indices) if (e[i] is ByteArray) mapNames[s(e[i])] = s(bl.getOrNull(i))
      var ca: List<Any?>? = null
      var ce: List<Any?>? = null
      var cd: HashMap<String, Int>? = null
      head[sec]?.let { hs ->
        ca = orig.getOrNull(hs) as? List<Any?>
        ce = es.getOrNull(hs) as? List<Any?>
        cd = HashMap<String, Int>().also { m -> ce?.let { c -> for (i in c.indices.reversed()) if (c[i] is ByteArray) m[s(c[i])] = i } }
      }
      // name and text together: some items share the same name
      val pair = HashMap<String, Int>()
      ce?.let { c -> for (i in (Math.min(c.size, e.size) - 1) downTo 0) pair[s(c[i]) + "\u0000" + s(e[i])] = i }
      for (i in a.indices) {
        val x = s(a[i])
        if (a[i] !is ByteArray || x.trim().isEmpty()) continue
        var j = -1
        val caL = ca
        val ceL = ce
        if (caL != null && i < caL.size) {
          val name = s(caL[i])
          var c = -1
          val byPair = pair[name + "\u0000" + x]
          if (byPair != null) c = byPair
          else if (ceL != null && i < ceL.size && s(ceL[i]) == name) c = i
          else if (name != "") cd?.get(name)?.let { c = it }
          if (c >= 0 && c < e.size) {
            val y = s(e[c])
            if (y == x || sec <= 3 || x.replace(Regex("\\D+"), " ").trim() == y.replace(Regex("\\D+"), " ").trim()) j = c
          }
        } else if (caL == null && i < e.size && s(e[i]) == x) j = i
        if (j < 0) where[x]?.let { j = it }
        val tr = if (j >= 0) bl.getOrNull(j) else null
        if (tr is ByteArray) a[i] = tr
        else if (isText(x)) unknown.add("List $sec #$i\t$x")
      }
    }
    changed["Data/messages.dat"] = dump(t)
  }

  @Suppress("UNCHECKED_CAST")
  private fun scripts(src: ByteArray) {
    say("scripts")
    val l = load(src) as? List<Any?> ?: throw Stop("ERR_PATCH_VERSION", "Game code not recognised")
    val rules = LinkedHashMap<String, MutableList<Pair<String, String>>>()
    for (r in lines("regole_codice.txt")) {
      val c = r.split('\t')
      if (c.size < 3) continue
      rules.getOrPut(c[0]) { ArrayList() }.add(Pair(unescape(c[1].replace("<<tab>>", "\t")), unescape(c[2].replace("<<tab>>", "\t"))))
    }
    var loads = false
    val seen = HashSet<String>()
    val quoted10 = Regex("\"(?:[^\"\\\\]|\\\\.){10,}\"")
    val quoted4 = Regex("\"(?:[^\"\\\\]|\\\\.){4,}\"")
    for (o in l) {
      val sc = o as? MutableList<Any?> ?: continue
      if (sc.size < 3) continue
      val name = s(sc[1])
      val system = name == "PSystem_System"
      if (!rules.containsKey(name) && !system) continue
      seen.add(name)
      val c0 = String(Zlib.open(sc[2] as ByteArray), Charsets.UTF_8)
      val rows = c0.split('\n').toMutableList()
      if (system) {
        var i = 0
        while (i < rows.size) {
          if (rows[i].contains("pbLoadMessages(") && rows[i].contains("LANGUAGES[") && i + 1 < rows.size && rows[i + 1].trim() == "end") {
            val end = if (rows[i].endsWith("\r")) "\r" else ""
            rows.add(i + 1, "  else; pbLoadMessages(\"Data/messages.dat\")$end")
            loads = true
            i++
          }
          i++
        }
      }
      rules[name]?.forEach { (oldLine, newLine) ->
        var n = 0
        val a = oldLine.trim()
        for (i in rows.indices) {
          if (rows[i].trim() != a) continue
          val indent = rows[i].substring(0, rows[i].length - rows[i].trimStart().length)
          val end = if (rows[i].endsWith("\r")) "\r" else ""
          val parts = newLine.split('\n')
          rows[i] = parts.joinToString("\n") { p ->
            val x = p.trimEnd('\r')
            (if (parts.size == 1) indent + x.trim() else x) + end
          }
          n++
        }
        if (n == 0) {
          // the line changed: try with just the quoted sentence
          val ma = quoted10.find(a)
          val mb = quoted4.find(newLine)
          if (ma != null && mb != null && a.replace(ma.value, "") == newLine.trim().replace(mb.value, "")) {
            for (i in rows.indices) if (rows[i].contains(ma.value)) { rows[i] = rows[i].replace(ma.value, mb.value); n++ }
          }
        }
        if (n == 0) notes.add("Code, section $name: not found -> $a")
      }
      val c = rows.joinToString("\n")
      if (c != c0) sc[2] = Zlib.close(b(c))
    }
    for (n in rules.keys) if (n !in seen) notes.add("Code: missing section $n")
    if (!loads) throw Stop("ERR_PATCH_VERSION", "The place where the game loads translations was not found")
    changed["Data/Scripts.rxdata"] = dump(l)
  }

  private fun replaceStrings(x: ByteArray, f: (String) -> String): ByteArray? {
    val r = Reader(x)
    r.read()
    val o = ByteArrayOutputStream(x.size + 1024)
    var p = 0
    var any = false
    for (st in r.strings) {
      val a = String(x, st[1], st[2], Charsets.UTF_8)
      val bb = f(a)
      if (bb == a) continue
      any = true
      o.write(x, p, st[0] - p)
      val y = b(bb)
      o.write('"'.code)
      o.write(Writer.int(y.size))
      o.write(y)
      p = st[1] + st[2]
    }
    if (!any) return null
    o.write(x, p, x.size - p)
    return o.toByteArray().also { load(it) }
  }

  private fun maps() {
    say("maps")
    source("Data/MapInfos.rxdata")?.let { m ->
      replaceStrings(m) { a -> mapNames[a] ?: a }?.let { changed["Data/MapInfos.rxdata"] = it }
    }
    val rules = lines("regole_mappe.txt").map { it.split('\t') }.filter { it.size >= 3 }
    val dir = gamePath("Data")
    val files = dir.listFiles()?.filter { it.isFile && Regex("^Map\\d+\\.rxdata$", RegexOption.IGNORE_CASE).matches(it.name) }?.sortedBy { it.name } ?: return
    for (f in files) {
      val n = f.name
      val x = source("Data/$n") ?: continue
      val text = String(x, Charsets.UTF_8)
      val q = rules.filter { (it[0] == "*" || it[0].equals(n, ignoreCase = true)) && text.contains(it[1]) }
      if (q.isEmpty()) continue
      replaceStrings(x) { a -> var s = a; for (r in q) s = s.replace(r[1], r[2]); s }?.let { changed["Data/$n"] = it }
    }
  }

  private fun samePixel(a: Int, b: Int) = a == b || ((a and 255) == 0 && (b and 255) == 0)

  /** Each translated picture is split in zones: a zone changes only if it is identical to the known original. */
  private fun picture(r: String, x: ByteArray): ByteArray? {
    val p = Png.read(x)
    if (p == null) { notes.add("Picture in an unexpected format: $r"); return null }
    val buf = ByteBuffer.wrap(dataFile("zone/$r.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
    val w = buf.int
    buf.int // height
    val total = buf.int
    var done = 0
    for (z in 0 until total) {
      val n = buf.int
      val px = IntArray(n); val py = IntArray(n); val pa = IntArray(n); val pb = IntArray(n)
      var ok = p.w == w
      for (i in 0 until n) {
        px[i] = buf.short.toInt() and 0xFFFF
        py[i] = buf.short.toInt() and 0xFFFF
        pa[i] = buf.int
        pb[i] = buf.int
        if (ok && (py[i] >= p.h || px[i] >= p.w || !samePixel(p.px[py[i] * w + px[i]], pa[i]))) ok = false
      }
      if (ok) { done++; for (i in 0 until n) p.px[py[i] * w + px[i]] = pb[i] }
    }
    if (done < total) notes.add(
      if (done == 0) "Picture differs in this version, left as it is: $r"
      else "Picture differs in this version, translated in part ($done of $total zones): $r"
    )
    return if (done == 0) null else p.write()
  }

  fun install(): Result {
    readLog()
    val msg = source("Data/messages.dat")
    val scr = source("Data/Scripts.rxdata")
    if (msg == null || scr == null) throw Stop("ERR_PATCH_WRONG_GAME", "Game data missing")
    val prints = LinkedHashMap<String, Pair<String, Array<String>>>()
    for (l in lines("impronte.txt")) {
      val c = l.split('\t')
      if (c.size >= 3) prints[c[0].lowercase()] = Pair(c[0], arrayOf(c[1], c[2]))
    }
    fun print(r: String) = prints[r.lowercase()]?.second
    if (sha(scr) == print("Data/Scripts.rxdata")?.get(1) || sha(msg) == print("Data/messages.dat")?.get(1)) {
      throw Stop("ERR_PATCH_ALREADY", "This game is already translated")
    }
    var version: String? = null
    val dataEntries = prints.values.filter { it.first.startsWith("Data/") }
    val ready = dataEntries.all { val y = source(it.first); y != null && sha(y) == it.second[0] }
    if (ready) {
      say("ready")
      for (e in dataEntries) changed[e.first] = dataFile("file/" + e.first).readBytes()
    } else {
      for (l in lines("versioni_verificate.txt")) {
        val c = l.split('\t')
        if (c.size >= 3 && sha(scr) == c[1] && sha(msg) == c[2]) version = c[0]
      }
      scripts(scr)
      messages(msg)
      maps()
    }
    say("pictures")
    for ((r, h) in prints.values.filter { !it.first.startsWith("Data/") }) {
      val readyFile = dataFile("file/$r")
      if (h[0] == "-") {
        if (!gamePath(r).isFile || log.containsKey(r)) changed[r] = readyFile.readBytes()
        continue
      }
      val x = source(r)
      if (x == null) { notes.add("Picture missing in this version: $r"); continue }
      val hash = sha(x)
      if (hash == h[1]) continue
      if (hash == h[0]) { changed[r] = readyFile.readBytes(); continue }
      try { picture(r, x)?.let { changed[r] = it } } catch (e: Exception) { notes.add("Picture not readable: $r (${e.message})") }
    }
    say("writing")
    write()
    val report = File(game, REPORT)
    val lines = ArrayList<String>()
    lines.add("TRANSLATION PATCH REPORT")
    lines.add(when {
      ready -> "Ready-made files for this version."
      version != null -> "Version $version: the patch was verified on this version."
      else -> "Version never tested by the patch author: translation adapted."
    })
    lines.add("Files changed: ${changed.size}")
    lines.add("")
    lines.add("SENTENCES THE PATCH DOES NOT KNOW (left untranslated): ${unknown.size}")
    unknown.forEach { lines.add(it.replace("\r", "").replace("\n", "\\n")) }
    lines.add("")
    lines.add("OTHER NOTES: ${notes.size}")
    lines.addAll(notes)
    report.writeText(lines.joinToString("\n") + "\n", Charsets.UTF_8)
    return Result(version, ready, changed.size, unknown.size, notes.size, report.absolutePath)
  }

  /** 1) keep the originals; 2) log; 3) write. On failure everything is put back. */
  private fun write() {
    val before = TreeMap<String, ByteArray?>(String.CASE_INSENSITIVE_ORDER)
    for (r in changed.keys) {
      val f = gamePath(r)
      before[r] = if (f.isFile) f.readBytes() else null
      val s = sources[r]
      if (before[r] == null || s == null) continue
      val bp = backupPath(r)
      bp.parentFile?.mkdirs()
      bp.writeBytes(s)
      if (sha(bp.readBytes()) != sha(s)) throw Stop("ERR_PATCH_WRITE", "Cannot keep the original files (storage full?)")
    }
    // files translated by an earlier install that are no longer translated stay in the log
    val newLog = TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER)
    for ((r, h) in log) {
      if (!changed.containsKey(r) && backupPath(r).isFile && gamePath(r).isFile && sha(gamePath(r).readBytes()) == h) newLog[r] = h
    }
    for ((r, x) in changed) newLog[r] = sha(x)
    val logFile = File(File(game, BACKUP), LOG)
    logFile.parentFile?.mkdirs()
    val oldLog = if (logFile.isFile) logFile.readText(Charsets.UTF_8) else null
    try {
      logFile.writeText(newLog.entries.joinToString("") { "${it.key}\t${it.value}\r\n" }, Charsets.UTF_8)
      for ((r, x) in changed) {
        val f = gamePath(r)
        f.parentFile?.mkdirs()
        f.writeBytes(x)
        if (sha(f.readBytes()) != newLog[r]) throw IOException("Write failed: $r")
      }
    } catch (e: Exception) {
      for ((r, x) in before) try {
        val f = gamePath(r)
        if (x != null) f.writeBytes(x) else f.delete()
      } catch (_: Exception) {}
      try { if (oldLog != null) logFile.writeText(oldLog, Charsets.UTF_8) else logFile.delete() } catch (_: Exception) {}
      throw Stop("ERR_PATCH_WRITE", "Cannot write into the game folder: ${e.message}")
    }
  }
}
