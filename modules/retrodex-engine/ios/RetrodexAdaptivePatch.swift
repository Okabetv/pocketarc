import Compression
import CryptoKit
import Foundation

// Applies "adaptive" translation patches on iPhone: a line-by-line port of
// the Android AdaptivePatch.kt (see there for the full story). Some
// translators ship a Windows installer that recognises the player's game
// version and adapts the translation to it; this does the same from the
// installer's data folder ("dati": impronte.txt, regole_codice.txt,
// regole_mappe.txt, versioni_verificate.txt, liste_spagnole.dat, file/, zone/).
// It keeps the installer's backup folder and log, so a game patched on a PC
// and one patched here are handled the same way.
final class RetrodexAdaptivePatch {
  struct Stop: Error {
    let code: String
    let message: String
  }

  struct Result {
    let version: String?
    let readyFiles: Bool
    let filesChanged: Int
    let unknownSentences: Int
    let notes: Int
    let reportPath: String
  }

  static let backup = "Originale spagnolo (non cancellare)"
  static let logName = "registro.txt"
  static let reportName = "Retrodex patch report.txt"

  // MARK: - Ruby Marshal 4.8 (the subset RPG Maker data uses)

  final class MList {
    var items: [MV]
    init(_ items: [MV] = []) { self.items = items }
  }

  final class UserDef {
    let name: [UInt8]
    let data: [UInt8]
    init(_ name: [UInt8], _ data: [UInt8]) {
      self.name = name
      self.data = data
    }
  }

  /// A Marshal value. `opaque` = an object this patch never changes.
  enum MV {
    case null
    case bool(Bool)
    case int(Int)
    case str([UInt8])
    case list(MList)
    case user(UserDef)
    case symbol([UInt8])
    case opaque

    var bytes: [UInt8]? { if case .str(let b) = self { return b }; return nil }
    var list: MList? { if case .list(let l) = self { return l }; return nil }
    var user: UserDef? { if case .user(let u) = self { return u }; return nil }
    var isNull: Bool { if case .null = self { return true }; return false }
  }

  static func dataError(_ m: String) -> Stop { Stop(code: "ERR_PATCH_DATA", message: m) }

  final class Reader {
    private let b: [UInt8]
    var p = 2
    private var symbols: [[UInt8]] = []
    private var objects: [MV] = []
    /// Position of the '"' tag, start of the bytes, length.
    var strings: [(Int, Int, Int)] = []

    init(_ b: [UInt8]) throws {
      self.b = b
      if b.count < 3 || b[0] != 4 || b[1] != 8 { throw dataError("Unknown data format") }
    }

    private func byte() throws -> UInt8 {
      guard p < b.count else { throw dataError("Damaged data") }
      defer { p += 1 }
      return b[p]
    }

    private func int() throws -> Int {
      let c = Int(Int8(bitPattern: try byte()))
      if c == 0 { return 0 }
      if c > 4 { return c - 5 }
      if c < -4 { return c + 5 }
      let n = abs(c)
      var v: Int64 = 0
      for i in 0..<n { v |= Int64(try byte()) << (8 * Int64(i)) }
      if c < 0 { v -= Int64(1) << (8 * Int64(n)) }
      return Int(Int32(truncatingIfNeeded: v))
    }

    private func bytes() throws -> [UInt8] {
      let n = try int()
      if n < 0 || p + n > b.count { throw dataError("Damaged data") }
      let r = Array(b[p..<(p + n)])
      p += n
      return r
    }

    private func symbol() throws -> [UInt8] {
      switch try byte() {
      case UInt8(ascii: ":"):
        let s = try bytes()
        symbols.append(s)
        return s
      case UInt8(ascii: ";"):
        let i = try int()
        guard i >= 0 && i < symbols.count else { throw dataError("Damaged data") }
        return symbols[i]
      default:
        throw dataError("Unexpected symbol")
      }
    }

    private func pairs(_ symbolKeys: Bool) throws {
      let n = try int()
      for _ in 0..<max(0, n) {
        if symbolKeys { _ = try symbol() } else { _ = try read() }
        _ = try read()
      }
    }

    func read() throws -> MV {
      let t = try byte()
      switch t {
      case UInt8(ascii: "0"): return .null
      case UInt8(ascii: "T"): return .bool(true)
      case UInt8(ascii: "F"): return .bool(false)
      case UInt8(ascii: "i"): return .int(try int())
      case UInt8(ascii: ":"), UInt8(ascii: ";"):
        p -= 1
        return .symbol(try symbol())
      case UInt8(ascii: "@"):
        let i = try int()
        guard i >= 0 && i < objects.count else { throw dataError("Damaged data") }
        return objects[i]
      case UInt8(ascii: "\""):
        let h = p - 1
        let q = p
        let n = try int()
        let start = p
        p = q
        let s = try bytes()
        objects.append(.str(s))
        strings.append((h, start, n))
        return .str(s)
      case UInt8(ascii: "["):
        let n = try int()
        let l = MList()
        l.items.reserveCapacity(max(0, n))
        objects.append(.list(l))
        for _ in 0..<max(0, n) { l.items.append(try read()) }
        return .list(l)
      case UInt8(ascii: "u"):
        let name = try symbol()
        let u = UserDef(name, try bytes())
        objects.append(.user(u))
        return .user(u)
      case UInt8(ascii: "I"):
        let o = try read()
        try pairs(true)
        return o
      case UInt8(ascii: "{"):
        objects.append(.opaque)
        try pairs(false)
        return .opaque
      case UInt8(ascii: "}"):
        objects.append(.opaque)
        try pairs(false)
        _ = try read()
        return .opaque
      case UInt8(ascii: "o"), UInt8(ascii: "S"):
        _ = try symbol()
        objects.append(.opaque)
        try pairs(true)
        return .opaque
      case UInt8(ascii: "e"), UInt8(ascii: "C"):
        _ = try symbol()
        return try read()
      case UInt8(ascii: "U"):
        _ = try symbol()
        objects.append(.opaque)
        _ = try read()
        return .opaque
      case UInt8(ascii: "f"), UInt8(ascii: "c"), UInt8(ascii: "m"), UInt8(ascii: "M"):
        _ = try bytes()
        objects.append(.opaque)
        return .opaque
      case UInt8(ascii: "/"):
        _ = try bytes()
        p += 1
        objects.append(.opaque)
        return .opaque
      case UInt8(ascii: "l"):
        p += 1
        let n = try int()
        p += 2 * n
        objects.append(.opaque)
        return .opaque
      default:
        throw dataError("Unknown data type: \(t)")
      }
    }
  }

  static func load(_ x: [UInt8]) throws -> MV {
    let r = try Reader(x)
    let o = try r.read()
    if r.p != x.count { throw dataError("Extra data at the end of the file") }
    return o
  }

  enum Writer {
    static func int(_ v: Int) -> [UInt8] {
      if v == 0 { return [0] }
      if (1...122).contains(v) { return [UInt8(v + 5)] }
      if (-123 ... -1).contains(v) { return [UInt8(bitPattern: Int8(v - 5))] }
      var r: [UInt8] = []
      var x = Int64(v)
      var n = 0
      while n < 4 {
        r.append(UInt8(truncatingIfNeeded: x & 255))
        x >>= 8
        n += 1
        if x == 0 || x == -1 { break }
      }
      r.insert(UInt8(bitPattern: Int8(v > 0 ? n : -n)), at: 0)
      return r
    }

    static func dump(_ o: MV) throws -> [UInt8] {
      var m: [UInt8] = [4, 8]
      var symbols: [[UInt8]] = []
      func put(_ o: MV) throws {
        switch o {
        case .null: m.append(UInt8(ascii: "0"))
        case .bool(let v): m.append(UInt8(ascii: v ? "T" : "F"))
        case .int(let v):
          m.append(UInt8(ascii: "i"))
          m += int(v)
        case .str(let s):
          m.append(UInt8(ascii: "\""))
          m += int(s.count)
          m += s
        case .list(let l):
          m.append(UInt8(ascii: "["))
          m += int(l.items.count)
          for x in l.items { try put(x) }
        case .user(let u):
          m.append(UInt8(ascii: "u"))
          if let i = symbols.firstIndex(of: u.name) {
            m.append(UInt8(ascii: ";"))
            m += int(i)
          } else {
            symbols.append(u.name)
            m.append(UInt8(ascii: ":"))
            m += int(u.name.count)
            m += u.name
          }
          m += int(u.data.count)
          m += u.data
        default:
          throw dataError("Unexpected data while writing")
        }
      }
      try put(o)
      return m
    }
  }

  /// Written data is read back once, to be sure it is valid.
  static func dump(_ o: MV) throws -> [UInt8] {
    let x = try Writer.dump(o)
    _ = try load(x)
    return x
  }

  // MARK: - zlib (Compression's ZLIB is raw deflate: header and checksum by hand)

  enum Zlib {
    static func run(_ input: ArraySlice<UInt8>, _ op: compression_stream_operation) throws -> [UInt8] {
      let stream = UnsafeMutablePointer<compression_stream>.allocate(capacity: 1)
      defer { stream.deallocate() }
      guard compression_stream_init(stream, op, COMPRESSION_ZLIB) == COMPRESSION_STATUS_OK else {
        throw dataError("zlib unavailable")
      }
      defer { compression_stream_destroy(stream) }
      let size = 64 * 1024
      let buffer = UnsafeMutablePointer<UInt8>.allocate(capacity: size)
      defer { buffer.deallocate() }
      var out: [UInt8] = []
      out.reserveCapacity(op == COMPRESSION_STREAM_DECODE ? input.count * 4 : input.count / 2 + 64)
      try input.withUnsafeBufferPointer { src in
        stream.pointee.src_ptr = src.baseAddress ?? UnsafePointer(buffer)
        stream.pointee.src_size = src.count
        while true {
          stream.pointee.dst_ptr = buffer
          stream.pointee.dst_size = size
          let status = compression_stream_process(stream, Int32(COMPRESSION_STREAM_FINALIZE.rawValue))
          let produced = size - stream.pointee.dst_size
          if produced > 0 { out.append(contentsOf: UnsafeBufferPointer(start: buffer, count: produced)) }
          if status == COMPRESSION_STATUS_END { break }
          if status == COMPRESSION_STATUS_ERROR { throw dataError("Damaged compressed data") }
          // Nothing left to read and nothing produced: the input ended early.
          if produced == 0 && stream.pointee.src_size == 0 { break }
        }
      }
      return out
    }

    static func open(_ x: [UInt8]) throws -> [UInt8] {
      guard x.count > 2 else { return [] }
      return try run(x[2...], COMPRESSION_STREAM_DECODE)
    }

    static func close(_ x: [UInt8]) throws -> [UInt8] {
      var out: [UInt8] = [0x78, 0x9C]
      out += try run(x[...], COMPRESSION_STREAM_ENCODE)
      var a: UInt32 = 1
      var b: UInt32 = 0
      for c in x {
        a = (a + UInt32(c)) % 65521
        b = (b + a) % 65521
      }
      let s = (b << 16) | a
      for i in stride(from: 3, through: 0, by: -1) { out.append(UInt8((s >> (8 * UInt32(i))) & 0xFF)) }
      return out
    }
  }

  // MARK: - PNG (decoded by hand: exact pixel values are compared)

  final class Png {
    let w: Int
    let h: Int
    var px: [UInt32]

    init(w: Int, h: Int, px: [UInt32]) {
      self.w = w
      self.h = h
      self.px = px
    }

    private static func u(_ b: [UInt8], _ i: Int) -> Int {
      (Int(b[i]) << 24) | (Int(b[i + 1]) << 16) | (Int(b[i + 2]) << 8) | Int(b[i + 3])
    }

    static func read(_ b: [UInt8]) throws -> Png? {
      if b.count < 33 || u(b, 0) != 0x89504E47 { return nil }
      var w = 0, h = 0, bit = 0, type = 0
      var pal: [UInt8]? = nil
      var tr: [UInt8]? = nil
      var d: [UInt8] = []
      var i = 8
      while i + 8 <= b.count {
        let n = u(b, i)
        let t = String(decoding: b[(i + 4)..<(i + 8)], as: UTF8.self)
        let q = i + 8
        guard q + n <= b.count else { break }
        switch t {
        case "IHDR":
          w = u(b, q); h = u(b, q + 4); bit = Int(b[q + 8]); type = Int(b[q + 9])
          if b[q + 12] != 0 || bit == 16 { return nil }
        case "PLTE": pal = Array(b[q..<(q + n)])
        case "tRNS": tr = Array(b[q..<(q + n)])
        case "IDAT": d += b[q..<(q + n)]
        default: break
        }
        if t == "IEND" { break }
        i = q + n + 4
      }
      let x = try Zlib.open(d)
      let ch: Int
      switch type { case 6: ch = 4; case 2: ch = 3; case 4: ch = 2; default: ch = 1 }
      let bpp = max(1, ch * bit / 8)
      let row = (w * ch * bit + 7) / 8
      guard x.count >= h * (row + 1) else { throw dataError("Damaged picture") }
      var pr = [UInt8](repeating: 0, count: row)
      var cu = [UInt8](repeating: 0, count: row)
      var px = [UInt32](repeating: 0, count: w * h)
      var s = 0
      for y in 0..<h {
        let f = Int(x[s]); s += 1
        for k in 0..<row {
          let a = k >= bpp ? Int(cu[k - bpp]) : 0
          let bb = Int(pr[k])
          let c = k >= bpp ? Int(pr[k - bpp]) : 0
          var v = Int(x[s]); s += 1
          switch f {
          case 1: v += a
          case 2: v += bb
          case 3: v += (a + bb) / 2
          case 4:
            let e = a + bb - c
            let pa = abs(e - a), pb = abs(e - bb), pc = abs(e - c)
            v += (pa <= pb && pa <= pc) ? a : (pb <= pc ? bb : c)
          default: break
          }
          cu[k] = UInt8(truncatingIfNeeded: v)
        }
        for c in 0..<w {
          var r: Int, g: Int, bl: Int, al = 255
          if bit == 8 && type != 3 {
            let o = c * ch
            r = Int(cu[o])
            if ch >= 3 {
              g = Int(cu[o + 1]); bl = Int(cu[o + 2])
              if ch == 4 { al = Int(cu[o + 3]) }
              else if let tr, tr.count >= 6, r == Int(tr[1]) && g == Int(tr[3]) && bl == Int(tr[5]) { al = 0 }
            } else {
              g = r; bl = r
              if ch == 2 { al = Int(cu[o + 1]) }
              else if let tr, tr.count >= 2, r == Int(tr[1]) { al = 0 }
            }
          } else {
            let v = bit == 8 ? Int(cu[c]) : (Int(cu[c * bit / 8]) >> (8 - bit - (c * bit % 8))) & ((1 << bit) - 1)
            if type == 3 {
              guard let p = pal, v * 3 + 2 < p.count else { return nil }
              r = Int(p[v * 3]); g = Int(p[v * 3 + 1]); bl = Int(p[v * 3 + 2])
              if let tr, v < tr.count { al = Int(tr[v]) }
            } else {
              r = v * 255 / ((1 << bit) - 1); g = r; bl = r
              if let tr, tr.count >= 2, v == Int(tr[1]) { al = 0 }
            }
          }
          px[y * w + c] = (UInt32(r) << 24) | (UInt32(g) << 16) | (UInt32(bl) << 8) | UInt32(al)
        }
        swap(&pr, &cu)
      }
      return Png(w: w, h: h, px: px)
    }

    private static let crcTable: [UInt32] = (0..<256).map { i -> UInt32 in
      var c = UInt32(i)
      for _ in 0..<8 { c = (c & 1) != 0 ? (0xEDB88320 ^ (c >> 1)) : (c >> 1) }
      return c
    }

    private static func crc(_ x: [UInt8]) -> UInt32 {
      var r: UInt32 = 0xFFFFFFFF
      for v in x { r = crcTable[Int((r ^ UInt32(v)) & 255)] ^ (r >> 8) }
      return ~r
    }

    private static func be(_ v: UInt32) -> [UInt8] {
      [UInt8(v >> 24 & 255), UInt8(v >> 16 & 255), UInt8(v >> 8 & 255), UInt8(v & 255)]
    }

    private static func chunk(_ o: inout [UInt8], _ t: String, _ d: [UInt8]) {
      o += be(UInt32(d.count))
      let body = Array(t.utf8) + d
      o += body
      o += be(crc(body))
    }

    func write() throws -> [UInt8] {
      var o: [UInt8] = [0x89, 0x50, 0x4E, 0x47, 13, 10, 26, 10]
      var head = Png.be(UInt32(w)) + Png.be(UInt32(h))
      head += [8, 6, 0, 0, 0]
      Png.chunk(&o, "IHDR", head)
      var x = [UInt8]()
      x.reserveCapacity(h * (w * 4 + 1))
      for y in 0..<h {
        x.append(0)
        for c in 0..<w { x += Png.be(px[y * w + c]) }
      }
      Png.chunk(&o, "IDAT", try Zlib.close(x))
      Png.chunk(&o, "IEND", [])
      return o
    }
  }

  // MARK: - Sentence matching

  static let codeRegex = try! NSRegularExpression(
    pattern: #"\\(?:[A-Za-z]+\[[^\]]*\]|[A-Za-z]|[^A-Za-z\s])|\{\d+[^}]*\}|<[^>]+>|#\{[^}]*\}"#)

  static func matches(_ re: NSRegularExpression, _ s: String) -> [String] {
    let ns = s as NSString
    return re.matches(in: s, range: NSRange(location: 0, length: ns.length)).map { ns.substring(with: $0.range) }
  }

  static func sha(_ x: [UInt8]) -> String {
    SHA256.hash(data: x).map { String(format: "%02x", $0) }.joined()
  }

  static func isLetter(_ c: Unicode.Scalar) -> Bool {
    switch c.properties.generalCategory {
    case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter: return true
    default: return false
    }
  }

  static func isDigit(_ c: Unicode.Scalar) -> Bool { c.properties.generalCategory == .decimalNumber }

  static func flat(_ s: String) -> String {
    var o = ""
    for c in s.decomposedStringWithCanonicalMapping.unicodeScalars {
      if c.properties.generalCategory == .nonspacingMark { continue }
      if isLetter(c) || isDigit(c) { o += String(c).lowercased() } else { o += " " }
    }
    return o.split(separator: " ", omittingEmptySubsequences: true).joined(separator: " ")
  }

  static func codes(_ s: String) -> String {
    matches(codeRegex, s).filter { $0 != "\\n" }.sorted { Array($0.utf16).lexicographicallyPrecedes(Array($1.utf16)) }.joined(separator: "|")
  }

  static func clean(_ s: String) -> String {
    let ns = s as NSString
    return codeRegex.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: " ")
  }

  static func dist(_ a: String, _ b: String) -> Int {
    let x = Array(a.utf16), y = Array(b.utf16)
    if abs(x.count - y.count) > 1 { return 9 }
    var p = Array(0...y.count)
    var q = [Int](repeating: 0, count: y.count + 1)
    if x.isEmpty { return y.count }
    for i in 1...x.count {
      q[0] = i
      if !y.isEmpty {
        for j in 1...y.count { q[j] = min(min(q[j - 1], p[j]) + 1, p[j - 1] + (x[i - 1] == y[j - 1] ? 0 : 1)) }
      }
      swap(&p, &q)
    }
    return p[y.count]
  }

  /// The same sentence with one typo fixed.
  static func typo(_ a: String, _ b: String) -> Bool {
    let x = a.components(separatedBy: " ")
    let y = b.components(separatedBy: " ")
    if x.count != y.count || x.count < 4 { return false }
    var d = 0
    for i in x.indices where x[i] != y[i] {
      d += 1
      if d > max(1, x.count / 12) { return false }
      let hasDigit = { (s: String) in s.unicodeScalars.contains { isDigit($0) } }
      if x[i].utf16.count < 4 || y[i].utf16.count < 4 || hasDigit(x[i]) || hasDigit(y[i]) || dist(x[i], y[i]) > 1 { return false }
    }
    return true
  }

  final class Index {
    var exact: [String: String] = [:]
    private var flatMap: [String: (String, String)] = [:]
    private var words: [Int: [String]] = [:]

    func put(_ k: String, _ v: String) {
      if exact[k] != nil { return }
      exact[k] = v
      let f = RetrodexAdaptivePatch.flat(RetrodexAdaptivePatch.clean(k))
      if f.utf16.count < 8 || flatMap[f] != nil { return }
      flatMap[f] = (RetrodexAdaptivePatch.codes(k), v)
      words[f.components(separatedBy: " ").count, default: []].append(f)
    }

    func find(_ k: String) -> String? {
      if let e = exact[k] { return e }
      let f = RetrodexAdaptivePatch.flat(RetrodexAdaptivePatch.clean(k))
      if f.utf16.count < 8 { return nil }
      let c = RetrodexAdaptivePatch.codes(k)
      if let e = flatMap[f] { return e.0 == c ? e.1 : nil }
      guard let list = words[f.components(separatedBy: " ").count] else { return nil }
      for x in list {
        let e = flatMap[x]!
        if abs(x.utf16.count - f.utf16.count) <= 4 && e.0 == c && RetrodexAdaptivePatch.typo(x, f) { return e.1 }
      }
      return nil
    }
  }

  /// Maps with case-insensitive keys (like Java's TreeMap with CASE_INSENSITIVE_ORDER).
  struct CIMap<V> {
    private var d: [String: (key: String, value: V)] = [:]
    subscript(k: String) -> V? {
      get { d[k.lowercased()]?.value }
      set {
        if let v = newValue { d[k.lowercased()] = (d[k.lowercased()]?.key ?? k, v) } else { d.removeValue(forKey: k.lowercased()) }
      }
    }
    func has(_ k: String) -> Bool { d[k.lowercased()] != nil }
    var count: Int { d.count }
    /// Entries sorted by key, ignoring case.
    var entries: [(key: String, value: V)] { d.sorted { $0.key < $1.key }.map { $0.value } }
  }

  // MARK: - The installer

  private let game: URL
  private let data: URL
  private let resolve: (String) -> URL
  private let say: (String) -> Void

  private var unknown: [String] = []
  private var notes: [String] = []
  private var log = CIMap<String>()
  private var changed = CIMap<[UInt8]>()
  private var sources = CIMap<[UInt8]?>()
  private var mapNames: [String: String] = [:]

  init(game: URL, data: URL, resolve: @escaping (String) -> URL, say: @escaping (String) -> Void = { _ in }) {
    self.game = game
    self.data = data
    self.resolve = resolve
    self.say = say
  }

  private func s(_ o: MV?) -> String {
    if let b = o?.bytes { return String(decoding: b, as: UTF8.self) }
    return ""
  }

  private func b(_ s: String) -> [UInt8] { Array(s.utf8) }

  /// Paths come from the patch's lists: never let one leave its folder.
  private func safe(_ r: String) throws -> String {
    let parts = r.replacingOccurrences(of: "\\", with: "/").components(separatedBy: "/")
    if r.hasPrefix("/") || parts.contains("..") || r.contains(":") {
      throw Stop(code: "ERR_PATCH_DATA", message: "Invalid path in the patch: \(r)")
    }
    return r
  }

  private func gamePath(_ r: String) throws -> URL { resolve(try safe(r)) }
  private func backupPath(_ r: String) throws -> URL {
    game.appendingPathComponent(Self.backup, isDirectory: true).appendingPathComponent(try safe(r))
  }
  private func dataFile(_ r: String) throws -> URL { data.appendingPathComponent(try safe(r)) }

  private func isFile(_ u: URL) -> Bool {
    var dir: ObjCBool = false
    return FileManager.default.fileExists(atPath: u.path, isDirectory: &dir) && !dir.boolValue
  }

  private func readBytes(_ u: URL) throws -> [UInt8] {
    do { return [UInt8](try Data(contentsOf: u)) } catch {
      throw Stop(code: "ERR_PATCH_DATA", message: "Cannot read \(u.lastPathComponent)")
    }
  }

  private func readText(_ u: URL) throws -> String {
    var t = String(decoding: try readBytes(u), as: UTF8.self)
    if t.hasPrefix("\u{FEFF}") { t.removeFirst() }
    return t
  }

  /// Non-empty lines of a data file (any line ending).
  private func lines(_ f: String) throws -> [String] {
    try readText(try dataFile(f))
      .replacingOccurrences(of: "\r\n", with: "\n")
      .replacingOccurrences(of: "\r", with: "\n")
      .components(separatedBy: "\n")
      .filter { !$0.isEmpty }
  }

  private func unescape(_ s: String) -> String {
    s.replacingOccurrences(of: "<<n>>", with: "\n").replacingOccurrences(of: "<<t>>", with: "\t")
  }

  private func readLog() throws {
    let p = game.appendingPathComponent(Self.backup, isDirectory: true).appendingPathComponent(Self.logName)
    guard isFile(p) else { return }
    for l in try readText(p).components(separatedBy: "\n") {
      var line = l
      if line.hasSuffix("\r") { line.removeLast() }
      let c = line.components(separatedBy: "\t")
      if c.count == 2 { log[c[0]] = c[1] }
    }
  }

  /// The original file to start from: when the file in the game was written by
  /// an earlier install of this patch, the kept original is used.
  private func source(_ r: String) throws -> [UInt8]? {
    if sources.has(r) { return sources[r] ?? nil }
    let f = try gamePath(r)
    guard isFile(f) else { return nil }
    var x = try readBytes(f)
    let bp = try backupPath(r)
    if let h = log[r], h == Self.sha(x), isFile(bp) { x = try readBytes(bp) }
    sources[r] = x
    return x
  }

  private func isText(_ s: String) -> Bool {
    !s.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && s.unicodeScalars.contains { Self.isLetter($0) }
  }

  private func pairs(_ u: UserDef) throws -> (MList, MList) {
    guard let l = try Self.load(u.data).list, l.items.count >= 2,
          let k = l.items[0].list, let v = l.items[1].list else { throw Self.dataError("Unexpected text table") }
    return (k, v)
  }

  private final class Counter {
    var total = 0
    var ok = 0
  }

  private func merge(_ t: UserDef, _ r: UserDef?, _ index: Index, _ where_: String, _ n: Counter) throws -> UserDef {
    let (k, v) = try pairs(t)
    var rk = MList(), rv = rk
    if let r { (rk, rv) = try pairs(r) }
    var ref: [String: MV] = [:]
    for j in rk.items.indices where j < rv.items.count { ref[s(rk.items[j])] = rv.items[j] }
    var seen = Set<String>()
    for j in k.items.indices {
      let x = s(k.items[j])
      seen.insert(x)
      let counts = isText(x)
      if counts { n.total += 1 }
      if let y = ref[x] {
        if j < v.items.count { v.items[j] = y }
        if counts { n.ok += 1 }
        continue
      }
      if let z = index.find(x) {
        if j < v.items.count { v.items[j] = .str(b(z)) }
        if counts { n.ok += 1 }
      } else if counts {
        unknown.append("\(where_)\t\(x)")
      }
    }
    for j in rk.items.indices where !seen.contains(s(rk.items[j])) && j < rv.items.count {
      k.items.append(rk.items[j])
      v.items.append(rv.items[j])
    }
    return UserDef(t.name, try Self.dump(.list(MList([.list(k), .list(v)]))))
  }

  private func messages(_ src: [UInt8]) throws {
    say("messages")
    let tl = try Self.load(src).list
    guard let it = try Self.load(try readBytes(try dataFile("file/Data/messages.dat"))).list,
          let es = try Self.load(try readBytes(try dataFile("liste_spagnole.dat"))).list else {
      throw Self.dataError("Unexpected patch texts")
    }
    guard let t = tl, t.items.count == it.items.count, let tm = t.items.first?.list, let im = it.items.first?.list else {
      throw Stop(code: "ERR_PATCH_VERSION", message: "The texts of this game version have a different shape")
    }
    let common = Index()
    for i in stride(from: im.items.count - 1, through: 1, by: -1) {
      guard let u = im.items[i].user else { continue }
      let (k, v) = try pairs(u)
      for j in k.items.indices where j < v.items.count { common.put(s(k.items[j]), s(v.items[j])) }
    }
    if let u0 = im.items.first?.user {
      let (k, v) = try pairs(u0)
      for j in k.items.indices where j < v.items.count { common.put(s(k.items[j]), s(v.items[j])) }
    }
    let maps = Counter()
    for i in 0..<max(tm.items.count, im.items.count) {
      if i >= tm.items.count { tm.items.append(im.items[i]) }
      else if let u = tm.items[i].user {
        tm.items[i] = .user(try merge(u, i < im.items.count ? im.items[i].user : nil, common, "Map \(i)", maps))
      } else if tm.items[i].isNull && i < im.items.count { tm.items[i] = im.items[i] }
    }
    if maps.total == 0 || maps.ok * 2 < maps.total {
      throw Stop(code: "ERR_PATCH_WRONG_GAME", message: "Only \(maps.ok) of \(maps.total) sentences recognised")
    }
    say("dialogues \(maps.ok)/\(maps.total)")
    for sec in 1..<t.items.count {
      guard let tu = t.items[sec].user, let iu = it.items[sec].user else { continue }
      let x = Index()
      let (k, v) = try pairs(iu)
      for j in k.items.indices where j < v.items.count { x.put(s(k.items[j]), s(v.items[j])) }
      t.items[sec] = .user(try merge(tu, iu, x, "Section \(sec)", Counter()))
    }
    let head: [Int: Int] = [2: 1, 3: 1, 6: 5, 8: 7, 9: 7, 11: 10]
    let orig = try Self.load(src).list // names still in the original language
    func at(_ l: MList?, _ i: Int) -> MV? {
      guard let l, i >= 0, i < l.items.count else { return nil }
      return l.items[i]
    }
    let nonDigits = try! NSRegularExpression(pattern: #"\D+"#)
    func digitsOnly(_ s: String) -> String {
      let ns = s as NSString
      return nonDigits.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: " ")
        .trimmingCharacters(in: .whitespacesAndNewlines)
    }
    for sec in 1..<t.items.count {
      guard let a = t.items[sec].list, let e = at(es, sec)?.list, let bl = it.items[sec].list else { continue }
      var whereMap: [String: Int] = [:]
      for i in e.items.indices.reversed() where e.items[i].bytes != nil { whereMap[s(e.items[i])] = i }
      if sec == 21 {
        for i in e.items.indices where e.items[i].bytes != nil { mapNames[s(e.items[i])] = s(at(bl, i)) }
      }
      var ca: MList? = nil
      var ce: MList? = nil
      var cd: [String: Int]? = nil
      if let hs = head[sec] {
        ca = at(orig, hs)?.list
        ce = at(es, hs)?.list
        var m: [String: Int] = [:]
        if let c = ce { for i in c.items.indices.reversed() where c.items[i].bytes != nil { m[s(c.items[i])] = i } }
        cd = m
      }
      // name and text together: some items share the same name
      var pair: [String: Int] = [:]
      if let c = ce {
        let top = min(c.items.count, e.items.count) - 1
        if top >= 0 { for i in stride(from: top, through: 0, by: -1) { pair[s(c.items[i]) + "\u{0}" + s(e.items[i])] = i } }
      }
      for i in a.items.indices {
        let x = s(a.items[i])
        if a.items[i].bytes == nil || x.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { continue }
        var j = -1
        if let caL = ca, i < caL.items.count {
          let name = s(caL.items[i])
          var c = -1
          if let byPair = pair[name + "\u{0}" + x] { c = byPair }
          else if let ceL = ce, i < ceL.items.count, s(ceL.items[i]) == name { c = i }
          else if name != "", let found = cd?[name] { c = found }
          if c >= 0 && c < e.items.count {
            let y = s(e.items[c])
            if y == x || sec <= 3 || digitsOnly(x) == digitsOnly(y) { j = c }
          }
        } else if ca == nil && i < e.items.count && s(e.items[i]) == x {
          j = i
        }
        if j < 0, let w = whereMap[x] { j = w }
        if j >= 0, let tr = at(bl, j), tr.bytes != nil { a.items[i] = tr }
        else if isText(x) { unknown.append("List \(sec) #\(i)\t\(x)") }
      }
    }
    changed["Data/messages.dat"] = try Self.dump(.list(t))
  }

  private func scripts(_ src: [UInt8]) throws {
    say("scripts")
    guard let l = try Self.load(src).list else {
      throw Stop(code: "ERR_PATCH_VERSION", message: "Game code not recognised")
    }
    var ruleOrder: [String] = []
    var rules: [String: [(String, String)]] = [:]
    for r in try lines("regole_codice.txt") {
      let c = r.components(separatedBy: "\t")
      if c.count < 3 { continue }
      if rules[c[0]] == nil { ruleOrder.append(c[0]) }
      rules[c[0], default: []].append((
        unescape(c[1].replacingOccurrences(of: "<<tab>>", with: "\t")),
        unescape(c[2].replacingOccurrences(of: "<<tab>>", with: "\t"))
      ))
    }
    var loads = false
    var seen = Set<String>()
    let quoted10 = try! NSRegularExpression(pattern: #""(?:[^"\\]|\\.){10,}""#)
    let quoted4 = try! NSRegularExpression(pattern: #""(?:[^"\\]|\\.){4,}""#)
    func first(_ re: NSRegularExpression, _ s: String) -> String? {
      let ns = s as NSString
      guard let m = re.firstMatch(in: s, range: NSRange(location: 0, length: ns.length)) else { return nil }
      return ns.substring(with: m.range)
    }
    func trim(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }
    func trimStart(_ s: String) -> Substring { s.drop { $0.isWhitespace } }
    for o in l.items {
      guard let sc = o.list, sc.items.count >= 3, let packed = sc.items[2].bytes else { continue }
      let name = s(sc.items[1])
      let system = name == "PSystem_System"
      if rules[name] == nil && !system { continue }
      seen.insert(name)
      let c0 = String(decoding: try Zlib.open(packed), as: UTF8.self)
      var rows = c0.components(separatedBy: "\n")
      if system {
        var i = 0
        while i < rows.count {
          if rows[i].contains("pbLoadMessages(") && rows[i].contains("LANGUAGES[") && i + 1 < rows.count && trim(rows[i + 1]) == "end" {
            let end = rows[i].hasSuffix("\r") ? "\r" : ""
            rows.insert("  else; pbLoadMessages(\"Data/messages.dat\")\(end)", at: i + 1)
            loads = true
            i += 1
          }
          i += 1
        }
      }
      for (oldLine, newLine) in rules[name] ?? [] {
        var n = 0
        let a = trim(oldLine)
        for i in rows.indices {
          if trim(rows[i]) != a { continue }
          let indent = String(rows[i].prefix(rows[i].count - trimStart(rows[i]).count))
          let end = rows[i].hasSuffix("\r") ? "\r" : ""
          let parts = newLine.components(separatedBy: "\n")
          rows[i] = parts.map { p -> String in
            var x = p
            while x.hasSuffix("\r") { x.removeLast() }
            return (parts.count == 1 ? indent + trim(x) : x) + end
          }.joined(separator: "\n")
          n += 1
        }
        if n == 0 {
          // the line changed: try with just the quoted sentence
          if let ma = first(quoted10, a), let mb = first(quoted4, newLine),
             a.replacingOccurrences(of: ma, with: "") == trim(newLine).replacingOccurrences(of: mb, with: "") {
            for i in rows.indices where rows[i].contains(ma) {
              rows[i] = rows[i].replacingOccurrences(of: ma, with: mb)
              n += 1
            }
          }
        }
        if n == 0 { notes.append("Code, section \(name): not found -> \(a)") }
      }
      let c = rows.joined(separator: "\n")
      if c != c0 { sc.items[2] = .str(try Zlib.close(b(c))) }
    }
    for n in ruleOrder where !seen.contains(n) { notes.append("Code: missing section \(n)") }
    if !loads {
      throw Stop(code: "ERR_PATCH_VERSION", message: "The place where the game loads translations was not found")
    }
    changed["Data/Scripts.rxdata"] = try Self.dump(.list(l))
  }

  private func replaceStrings(_ x: [UInt8], _ f: (String) -> String) throws -> [UInt8]? {
    let r = try Reader(x)
    _ = try r.read()
    var o: [UInt8] = []
    o.reserveCapacity(x.count + 1024)
    var p = 0
    var any = false
    for st in r.strings {
      let a = String(decoding: x[st.1..<(st.1 + st.2)], as: UTF8.self)
      let bb = f(a)
      if bb == a { continue }
      any = true
      o += x[p..<st.0]
      let y = b(bb)
      o.append(UInt8(ascii: "\""))
      o += Writer.int(y.count)
      o += y
      p = st.1 + st.2
    }
    if !any { return nil }
    o += x[p...]
    _ = try Self.load(o)
    return o
  }

  private func maps() throws {
    say("maps")
    if let m = try source("Data/MapInfos.rxdata"), let y = try replaceStrings(m, { self.mapNames[$0] ?? $0 }) {
      changed["Data/MapInfos.rxdata"] = y
    }
    let rules = try lines("regole_mappe.txt").map { $0.components(separatedBy: "\t") }.filter { $0.count >= 3 }
    let dir = try gamePath("Data")
    let mapFile = try! NSRegularExpression(pattern: #"^Map\d+\.rxdata$"#, options: [.caseInsensitive])
    let names = ((try? FileManager.default.contentsOfDirectory(atPath: dir.path)) ?? [])
      .filter { n in
        mapFile.firstMatch(in: n, range: NSRange(location: 0, length: (n as NSString).length)) != nil &&
          isFile(dir.appendingPathComponent(n))
      }
      .sorted()
    for n in names {
      guard let x = try source("Data/\(n)") else { continue }
      let text = String(decoding: x, as: UTF8.self)
      let q = rules.filter { ($0[0] == "*" || $0[0].caseInsensitiveCompare(n) == .orderedSame) && text.contains($0[1]) }
      if q.isEmpty { continue }
      if let y = try replaceStrings(x, { a in q.reduce(a) { $0.replacingOccurrences(of: $1[1], with: $1[2]) } }) {
        changed["Data/\(n)"] = y
      }
    }
  }

  private func samePixel(_ a: UInt32, _ b: UInt32) -> Bool { a == b || ((a & 255) == 0 && (b & 255) == 0) }

  /// Each translated picture is split in zones: a zone changes only if it is
  /// identical to the known original.
  private func picture(_ r: String, _ x: [UInt8]) throws -> [UInt8]? {
    guard let p = try Png.read(x) else {
      notes.append("Picture in an unexpected format: \(r)")
      return nil
    }
    let z = try readBytes(try dataFile("zone/\(r).bin"))
    var at = 0
    func i32() throws -> UInt32 {
      guard at + 4 <= z.count else { throw Self.dataError("Damaged zones") }
      defer { at += 4 }
      return UInt32(z[at]) | UInt32(z[at + 1]) << 8 | UInt32(z[at + 2]) << 16 | UInt32(z[at + 3]) << 24
    }
    func u16() throws -> Int {
      guard at + 2 <= z.count else { throw Self.dataError("Damaged zones") }
      defer { at += 2 }
      return Int(z[at]) | Int(z[at + 1]) << 8
    }
    let w = Int(Int32(bitPattern: try i32()))
    _ = try i32() // height
    let total = Int(Int32(bitPattern: try i32()))
    var done = 0
    for _ in 0..<max(0, total) {
      let n = Int(Int32(bitPattern: try i32()))
      var px = [Int](), py = [Int](), pb = [UInt32]()
      var ok = p.w == w
      for _ in 0..<max(0, n) {
        let xx = try u16(), yy = try u16()
        let a = try i32(), bb = try i32()
        px.append(xx); py.append(yy); pb.append(bb)
        if ok && (yy >= p.h || xx >= p.w || !samePixel(p.px[yy * w + xx], a)) { ok = false }
      }
      if ok {
        done += 1
        for i in px.indices { p.px[py[i] * w + px[i]] = pb[i] }
      }
    }
    if done < total {
      notes.append(done == 0
        ? "Picture differs in this version, left as it is: \(r)"
        : "Picture differs in this version, translated in part (\(done) of \(total) zones): \(r)")
    }
    return done == 0 ? nil : try p.write()
  }

  func install() throws -> Result {
    try readLog()
    guard let msg = try source("Data/messages.dat"), let scr = try source("Data/Scripts.rxdata") else {
      throw Stop(code: "ERR_PATCH_WRONG_GAME", message: "Game data missing")
    }
    var printOrder: [String] = []
    var prints: [String: (String, [String])] = [:]
    for l in try lines("impronte.txt") {
      let c = l.components(separatedBy: "\t")
      if c.count >= 3 {
        let key = c[0].lowercased()
        if prints[key] == nil { printOrder.append(key) }
        prints[key] = (c[0], [c[1], c[2]])
      }
    }
    let printList = printOrder.compactMap { prints[$0] }
    func print(_ r: String) -> [String]? { prints[r.lowercased()]?.1 }
    if Self.sha(scr) == print("Data/Scripts.rxdata")?[1] || Self.sha(msg) == print("Data/messages.dat")?[1] {
      throw Stop(code: "ERR_PATCH_ALREADY", message: "This game is already translated")
    }
    var version: String? = nil
    let dataEntries = printList.filter { $0.0.hasPrefix("Data/") }
    var ready = true
    for e in dataEntries {
      guard let y = try source(e.0), Self.sha(y) == e.1[0] else { ready = false; break }
    }
    if ready {
      say("ready")
      for e in dataEntries { changed[e.0] = try readBytes(try dataFile("file/" + e.0)) }
    } else {
      for l in try lines("versioni_verificate.txt") {
        let c = l.components(separatedBy: "\t")
        if c.count >= 3 && Self.sha(scr) == c[1] && Self.sha(msg) == c[2] { version = c[0] }
      }
      try scripts(scr)
      try messages(msg)
      try maps()
    }
    say("pictures")
    for (r, h) in printList where !r.hasPrefix("Data/") {
      let readyFile = try dataFile("file/\(r)")
      if h[0] == "-" {
        let inGame = try gamePath(r)
        if !isFile(inGame) || log.has(r) { changed[r] = try readBytes(readyFile) }
        continue
      }
      guard let x = try source(r) else {
        notes.append("Picture missing in this version: \(r)")
        continue
      }
      let hash = Self.sha(x)
      if hash == h[1] { continue }
      if hash == h[0] {
        changed[r] = try readBytes(readyFile)
        continue
      }
      do {
        if let y = try picture(r, x) { changed[r] = y }
      } catch {
        notes.append("Picture not readable: \(r) (\(error))")
      }
    }
    say("writing")
    try write()
    let report = game.appendingPathComponent(Self.reportName)
    var out: [String] = ["TRANSLATION PATCH REPORT"]
    if ready { out.append("Ready-made files for this version.") }
    else if let version { out.append("Version \(version): the patch was verified on this version.") }
    else { out.append("Version never tested by the patch author: translation adapted.") }
    out.append("Files changed: \(changed.count)")
    out.append("")
    out.append("SENTENCES THE PATCH DOES NOT KNOW (left untranslated): \(unknown.count)")
    out += unknown.map { $0.replacingOccurrences(of: "\r", with: "").replacingOccurrences(of: "\n", with: "\\n") }
    out.append("")
    out.append("OTHER NOTES: \(notes.count)")
    out += notes
    try? (out.joined(separator: "\n") + "\n").write(to: report, atomically: true, encoding: .utf8)
    return Result(version: version, readyFiles: ready, filesChanged: changed.count, unknownSentences: unknown.count,
                  notes: notes.count, reportPath: report.path)
  }

  private func writeBytes(_ x: [UInt8], _ u: URL) throws {
    try FileManager.default.createDirectory(at: u.deletingLastPathComponent(), withIntermediateDirectories: true)
    try Data(x).write(to: u)
  }

  /// 1) keep the originals; 2) log; 3) write. On failure everything is put back.
  private func write() throws {
    var before = CIMap<[UInt8]?>()
    for (r, _) in changed.entries {
      let f = try gamePath(r)
      let old: [UInt8]? = isFile(f) ? try readBytes(f) : nil
      before[r] = .some(old)
      guard old != nil, let src = sources[r] ?? nil else { continue }
      let bp = try backupPath(r)
      do {
        try writeBytes(src, bp)
        let kept = try readBytes(bp)
        if Self.sha(kept) != Self.sha(src) { throw Self.dataError("verify") }
      } catch {
        throw Stop(code: "ERR_PATCH_WRITE", message: "Cannot keep the original files (storage full?)")
      }
    }
    // files translated by an earlier install that are no longer translated stay in the log
    var newLog = CIMap<String>()
    for (r, h) in log.entries {
      let g = try gamePath(r)
      let bp = try backupPath(r)
      if changed.has(r) || !isFile(bp) || !isFile(g) { continue }
      let current = try readBytes(g)
      if Self.sha(current) == h { newLog[r] = h }
    }
    for (r, x) in changed.entries { newLog[r] = Self.sha(x) }
    let logFile = game.appendingPathComponent(Self.backup, isDirectory: true).appendingPathComponent(Self.logName)
    let oldLog: [UInt8]? = isFile(logFile) ? try? readBytes(logFile) : nil
    do {
      try writeBytes(b(newLog.entries.map { "\($0.key)\t\($0.value)\r\n" }.joined()), logFile)
      for (r, x) in changed.entries {
        let f = try gamePath(r)
        try writeBytes(x, f)
        let written = try readBytes(f)
        if Self.sha(written) != newLog[r] { throw Self.dataError("Write failed: \(r)") }
      }
    } catch {
      for (r, x) in before.entries {
        if let f = try? gamePath(r) {
          if let x { try? writeBytes(x, f) } else { try? FileManager.default.removeItem(at: f) }
        }
      }
      if let oldLog { try? writeBytes(oldLog, logFile) } else { try? FileManager.default.removeItem(at: logFile) }
      throw Stop(code: "ERR_PATCH_WRITE", message: "Cannot write into the game folder: \(error)")
    }
  }
}
