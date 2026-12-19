#!/usr/bin/env bash
#
# Builds the mkxp-z engine for iOS as one static library (mkxp-z + all of its
# dependencies + Ruby), plus the headers-free bundle of the Ruby standard
# library. Runs on a Mac with Xcode (GitHub Actions macOS runners).
#
# Usage: engine/ios/build.sh <mkxp-z source dir> <sim|device> <output dir>
#
# The mkxp-z sources must already carry the Retrodex patches
# (engine/patches/*.patch, then engine/ios/patches/*.patch).

set -euo pipefail

SRC="$(cd "$1" && pwd)"
PLATFORM="$2"
OUT="$(mkdir -p "$3" && cd "$3" && pwd)"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPS="${DEPS_DIR:-$SRC/ios-deps}"

mkdir -p "$DEPS"
cd "$DEPS"
# Same sources and versions as the Android build. iOS has libiconv in its SDK,
# and HTTPS is off on iOS for now, so skip those two downloads.
mkdir -p libiconv openssl
bash "$SRC/android/deps/get_deps.sh"
# FluidSynth is not one of mkxp-z's Android dependencies (Retrodex builds it
# separately there too): same version as .github/workflows/engine.yml.
if [[ ! -d fluidsynth ]]; then
    git clone -q --depth 1 --branch "${FLUIDSYNTH_REF:-v2.5.1}" --recurse-submodules --shallow-submodules \
        https://github.com/FluidSynth/fluidsynth.git fluidsynth
fi

echo "== Dependencies ($PLATFORM)"
make -f "$HERE/Makefile" PLATFORM="$PLATFORM" -j1

PREFIX="$DEPS/build-$PLATFORM"
CROSS="$PREFIX/meson-cross.txt"

echo "== mkxp-z ($PLATFORM)"
cd "$SRC"
BUILD="$SRC/build-ios-$PLATFORM"
if [[ ! -f "$BUILD/build.ninja" ]]; then
    rm -rf "$BUILD"
    PKG_CONFIG_LIBDIR="$PREFIX/lib/pkgconfig" PKG_CONFIG_PATH= \
    meson setup "$BUILD" --cross-file "$CROSS" \
        -Denable-https=false -Dshared_fluid=true -Dmri_version=3.1
fi
meson compile -C "$BUILD"

echo "== Combine static libraries"
RUBY="$DEPS/ruby"
LIBS=(
    "$BUILD/libmkxp-z.a"
    "$PREFIX"/lib/libSDL2.a
    "$PREFIX"/lib/libSDL2_image.a
    "$PREFIX"/lib/libSDL2_ttf.a
    "$PREFIX"/lib/libSDL2_sound.a
    "$PREFIX"/lib/libopenal.a
    "$PREFIX"/lib/libphysfs.a
    "$PREFIX"/lib/libpixman-1.a
    "$PREFIX"/lib/libfreetype.a
    "$PREFIX"/lib/libpng16.a
    "$PREFIX"/lib/libuchardet.a
    "$PREFIX"/lib/libtheora.a
    "$PREFIX"/lib/libtheoradec.a
    "$PREFIX"/lib/libvorbisfile.a
    "$PREFIX"/lib/libvorbis.a
    "$PREFIX"/lib/libogg.a
    "$PREFIX"/lib/libfluidsynth.a
)
# libruby.3.1-static.a carries dummy Init_ext/Init_enc (dmyext.o, dmyenc.o)
# for programs without static extensions. Left in, they win over the real
# ones and zlib, socket and the non-UTF-8 encodings are missing at run time.
RUBYLIB_A="$OUT/$PLATFORM-libruby.a"
mkdir -p "$OUT"
cp "$PREFIX/lib/libruby.3.1-static.a" "$RUBYLIB_A"
ar -d "$RUBYLIB_A" dmyext.o dmyenc.o
LIBS+=("$RUBYLIB_A")
[[ -f "$RUBY/enc/encinit.o" ]] && LIBS+=("$RUBY/enc/encinit.o") || { echo "missing: enc/encinit.o" >&2; exit 1; }
# Ruby's statically linked extensions (zlib, socket, ...) and encodings are
# not part of libruby.3.1-static.a: the ruby executable links them separately.
[[ -f "$RUBY/ext/extinit.o" ]] && LIBS+=("$RUBY/ext/extinit.o") || { echo "missing: ext/extinit.o" >&2; exit 1; }
while IFS= read -r a; do LIBS+=("$a"); done < <(find "$RUBY/ext" "$RUBY/enc" -name '*.a' | sort)
for l in "${LIBS[@]}"; do [[ -e "$l" ]] || { echo "missing: $l" >&2; exit 1; }; done
mkdir -p "$OUT/$PLATFORM"
libtool -static -no_warning_for_no_symbols -o "$OUT/$PLATFORM/libretrodex-engine.a" "${LIBS[@]}"
ls -la "$OUT/$PLATFORM/libretrodex-engine.a"
rm -f "$RUBYLIB_A"
# The dummy initialisers must be gone, the real ones present.
nm -g "$OUT/$PLATFORM/libretrodex-engine.a" 2>/dev/null | grep -E " T _Init_(ext|enc)$" | sort | uniq -c

# Ruby standard library (pure Ruby files, loaded at run time).
tar -czf "$OUT/$PLATFORM/ruby-stdlib.tar.gz" -C "$PREFIX/lib/ruby" 3.1.0
# RbConfig, installed for the games by the app (as on Android).
cp "$(find "$PREFIX/lib/ruby/3.1.0" -name rbconfig.rb | head -1)" "$OUT/$PLATFORM/rbconfig.rb"
# mkxp-z's own SDL2 headers are not needed by the app: it only calls SDL_main
# and a few SDL functions declared in the Expo module.
echo "Done: $OUT/$PLATFORM"
