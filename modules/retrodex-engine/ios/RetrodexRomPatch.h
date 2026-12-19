// ROM hack patches (IPS, UPS, BPS) for GBA and DS games: the same rules as
// the Android RomPatch.java. xdelta (VCDIFF) patches go to rdx_xdelta_apply.
#ifndef RETRODEX_ROM_PATCH_H
#define RETRODEX_ROM_PATCH_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef enum {
  RDX_PATCH_NONE = 0,
  RDX_PATCH_IPS = 1,
  RDX_PATCH_UPS = 2,
  RDX_PATCH_BPS = 3,
  RDX_PATCH_VCDIFF = 4,
} rdx_patch_format;

/// Kind of patch from its first bytes (at least 5 are needed for IPS).
rdx_patch_format rdx_patch_detect(const uint8_t *head, size_t len);

/// CRC32 of a whole file; returns 0 and sets *ok = 0 when it cannot be read.
uint32_t rdx_file_crc32(const char *path, int *ok);

/// Writes out_path = rom_path + patch_path (IPS, UPS or BPS). Returns 0 on
/// success. On failure out_path is removed and err holds "<kind>:<message>",
/// kind being one of
///   io       a file could not be read or written
///   wrong    the ROM is not the one the patch was made for
///   already  the ROM already is the patched game
///   patch    the patch is damaged or not a patch
int rdx_rompatch_apply(const char *rom_path, const char *patch_path, const char *out_path,
                       char *err, size_t err_len);

// From rdxtools.xcframework (emulators/ios/rdxtools.h): xdelta3 patches and
// .rar / .7z / unusual .zip archives through libarchive.
int rdx_xdelta_apply(const char *src_path, const char *patch_path, const char *out_path, char *err, size_t err_len);
struct rdx_archive;
struct rdx_archive *rdx_open_fd(int fd);
struct rdx_archive *rdx_open_fd_zip(int fd);
int rdx_next(struct rdx_archive *r, const char **name, int64_t *size, int *is_dir, int *encrypted);
int64_t rdx_read(struct rdx_archive *r, void *buf, size_t len);
const char *rdx_error(struct rdx_archive *r);
void rdx_close(struct rdx_archive *r);

#ifdef __cplusplus
}
#endif

#endif
