#!/usr/bin/env bash
# Build mccrypt and install it as velocity-natives' cipher library.
#
# The loader in Natives.java tries "/<platform>/velocity-cipher.so" *first* and
# falls through to the OpenSSL-built variants if it fails to load, so installing
# under that name needs no Java changes and leaves the old path as a safety net.
#
#   ./build-native.sh          host only
#   ./build-native.sh all      host + Linux x86_64/aarch64 (zig as the linker)
#
# Linux artifacts are cross-built against glibc 2.17 so they run anywhere the
# OpenSSL ones did; upstream builds theirs on Ubuntu 20.04 for the same reason.
#
# Linux slots link through bzl/zig-wrapper.sh, the same filter the buck2 build
# uses. zig 0.16 rejects -Wl,--fix-cortex-a53-843419, which rustc adds to every
# aarch64 link and cargo-zigbuild 0.20 passes through.
set -euo pipefail

cd "$(dirname "$0")"
RES="../native/src/main/resources"
GLIBC=2.17
ZIG_WRAPPER="$(cd ../bzl && pwd)/zig-wrapper.sh"
shims=$(mktemp -d)
trap 'rm -rf "$shims"' EXIT

# A linker for cargo that runs `zig cc -target <zig-target>` through the wrapper.
zig_linker() { # <zig-target>
  local shim="$shims/cc-$1"
  printf '#!/usr/bin/env bash\nexec %q zig cc -target %q "$@"\n' "$ZIG_WRAPPER" "$1" > "$shim"
  chmod +x "$shim"
  echo "$shim"
}

build() { # <rust-target> <artifact> <dest-dir> <dest-name> [zig-target]
  local target=$1 artifact=$2 dir=$3 name=$4 zig_target=${5:-}
  if [[ -n $zig_target ]]; then
    local var
    var="CARGO_TARGET_$(tr 'a-z-' 'A-Z_' <<<"$target")_LINKER"
    env "$var=$(zig_linker "$zig_target")" cargo build --profile dist --target "$target"
  else
    cargo build --profile dist --target "$target"
  fi
  mkdir -p "$RES/$dir"
  cp "target/$target/dist/$artifact" "$RES/$dir/$name"
  echo "  -> $RES/$dir/$name"
}

linux_x86_64()  { build x86_64-unknown-linux-gnu  libmccrypt.so linux_x86_64  velocity-cipher.so "x86_64-linux-gnu.$GLIBC"; }
linux_aarch64() { build aarch64-unknown-linux-gnu libmccrypt.so linux_aarch64 velocity-cipher.so "aarch64-linux-gnu.$GLIBC"; }

host_target=$(rustc -vV | awk '/^host:/ {print $2}')
# NB: the resource directory is "macos_arm64", not "macos_aarch64" — it follows
# `uname -m` on macOS, not the Rust triple. Getting this wrong is silent: the
# loader just falls through to the next variant.
case "$host_target" in
  aarch64-apple-darwin) build "$host_target" libmccrypt.dylib macos_arm64 velocity-cipher.dylib ;;
  x86_64-unknown-linux-gnu)  linux_x86_64 ;;
  aarch64-unknown-linux-gnu) linux_aarch64 ;;
  *) echo "unsupported host $host_target" >&2; exit 1 ;;
esac

if [[ "${1:-}" == "all" ]]; then
  [[ $host_target == x86_64-unknown-linux-gnu ]] || linux_x86_64
  [[ $host_target == aarch64-unknown-linux-gnu ]] || linux_aarch64
  # musl deliberately not installed: NativeConstraints routes musl hosts only to
  # the "-ossl30x-musl" names, so shipping there means either clobbering an
  # OpenSSL-named file or adding a variant in Natives.java. Left for later.
fi
