/*
 * Copyright (C) 2018-2023 Velocity Contributors
 * Copyright (C) 2026 PaperMC Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.papermc.crumple;

import io.papermc.crumple.CrumpleImplementation.Variant;
import io.papermc.crumple.CrumpleLoadFailure.Feature;
import io.papermc.crumple.compression.CrumpleCompressorFactory;
import io.papermc.crumple.encryption.CrumpleCipherFactory;
import io.papermc.crumple.internal.compression.JavaCrumpleCompressor;
import io.papermc.crumple.internal.compression.LibdeflateCrumpleCompressor;
import io.papermc.crumple.internal.encryption.JavaCrumpleCipher;
import io.papermc.crumple.internal.encryption.NativeCrumpleCipher;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Entry point to crumple: Minecraft protocol compression and encryption, backed by native
 * libraries where available and pure Java otherwise.
 *
 * <p>Call {@link #load(CrumpleOptions)} exactly once, at startup, before anything else. It loads
 * both features and is the only place load failures are reported. Natives stay loaded for the
 * lifetime of the JVM, because a loaded native library cannot be unloaded. All methods are
 * thread-safe.
 */
public final class Crumple {

  private static final State STATE = new State();

  private Crumple() {
    throw new AssertionError();
  }

  /**
   * Loads compression and encryption for this platform. For each feature, the native variants for
   * this platform are tried in order, falling back to pure Java.
   *
   * @param options how to load natives; {@link CrumpleOptions#defaults()} if unsure
   * @return what was loaded, and why any native variants failed to load
   * @throws IllegalStateException if crumple is already loaded
   */
  public static CrumpleLoadResult load(CrumpleOptions options) {
    return STATE.load(options);
  }

  /**
   * Returns the loaded compression implementation.
   *
   * @return the compression implementation
   * @throws IllegalStateException if {@link #load(CrumpleOptions)} was not called yet
   */
  public static CrumpleImplementation<CrumpleCompressorFactory> compress() {
    return STATE.result().compress();
  }

  /**
   * Returns the loaded encryption implementation.
   *
   * @return the encryption implementation
   * @throws IllegalStateException if {@link #load(CrumpleOptions)} was not called yet
   */
  public static CrumpleImplementation<CrumpleCipherFactory> cipher() {
    return STATE.result().cipher();
  }

  /**
   * The load-once state behind {@link Crumple}; separate so tests can use a fresh one.
   */
  static final class State {

    private volatile @Nullable CrumpleLoadResult result;

    synchronized CrumpleLoadResult load(CrumpleOptions options) {
      Objects.requireNonNull(options, "options");
      if (result != null) {
        throw new IllegalStateException("crumple is already loaded; Crumple.load() may only be"
            + " called once per JVM");
      }
      CrumpleLoadResult loaded = loadAll(options);
      result = loaded;
      return loaded;
    }

    CrumpleLoadResult result() {
      CrumpleLoadResult loaded = result;
      if (loaded == null) {
        throw new IllegalStateException("crumple is not loaded; call Crumple.load() first");
      }
      return loaded;
    }
  }

  static CrumpleLoadResult loadAll(CrumpleOptions options) {
    List<CrumpleLoadFailure> failures = new ArrayList<>();
    CrumpleImplementation<CrumpleCompressorFactory> compress =
        CrumpleImplementation.select(Feature.COMPRESSION, compressVariants(options), failures);
    CrumpleImplementation<CrumpleCipherFactory> cipher =
        CrumpleImplementation.select(Feature.ENCRYPTION, cipherVariants(options), failures);
    return new CrumpleLoadResult(compress, cipher, failures);
  }

  private static List<Variant<CrumpleCompressorFactory>> compressVariants(
      CrumpleOptions options) {
    @Nullable Path tmpDir = options.temporaryDirectory();
    return List.of(
        Variant.ofNative(when(options, NativeConstraints.LINUX_X86_64),
            copyAndLoadNative("/linux_x86_64/crumple-compress.so", tmpDir),
            "libdeflate (Linux x86_64)",
            LibdeflateCrumpleCompressor.FACTORY), // compiled with Ubuntu 20.04
        Variant.ofNative(when(options, NativeConstraints.LINUX_X86_64_MUSL),
            copyAndLoadNative("/linux_x86_64/crumple-compress-musl.so", tmpDir),
            "libdeflate (Linux x86_64, musl)",
            LibdeflateCrumpleCompressor.FACTORY), // compiled with Alpine

        Variant.ofNative(when(options, NativeConstraints.LINUX_AARCH64),
            copyAndLoadNative("/linux_aarch64/crumple-compress.so", tmpDir),
            "libdeflate (Linux aarch64)",
            LibdeflateCrumpleCompressor.FACTORY), // compiled with Ubuntu 20.04
        Variant.ofNative(when(options, NativeConstraints.LINUX_AARCH64_MUSL),
            copyAndLoadNative("/linux_aarch64/crumple-compress-musl.so", tmpDir),
            "libdeflate (Linux aarch64, musl)",
            LibdeflateCrumpleCompressor.FACTORY), // compiled with Alpine

        Variant.ofNative(when(options, NativeConstraints.MACOS_AARCH64),
            copyAndLoadNative("/macos_arm64/crumple-compress.dylib", tmpDir),
            "libdeflate (macOS ARM64 / Apple Silicon)",
            LibdeflateCrumpleCompressor.FACTORY),

        Variant.ofJava(JavaCrumpleCompressor.FACTORY)
    );
  }

  private static List<Variant<CrumpleCipherFactory>> cipherVariants(CrumpleOptions options) {
    @Nullable Path tmpDir = options.temporaryDirectory();
    return List.of(
        Variant.ofNative(when(options, NativeConstraints.LINUX_X86_64),
            copyAndLoadNative("/linux_x86_64/mccrypt.so", tmpDir), // see mccrypt/
            "mccrypt (Linux x86_64)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.LINUX_X86_64),
            copyAndLoadNative("/linux_x86_64/crumple-cipher-ossl30x.so", tmpDir), // Ubuntu 22.04
            "OpenSSL 3.x.x (Linux x86_64)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.LINUX_X86_64),
            copyAndLoadNative("/linux_x86_64/crumple-cipher-ossl11x.so", tmpDir), // Ubuntu 20.04
            "OpenSSL 1.1.x (Linux x86_64)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.LINUX_X86_64_MUSL),
            copyAndLoadNative("/linux_x86_64/crumple-cipher-ossl30x-musl.so", tmpDir), // Alpine
            "OpenSSL 3.x.x (Linux x86_64, musl)", NativeCrumpleCipher.FACTORY),

        Variant.ofNative(when(options, NativeConstraints.LINUX_AARCH64),
            copyAndLoadNative("/linux_aarch64/mccrypt.so", tmpDir), // see mccrypt/
            "mccrypt (Linux aarch64)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.LINUX_AARCH64),
            copyAndLoadNative("/linux_aarch64/crumple-cipher-ossl30x.so", tmpDir), // Ubuntu 22.04
            "OpenSSL 3.x.x (Linux aarch64)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.LINUX_AARCH64),
            copyAndLoadNative("/linux_aarch64/crumple-cipher-ossl11x.so", tmpDir), // Ubuntu 20.04
            "OpenSSL 1.1.x (Linux aarch64)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.LINUX_AARCH64_MUSL),
            copyAndLoadNative("/linux_aarch64/crumple-cipher-ossl30x-musl.so", tmpDir), // Alpine
            "OpenSSL 3.x.x (Linux aarch64, musl)", NativeCrumpleCipher.FACTORY),

        Variant.ofNative(when(options, NativeConstraints.MACOS_AARCH64),
            copyAndLoadNative("/macos_arm64/mccrypt.dylib", tmpDir), // see mccrypt/
            "mccrypt (macOS ARM64 / Apple Silicon)", NativeCrumpleCipher.FACTORY),
        Variant.ofNative(when(options, NativeConstraints.MACOS_AARCH64),
            copyAndLoadNative("/macos_arm64/crumple-cipher.dylib", tmpDir),
            "CommonCrypto (macOS ARM64 / Apple Silicon)", NativeCrumpleCipher.FACTORY),

        Variant.ofJava(JavaCrumpleCipher.FACTORY)
    );
  }

  private static BooleanSupplier when(CrumpleOptions options, BooleanSupplier platform) {
    return options.nativesEnabled() ? platform : () -> false;
  }

  private static Runnable copyAndLoadNative(String path, @Nullable Path tmpDir) {
    return () -> {
      try {
        InputStream nativeLib = Crumple.class.getResourceAsStream(path);
        if (nativeLib == null) {
          throw new IllegalStateException("Native library " + path + " not found.");
        }

        Path tempFile = createTemporaryNativeFile(tmpDir, path.substring(path.lastIndexOf('.')));
        try (nativeLib) {
          Files.copy(nativeLib, tempFile, StandardCopyOption.REPLACE_EXISTING);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
          try {
            Files.deleteIfExists(tempFile);
          } catch (IOException ignored) {
            // Well, it doesn't matter...
          }
        }));

        try {
          System.load(tempFile.toAbsolutePath().toString());
        } catch (UnsatisfiedLinkError e) {
          throw new NativeSetupException("Unable to load native " + tempFile.toAbsolutePath(), e);
        }
      } catch (IOException e) {
        throw new NativeSetupException("Unable to copy natives", e);
      }
    };
  }

  private static Path createTemporaryNativeFile(@Nullable Path tmpDir, String ext)
      throws IOException {
    if (tmpDir != null) {
      return Files.createTempFile(tmpDir, "native-", ext);
    } else {
      return Files.createTempFile("native-", ext);
    }
  }
}
