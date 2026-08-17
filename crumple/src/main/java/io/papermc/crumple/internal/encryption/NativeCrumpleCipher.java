/*
 * Copyright (C) 2018-2026 Velocity Contributors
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

package io.papermc.crumple.internal.encryption;

import io.netty.buffer.ByteBuf;
import io.papermc.crumple.BufferPreference;
import io.papermc.crumple.encryption.BatchingCrumpleCipher;
import io.papermc.crumple.encryption.CrumpleCipher;
import io.papermc.crumple.encryption.CrumpleCipherFactory;
import java.security.GeneralSecurityException;
import java.util.Objects;
import javax.crypto.SecretKey;

/**
 * Implements AES-CFB8 encryption/decryption using a native library.
 */
public class NativeCrumpleCipher implements BatchingCrumpleCipher {

  /**
   * Factory for the native cipher; only usable once its native library is loaded.
   */
  public static final CrumpleCipherFactory FACTORY = new CrumpleCipherFactory() {
    @Override
    public CrumpleCipher forEncryption(SecretKey key, byte[] iv) throws GeneralSecurityException {
      return new NativeCrumpleCipher(true, key, iv);
    }

    @Override
    public CrumpleCipher forDecryption(SecretKey key, byte[] iv) throws GeneralSecurityException {
      return new NativeCrumpleCipher(false, key, iv);
    }

    @Override
    public BufferPreference bufferPreference() {
      return BufferPreference.DIRECT_REQUIRED;
    }
  };
  private final long ctx;
  private boolean disposed = false;

  private NativeCrumpleCipher(boolean encrypt, SecretKey key, byte[] iv)
      throws GeneralSecurityException {
    this.ctx = OpenSslCipherImpl.init(key.getEncoded(), Objects.requireNonNull(iv, "iv"), encrypt);
  }

  @Override
  public void process(ByteBuf source) {
    ensureNotDisposed();

    long base = source.memoryAddress() + source.readerIndex();
    int len = source.readableBytes();

    OpenSslCipherImpl.process(ctx, base, len, base);
  }

  @Override
  public void close() {
    if (!disposed) {
      OpenSslCipherImpl.free(ctx);
    }
    disposed = true;
  }

  @Override
  public long nativeHandle() {
    ensureNotDisposed();
    return ctx;
  }

  private void ensureNotDisposed() {
    if (disposed) {
      throw new IllegalStateException("Object already disposed");
    }
  }

  @Override
  public BufferPreference bufferPreference() {
    return FACTORY.bufferPreference();
  }
}
