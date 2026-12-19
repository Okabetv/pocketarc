/*
 * Retrodex: applies an xdelta3 (VCDIFF) patch to a ROM.
 *
 * Built by .github/workflows/emulators.yml together with xdelta3 (GPL-2.0+)
 * and liblzma (xz, 0BSD), because xdelta3 uses LZMA secondary compression by
 * default. The source ROM is memory-mapped as one block, so a 512 MB DS ROM
 * does not need 512 MB of RAM; the output is written as it is decoded.
 *
 * Errors are returned as "<kind>:<message>", kind being one of
 *   io       a file could not be read or written
 *   source   the source ROM is not the one the patch was made for
 *   patch    the patch is damaged or not a VCDIFF file
 */
#include "xdelta3.h"

#include <errno.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#define PATCH_CHUNK (1 << 20)

static void set_error(char *err, size_t len, const char *kind, const char *msg) {
    snprintf(err, len, "%s:%s", kind, msg ? msg : "");
}

/* Returns 0 on success; on failure fills err with "<kind>:<message>". */
int rdx_xdelta_apply(const char *src_path, const char *patch_path, const char *out_path,
                     char *err, size_t err_len) {
    int rc = -1;
    int src_fd = -1;
    void *src_map = MAP_FAILED;
    size_t src_size = 0;
    FILE *patch = NULL, *out = NULL;
    uint8_t *buf = NULL;
    xd3_stream stream;
    xd3_config config;
    xd3_source source;
    memset(&stream, 0, sizeof(stream));
    memset(&source, 0, sizeof(source));

    src_fd = open(src_path, O_RDONLY);
    struct stat st;
    if (src_fd < 0 || fstat(src_fd, &st) != 0) {
        set_error(err, err_len, "io", strerror(errno));
        goto done;
    }
    src_size = (size_t)st.st_size;
    if (src_size == 0 || (uint64_t)src_size > 0x7fffffffULL) {
        set_error(err, err_len, "source", "unsupported source size");
        goto done;
    }
    src_map = mmap(NULL, src_size, PROT_READ, MAP_PRIVATE, src_fd, 0);
    if (src_map == MAP_FAILED) {
        set_error(err, err_len, "io", strerror(errno));
        goto done;
    }
    patch = fopen(patch_path, "rb");
    out = fopen(out_path, "wb");
    buf = malloc(PATCH_CHUNK);
    if (!patch || !out || !buf) {
        set_error(err, err_len, "io", strerror(errno));
        goto done;
    }

    xd3_init_config(&config, 0);
    config.winsize = XD3_DEFAULT_WINSIZE;
    if (xd3_config_stream(&stream, &config) != 0) {
        set_error(err, err_len, "patch", stream.msg);
        goto done;
    }
    source.blksize = (usize_t)src_size;
    source.curblkno = 0;
    source.curblk = (const uint8_t *)src_map;
    source.onblk = (usize_t)src_size;
    source.max_winsize = src_size;
    if (xd3_set_source_and_size(&stream, &source, (xoff_t)src_size) != 0) {
        set_error(err, err_len, "patch", stream.msg);
        goto done;
    }

    for (;;) {
        size_t n = fread(buf, 1, PATCH_CHUNK, patch);
        if (ferror(patch)) {
            set_error(err, err_len, "io", strerror(errno));
            goto done;
        }
        if (n < PATCH_CHUNK) xd3_set_flags(&stream, XD3_FLUSH | stream.flags);
        xd3_avail_input(&stream, buf, (usize_t)n);
        for (;;) {
            int ret = xd3_decode_input(&stream);
            if (ret == XD3_INPUT) break;
            if (ret == XD3_OUTPUT) {
                if (fwrite(stream.next_out, 1, stream.avail_out, out) != stream.avail_out) {
                    set_error(err, err_len, "io", strerror(errno));
                    goto done;
                }
                xd3_consume_output(&stream);
                continue;
            }
            if (ret == XD3_GOTHEADER || ret == XD3_WINSTART || ret == XD3_WINFINISH) continue;
            if (ret == XD3_GETSRCBLK) {
                /* The whole source is one block, so this means a copy past its end. */
                set_error(err, err_len, "source", "patch reads past the end of the ROM");
                goto done;
            }
            /* A target checksum mismatch means the source data was different. */
            const char *msg = stream.msg ? stream.msg : "invalid input";
            int wrong_source = stream.msg && (strstr(stream.msg, "checksum") || strstr(stream.msg, "source"));
            set_error(err, err_len, wrong_source ? "source" : "patch", msg);
            goto done;
        }
        if (n < PATCH_CHUNK) break;
    }
    if (stream.total_out == 0) {
        set_error(err, err_len, "patch", "no data");
        goto done;
    }
    /* A patch cut short inside a window leaves the decoder half-way. */
    if (stream.dec_state != DEC_WININD) {
        set_error(err, err_len, "patch", "patch is truncated");
        goto done;
    }
    if (fflush(out) != 0 || fsync(fileno(out)) != 0) {
        set_error(err, err_len, "io", strerror(errno));
        goto done;
    }
    rc = 0;

done:
    xd3_close_stream(&stream);
    xd3_free_stream(&stream);
    free(buf);
    if (out) fclose(out);
    if (patch) fclose(patch);
    if (src_map != MAP_FAILED) munmap(src_map, src_size);
    if (src_fd >= 0) close(src_fd);
    return rc;
}

#ifdef __ANDROID__
#include <jni.h>

/* io.github.nelloascioneweb.retrodex.engine.XDelta.nativeApply: null when done, else "<kind>:<message>". */
JNIEXPORT jstring JNICALL
Java_io_github_nelloascioneweb_retrodex_engine_XDelta_nativeApply(JNIEnv *env, jclass cls, jstring src,
                                                                  jstring patch, jstring out) {
    (void)cls;
    const char *s = (*env)->GetStringUTFChars(env, src, NULL);
    const char *p = (*env)->GetStringUTFChars(env, patch, NULL);
    const char *o = (*env)->GetStringUTFChars(env, out, NULL);
    char err[512] = {0};
    int rc = rdx_xdelta_apply(s, p, o, err, sizeof(err));
    (*env)->ReleaseStringUTFChars(env, src, s);
    (*env)->ReleaseStringUTFChars(env, patch, p);
    (*env)->ReleaseStringUTFChars(env, out, o);
    return rc == 0 ? NULL : (*env)->NewStringUTF(env, err);
}
#endif
