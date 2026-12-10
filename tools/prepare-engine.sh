#!/usr/bin/env bash
# Assembles the download engine (CPython for Android + gallery-dl) for the app build.
#
#   tools/prepare-engine.sh            all ABIs in engine/python.lock
#   KAZETSUMI_ABIS=x86_64 tools/prepare-engine.sh    only x86_64 (emulator)
#
# Downloads are cached in ~/.cache/kazetsumi and checked against the SHA-256 in
# engine/python.lock and engine/requirements.lock. Output goes to
# app/src/main/engine-generated/ (git-ignored):
#   jniLibs/<abi>/  libpython, OpenSSL, SQLite, extension modules (libpyext_*.so), launcher
#   assets/engine/  python314.zip (stdlib), site.zip (gallery-dl, deps, kazetsumi_engine),
#                   dynload.txt, manifest.json
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CACHE="${KAZETSUMI_CACHE:-$HOME/.cache/kazetsumi}"
OUT="$ROOT/app/src/main/engine-generated"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
MIN_API=26
PY_MINOR=3.14
NATIVE_LIBS=(libpython$PY_MINOR.so libssl_python.so libcrypto_python.so libsqlite3_python.so)
# Extension modules gallery-dl never needs.
SKIP_MODULES='^(_ctypes_test|_test.*|xx.*|_xx.*)$'

die() { echo "prepare-engine: $*" >&2; exit 1; }

NDK="${ANDROID_NDK_HOME:-$(ls -d "$SDK"/ndk/* 2>/dev/null | sort -V | tail -1)}"
[ -d "$NDK" ] || die "Android NDK not found (set ANDROID_NDK_HOME)"
TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
command -v python3 >/dev/null || die "python3 is needed"

# fetch <url> <sha256> <file>: download once, always verify.
fetch() {
    local url="$1" sha="$2" file="$3"
    if [ ! -f "$file" ]; then
        mkdir -p "$(dirname "$file")"
        curl -fsSL --retry 3 -o "$file.part" "$url" || die "download failed: $url"
        mv "$file.part" "$file"
    fi
    echo "$sha  $file" | sha256sum -c --quiet - || die "checksum mismatch for $file (delete it to re-download)"
}

rm -rf "$OUT"
mkdir -p "$OUT/assets/engine"
wanted_abis=" ${KAZETSUMI_ABIS:-arm64-v8a x86_64} "
python_version=""
sysconfig_dirs=()
stdlib_lib=""

while read -r version arch abi sha; do
    case "$version" in ''|'#'*) continue ;; esac
    [[ "$wanted_abis" == *" $abi "* ]] || continue
    python_version="$version"
    tarball="$CACHE/python/python-$version-$arch-linux-android.tar.gz"
    fetch "https://www.python.org/ftp/python/$version/$(basename "$tarball")" "$sha" "$tarball"
    prefix="$CACHE/python/$version-$arch/prefix"
    if [ ! -d "$prefix" ]; then
        mkdir -p "$CACHE/python/$version-$arch"
        tar xzf "$tarball" -C "$CACHE/python/$version-$arch"
    fi

    jni="$OUT/jniLibs/$abi"
    mkdir -p "$jni"
    for lib in "${NATIVE_LIBS[@]}"; do cp "$prefix/lib/$lib" "$jni/"; done

    # Extension modules ride along as native libraries (Android extracts only lib*.so);
    # the app links them back under their module names at start-up.
    : >"$OUT/assets/engine/dynload.txt.new"
    for so in "$prefix/lib/python$PY_MINOR/lib-dynload/"*.so; do
        module="$(basename "$so")"; module="${module%%.*}"
        [[ "$module" =~ $SKIP_MODULES ]] && continue
        cp "$so" "$jni/libpyext_$module.so"
        echo "$module" >>"$OUT/assets/engine/dynload.txt.new"
    done
    mv "$OUT/assets/engine/dynload.txt.new" "$OUT/assets/engine/dynload.txt"

    "$TOOLCHAIN/$arch-linux-android$MIN_API-clang" -O2 -fPIE -pie \
        -I "$prefix/include/python$PY_MINOR" "$ROOT/engine/launcher/kzpy.c" \
        -L "$prefix/lib" -lpython$PY_MINOR -o "$jni/libkzpy.so"
    "$TOOLCHAIN/llvm-strip" "$jni/libkzpy.so"

    sysconfig_dirs+=("$prefix/lib/python$PY_MINOR")
    stdlib_lib="$prefix/lib/python$PY_MINOR"
    echo "prepared $abi"
done <"$ROOT/engine/python.lock"

[ -n "$python_version" ] || die "no ABI from '$wanted_abis' found in engine/python.lock"

wheels=()
while read -r url sha; do
    case "$url" in ''|'#'*) continue ;; esac
    wheel="$CACHE/wheels/$(basename "$url")"
    fetch "$url" "$sha" "$wheel"
    wheels+=("$wheel")
done <"$ROOT/engine/requirements.lock"

python3 "$ROOT/tools/build_engine_zips.py" stdlib "$stdlib_lib" \
    "$OUT/assets/engine/python314.zip" "${sysconfig_dirs[@]}"
python3 "$ROOT/tools/build_engine_zips.py" site "$OUT/assets/engine/site.zip" \
    "$ROOT/engine/python/kazetsumi_engine" "${wheels[@]}"

gallery_dl_version="$(sed -n 's/.*gallery_dl-\([0-9.]*\)-py3.*/\1/p' "$ROOT/engine/requirements.lock")"
content_hash="$(cat "$OUT/assets/engine/python314.zip" "$OUT/assets/engine/site.zip" | sha256sum | cut -c1-12)"
cat >"$OUT/assets/engine/manifest.json" <<EOF
{
  "engineVersion": "$python_version-$gallery_dl_version-$content_hash",
  "python": "$python_version",
  "galleryDl": "$gallery_dl_version"
}
EOF
du -sh "$OUT/jniLibs"/* "$OUT/assets/engine"/*.zip
echo "engine $python_version / gallery-dl $gallery_dl_version ready in $OUT"
