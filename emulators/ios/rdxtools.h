/* Retrodex helper tools for iOS: archive reading (libarchive) and xdelta patches. */
#ifndef RDXTOOLS_H
#define RDXTOOLS_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
struct rdx_archive;
struct rdx_archive *rdx_open_fd(int fd);
struct rdx_archive *rdx_open_fd_block(int fd, size_t block);
struct rdx_archive *rdx_open_fd_zip(int fd);
int rdx_next(struct rdx_archive *r, const char **name, int64_t *size, int *is_dir, int *encrypted);
int64_t rdx_read(struct rdx_archive *r, void *buf, size_t len);
int64_t rdx_position(struct rdx_archive *r);
const char *rdx_error(struct rdx_archive *r);
void rdx_close(struct rdx_archive *r);

/* Returns 0 on success; on failure err holds "<kind>:<message>". */
int rdx_xdelta_apply(const char *src_path, const char *patch_path, const char *out_path, char *err, size_t err_len);
#ifdef __cplusplus
}
#endif
#endif
