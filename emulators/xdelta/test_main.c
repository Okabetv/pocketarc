/* Host test tool for rdx_xdelta.c: rdx-apply <rom> <patch> <out>; prints the error. */
#include <stdio.h>
int rdx_xdelta_apply(const char *, const char *, const char *, char *, size_t);
int main(int argc, char **argv) {
    char err[512] = {0};
    if (argc != 4) return 2;
    int rc = rdx_xdelta_apply(argv[1], argv[2], argv[3], err, sizeof(err));
    if (rc != 0) printf("%s\n", err);
    return rc == 0 ? 0 : 1;
}
