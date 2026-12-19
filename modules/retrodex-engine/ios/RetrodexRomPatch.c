// IPS, UPS and BPS ROM patches (port of the Android RomPatch.java).
// The ROM and the result are memory-mapped, so 512 MB DS ROMs need no RAM
// copy; the patch itself is read in memory (hack patches are a few MB).
// Plain C with no Apple API: tested on Linux by
// modules/retrodex-engine/test/rompatch-c-test.sh against the Java version.
#include "RetrodexRomPatch.h"

#include <errno.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

static uint32_t crc_table[256];

static void crc_init(void) {
  if (crc_table[1]) return;
  for (uint32_t i = 0; i < 256; i++) {
    uint32_t c = i;
    for (int k = 0; k < 8; k++) c = (c & 1) ? 0xEDB88320u ^ (c >> 1) : c >> 1;
    crc_table[i] = c;
  }
}

static uint32_t crc_update(uint32_t crc, const uint8_t *p, size_t n) {
  crc_init();
  crc = ~crc;
  for (size_t i = 0; i < n; i++) crc = crc_table[(crc ^ p[i]) & 0xff] ^ (crc >> 8);
  return ~crc;
}

static void fail(char *err, size_t len, const char *kind, const char *msg) {
  if (err && len) snprintf(err, len, "%s:%s", kind, msg);
}

rdx_patch_format rdx_patch_detect(const uint8_t *h, size_t n) {
  if (n >= 5 && memcmp(h, "PATCH", 5) == 0) return RDX_PATCH_IPS;
  if (n >= 4 && memcmp(h, "UPS1", 4) == 0) return RDX_PATCH_UPS;
  if (n >= 4 && memcmp(h, "BPS1", 4) == 0) return RDX_PATCH_BPS;
  if (n >= 4 && h[0] == 0xD6 && h[1] == 0xC3 && h[2] == 0xC4) return RDX_PATCH_VCDIFF;
  return RDX_PATCH_NONE;
}

uint32_t rdx_file_crc32(const char *path, int *ok) {
  int fd = open(path, O_RDONLY);
  if (ok) *ok = 0;
  if (fd < 0) return 0;
  uint8_t *buf = malloc(1 << 20);
  uint32_t crc = 0;
  ssize_t r;
  while (buf && (r = read(fd, buf, 1 << 20)) > 0) crc = crc_update(crc, buf, (size_t)r);
  if (buf && r == 0 && ok) *ok = 1;
  free(buf);
  close(fd);
  return crc;
}

static uint32_t le32(const uint8_t *p) {
  return (uint32_t)p[0] | ((uint32_t)p[1] << 8) | ((uint32_t)p[2] << 16) | ((uint32_t)p[3] << 24);
}

/// byuu's variable-length number (UPS/BPS). Returns 0 on a bad number.
static int varint(const uint8_t *p, size_t len, size_t *pos, uint64_t *out) {
  uint64_t data = 0, shift = 1;
  for (;;) {
    if (*pos >= len) return 0;
    uint8_t x = p[(*pos)++];
    data += (uint64_t)(x & 0x7f) * shift;
    if (x & 0x80) { *out = data; return 1; }
    shift <<= 7;
    data += shift;
    if (shift > (1ull << 56)) return 0;
  }
}

typedef struct {
  const uint8_t *src;
  size_t src_size;
  const uint8_t *p;
  size_t plen;
  int out_fd;
  uint8_t *out;
  size_t out_size;
} job;

static int make_output(job *j, size_t size, char *err, size_t len) {
  if (ftruncate(j->out_fd, (off_t)size) != 0) { fail(err, len, "io", strerror(errno)); return 0; }
  j->out_size = size;
  if (size == 0) { j->out = NULL; return 1; }
  void *m = mmap(NULL, size, PROT_READ | PROT_WRITE, MAP_SHARED, j->out_fd, 0);
  if (m == MAP_FAILED) { fail(err, len, "io", strerror(errno)); return 0; }
  j->out = m;
  return 1;
}

static int footer_ok(job *j, char *err, size_t len) {
  if (j->plen < 16) { fail(err, len, "patch", "Patch too short"); return 0; }
  if (crc_update(0, j->p, j->plen - 4) != le32(j->p + j->plen - 4)) {
    fail(err, len, "patch", "The patch file is damaged (checksum)");
    return 0;
  }
  return 1;
}

static int check_source(job *j, uint64_t src_size, uint64_t tgt_size, char *err, size_t len) {
  uint32_t want = le32(j->p + j->plen - 12), tgt = le32(j->p + j->plen - 8);
  uint32_t got = crc_update(0, j->src, j->src_size);
  if (j->src_size == src_size && got == want) return 1;
  char msg[96];
  if (j->src_size == tgt_size && got == tgt) {
    fail(err, len, "already", "The ROM is already patched");
  } else {
    snprintf(msg, sizeof msg, "Patch made for ROM CRC32 %08X, this ROM is %08X", want, got);
    fail(err, len, "wrong", msg);
  }
  return 0;
}

static int check_result(job *j, const char *fmt, char *err, size_t len) {
  uint32_t want = le32(j->p + j->plen - 8);
  uint32_t got = crc_update(0, j->out, j->out_size);
  if (got == want) return 1;
  char msg[96];
  snprintf(msg, sizeof msg, "%s: result CRC32 %08X, expected %08X", fmt, got, want);
  fail(err, len, "patch", msg);
  return 0;
}

static int apply_ips(job *j, char *err, size_t len) {
  const uint8_t *p = j->p;
  size_t n = j->plen, pos = 5;
  uint64_t end = j->src_size;
  int64_t truncate = -1;
  for (;;) {
    if (pos + 3 > n) { fail(err, len, "patch", "IPS: unexpected end"); return 0; }
    uint32_t off = ((uint32_t)p[pos] << 16) | ((uint32_t)p[pos + 1] << 8) | p[pos + 2];
    if (off == 0x454F46) {
      pos += 3;
      if (pos + 3 <= n) truncate = ((uint32_t)p[pos] << 16) | ((uint32_t)p[pos + 1] << 8) | p[pos + 2];
      break;
    }
    if (pos + 5 > n) { fail(err, len, "patch", "IPS: unexpected end"); return 0; }
    uint32_t l = ((uint32_t)p[pos + 3] << 8) | p[pos + 4];
    pos += 5;
    if (l == 0) {
      if (pos + 3 > n) { fail(err, len, "patch", "IPS: unexpected end"); return 0; }
      uint32_t rle = ((uint32_t)p[pos] << 8) | p[pos + 1];
      pos += 3;
      if ((uint64_t)off + rle > end) end = (uint64_t)off + rle;
    } else {
      if (pos + l > n) { fail(err, len, "patch", "IPS: unexpected end"); return 0; }
      pos += l;
      if ((uint64_t)off + l > end) end = (uint64_t)off + l;
    }
  }
  size_t out_size = truncate >= 0 ? (size_t)truncate : (size_t)end;
  if (!make_output(j, out_size, err, len)) return 0;
  memcpy(j->out, j->src, j->src_size < out_size ? j->src_size : out_size);
  pos = 5;
  for (;;) {
    uint32_t off = ((uint32_t)p[pos] << 16) | ((uint32_t)p[pos + 1] << 8) | p[pos + 2];
    if (off == 0x454F46) break;
    uint32_t l = ((uint32_t)p[pos + 3] << 8) | p[pos + 4];
    pos += 5;
    if (l == 0) {
      uint32_t rle = ((uint32_t)p[pos] << 8) | p[pos + 1];
      uint8_t v = p[pos + 2];
      pos += 3;
      for (uint32_t i = 0; i < rle; i++) if (off + i < out_size) j->out[off + i] = v;
    } else {
      for (uint32_t i = 0; i < l; i++) if (off + i < out_size) j->out[off + i] = p[pos + i];
      pos += l;
    }
  }
  return 1;
}

static int apply_ups(job *j, char *err, size_t len) {
  if (!footer_ok(j, err, len)) return 0;
  size_t pos = 4, end = j->plen - 12;
  uint64_t ss, ts;
  if (!varint(j->p, j->plen, &pos, &ss) || !varint(j->p, j->plen, &pos, &ts)) {
    fail(err, len, "patch", "Bad number in patch");
    return 0;
  }
  if (!check_source(j, ss, ts, err, len)) return 0;
  if (ts > 0x7fffffffu) { fail(err, len, "patch", "UPS: target too large"); return 0; }
  if (!make_output(j, (size_t)ts, err, len)) return 0;
  memcpy(j->out, j->src, j->src_size < ts ? j->src_size : (size_t)ts);
  uint64_t off = 0;
  while (pos < end) {
    uint64_t skip;
    if (!varint(j->p, j->plen, &pos, &skip)) { fail(err, len, "patch", "Bad number in patch"); return 0; }
    off += skip;
    for (;;) {
      if (pos >= end) { fail(err, len, "patch", "UPS: unexpected end"); return 0; }
      uint8_t x = j->p[pos++];
      if (off < ts) {
        uint8_t sb = off < j->src_size ? j->src[off] : 0;
        j->out[off] = sb ^ x;
      }
      off++;
      if (x == 0) break;
    }
  }
  return check_result(j, "UPS", err, len);
}

static int apply_bps(job *j, char *err, size_t len) {
  if (!footer_ok(j, err, len)) return 0;
  size_t pos = 4, end = j->plen - 12;
  uint64_t ss, ts, meta;
  if (!varint(j->p, j->plen, &pos, &ss) || !varint(j->p, j->plen, &pos, &ts) ||
      !varint(j->p, j->plen, &pos, &meta)) {
    fail(err, len, "patch", "Bad number in patch");
    return 0;
  }
  pos += meta;
  if (!check_source(j, ss, ts, err, len)) return 0;
  if (ts > 0x7fffffffu) { fail(err, len, "patch", "BPS: target too large"); return 0; }
  if (!make_output(j, (size_t)ts, err, len)) return 0;
  uint64_t out_off = 0;
  int64_t src_rel = 0, tgt_rel = 0;
  while (pos < end) {
    uint64_t action, d;
    if (!varint(j->p, j->plen, &pos, &action)) { fail(err, len, "patch", "Bad number in patch"); return 0; }
    unsigned cmd = action & 3;
    uint64_t length = (action >> 2) + 1;
    if (out_off + length > ts) { fail(err, len, "patch", "BPS: writes past the end"); return 0; }
    switch (cmd) {
      case 0:
        if (out_off + length > j->src_size) { fail(err, len, "patch", "BPS: reads past the ROM"); return 0; }
        memcpy(j->out + out_off, j->src + out_off, (size_t)length);
        out_off += length;
        break;
      case 1:
        if (pos + length > end) { fail(err, len, "patch", "BPS: unexpected end"); return 0; }
        memcpy(j->out + out_off, j->p + pos, (size_t)length);
        pos += length;
        out_off += length;
        break;
      case 2:
        if (!varint(j->p, j->plen, &pos, &d)) { fail(err, len, "patch", "Bad number in patch"); return 0; }
        src_rel += ((d & 1) ? -1 : 1) * (int64_t)(d >> 1);
        if (src_rel < 0 || (uint64_t)src_rel + length > j->src_size) {
          fail(err, len, "patch", "BPS: bad source copy");
          return 0;
        }
        memcpy(j->out + out_off, j->src + src_rel, (size_t)length);
        src_rel += length;
        out_off += length;
        break;
      default:
        if (!varint(j->p, j->plen, &pos, &d)) { fail(err, len, "patch", "Bad number in patch"); return 0; }
        tgt_rel += ((d & 1) ? -1 : 1) * (int64_t)(d >> 1);
        if (tgt_rel < 0 || (uint64_t)tgt_rel >= out_off) { fail(err, len, "patch", "BPS: bad target copy"); return 0; }
        // May overlap the bytes it is writing: byte by byte.
        for (uint64_t i = 0; i < length; i++) j->out[out_off++] = j->out[tgt_rel++];
        break;
    }
  }
  if (out_off != ts) { fail(err, len, "patch", "BPS: result has the wrong size"); return 0; }
  return check_result(j, "BPS", err, len);
}

int rdx_rompatch_apply(const char *rom_path, const char *patch_path, const char *out_path,
                       char *err, size_t err_len) {
  if (err && err_len) err[0] = 0;
  job j;
  memset(&j, 0, sizeof j);
  j.out_fd = -1;
  int ok = 0, rom_fd = -1;
  void *src_map = NULL;
  uint8_t *patch = NULL;
  char tmp[4096];
  snprintf(tmp, sizeof tmp, "%s.part", out_path);

  // The patch, in memory.
  FILE *pf = fopen(patch_path, "rb");
  if (!pf) { fail(err, err_len, "io", strerror(errno)); goto done; }
  fseek(pf, 0, SEEK_END);
  long plen = ftell(pf);
  fseek(pf, 0, SEEK_SET);
  if (plen <= 0 || plen > 256L * 1024 * 1024) { fclose(pf); fail(err, err_len, "patch", "Bad patch size"); goto done; }
  patch = malloc((size_t)plen);
  if (!patch || fread(patch, 1, (size_t)plen, pf) != (size_t)plen) {
    fclose(pf);
    fail(err, err_len, "io", "Cannot read the patch");
    goto done;
  }
  fclose(pf);
  j.p = patch;
  j.plen = (size_t)plen;

  rdx_patch_format f = rdx_patch_detect(patch, j.plen);
  if (f == RDX_PATCH_NONE || f == RDX_PATCH_VCDIFF) {
    fail(err, err_len, "patch", "Not an IPS, UPS or BPS patch");
    goto done;
  }

  // The ROM, mapped.
  rom_fd = open(rom_path, O_RDONLY);
  struct stat st;
  if (rom_fd < 0 || fstat(rom_fd, &st) != 0) { fail(err, err_len, "io", strerror(errno)); goto done; }
  j.src_size = (size_t)st.st_size;
  if (j.src_size > 0) {
    src_map = mmap(NULL, j.src_size, PROT_READ, MAP_PRIVATE, rom_fd, 0);
    if (src_map == MAP_FAILED) { src_map = NULL; fail(err, err_len, "io", strerror(errno)); goto done; }
    j.src = src_map;
  } else {
    j.src = (const uint8_t *)"";
  }

  unlink(tmp);
  j.out_fd = open(tmp, O_RDWR | O_CREAT | O_TRUNC, 0644);
  if (j.out_fd < 0) { fail(err, err_len, "io", strerror(errno)); goto done; }

  switch (f) {
    case RDX_PATCH_IPS: ok = apply_ips(&j, err, err_len); break;
    case RDX_PATCH_UPS: ok = apply_ups(&j, err, err_len); break;
    default: ok = apply_bps(&j, err, err_len); break;
  }
  if (ok && j.out && msync(j.out, j.out_size, MS_SYNC) != 0) {
    fail(err, err_len, "io", strerror(errno));
    ok = 0;
  }

done:
  if (j.out) munmap(j.out, j.out_size);
  if (j.out_fd >= 0) close(j.out_fd);
  if (src_map) munmap(src_map, j.src_size);
  if (rom_fd >= 0) close(rom_fd);
  free(patch);
  if (ok) {
    if (rename(tmp, out_path) != 0) {
      fail(err, err_len, "io", strerror(errno));
      ok = 0;
    }
  }
  if (!ok) {
    unlink(tmp);
    unlink(out_path);
  }
  return ok ? 0 : -1;
}
