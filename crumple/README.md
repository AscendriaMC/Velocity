# crumple

Native implementations of Minecraft protocol compression and encryption, with pure Java fallbacks.
It is used by [Velocity](https://github.com/PaperMC/Velocity) and [Paper](https://github.com/PaperMC/Paper).

Compression is based on [libdeflate](https://github.com/ebiggers/libdeflate), which is wire-compatible with zlib
but significantly faster.

Encryption is based on OpenSSL on Linux. OpenSSL has changed its ABI several times over the years, so a separate
native library is built for each supported ABI: currently OpenSSL 1.1.x and OpenSSL 3.x. On macOS, the
system-provided CommonCrypto library is used instead.

When no native library is available for the current platform, crumple falls back to the JDK's
`java.util.zip` and `javax.crypto` implementations.

## Usage

```java
// Exactly once, at startup, before anything else:
CrumpleLoadResult result = Crumple.load(CrumpleOptions.defaults()
    .withNativesEnabled(true)
    .withTemporaryDirectory(null)); // null = the JVM's default temporary directory

result.compress().name();      // e.g. "libdeflate (Linux x86_64)", for logging
result.cipher().isNative();    // false when the Java fallback is in use
result.failures();             // native variants that failed to load, and why

// Anywhere afterwards:
CrumpleCompressor compressor = Crumple.compress().factory().create(level);
CrumpleCipher encryptor = Crumple.cipher().factory().forEncryption(key, iv);
```

crumple reads no system properties; applications decide whether natives are enabled and pass that in through
`Crumple.load`. The API is the module `io.papermc.crumple` with its packages `io.papermc.crumple`, `.compression`
and `.encryption`; `io.papermc.crumple.internal` is not API and may change in any release.

Migrating from Velocity's `velocity-native`? See [MIGRATING.md](MIGRATING.md).

## Supported Platforms

Native libraries are provided for the following platforms:

- Linux x86_64
- Linux aarch64
- macOS aarch64 (Apple Silicon)

On Linux, the encryption library is provided in two variants, one for OpenSSL 1.1.x and one for OpenSSL 3.x.
The Linux libraries are built in the following environments:

- Ubuntu 20.04: compression, and encryption against OpenSSL 1.1.x
- Ubuntu 22.04: encryption against OpenSSL 3.x
- Alpine 3.24: compression, and encryption against OpenSSL 3.x, for musl libc systems

## Building

The compile scripts expect `JAVA_HOME` to point to a JDK, which provides the JNI headers; the Linux build images
already set it. The built libraries are placed in `src/main/resources/<os>_<arch>/`.

### Linux

Building the Linux libraries requires Docker (or Podman) set up for
[multi-platform builds](https://docs.docker.com/build/building/multi-platform/). To build all Linux libraries, run:

```bash
./build-support/build-all-linux-natives.sh
```

This builds every Linux variant listed above, for both x86_64 and aarch64. Docker is used by default; set
`CONTAINER_ENGINE=podman` to use Podman instead, or `ARCHS=x86_64` (space-separated) to build only those
architectures.

### macOS

Building on macOS requires `cmake`, which can be installed using Homebrew:

```bash
brew install cmake
```

Then run:

```bash
./build-support/compile-macos.sh
```

This builds the libraries for the host architecture. Only aarch64 is currently built and tested.

### Other platforms

On other Unix-like systems, the individual Linux build scripts can be used as a starting point:

- `build-support/compile-linux-compress.sh`
- `build-support/compile-linux-crypto.sh`

These require a C toolchain, `cmake` and the OpenSSL development headers, and may need to be adapted to the
target system.

### Verifying the packaged jar

`./gradlew nativeTestBundle`, then `./build-support/verify-natives.sh <focal|jammy|alpine|macos>`, checks that the
packaged jar loads the right native variant in each target environment (for the Ubuntu ones, `JAVA_HOME` must be a
JDK built for an older glibc, such as Zulu). To fail the build when natives are missing, pass
`-Pcrumple.requireNatives=all` (or one platform, such as `linux_x86_64`); publishing requires `=all`.

## Continuous integration and publishing

`.github/workflows/publish.yml` builds each platform's natives on a [Namespace](https://namespace.so) runner of that
platform, packages them into one jar and checks it with `verify-natives.sh` before publishing. Pushes to `main`
publish `-SNAPSHOT` versions and published GitHub releases publish signed releases.

## License

crumple is licensed under the GNU General Public License v3.0 or later. See [LICENSE](LICENSE).

crumple started out as the `velocity-native` module of [Velocity](https://github.com/PaperMC/Velocity), imported from
[PaperMC/Velocity@e9292c9f](https://github.com/PaperMC/Velocity/tree/e9292c9f/native). Code from that import is
copyright Velocity Contributors; its full history is in the
[Velocity repository](https://github.com/PaperMC/Velocity/commits/e9292c9f/native). New files and changes made in
crumple are copyright PaperMC Contributors.
