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
import io.papermc.crumple.encryption.CrumpleCipher;
import io.papermc.crumple.encryption.CrumpleCipherFactory;
import java.security.GeneralSecurityException;
import java.util.Objects;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.ShortBufferException;
import javax.crypto.spec.IvParameterSpec;

/**
 * Implements AES-CFB8 encryption/decryption using {@link Cipher}.
 */
public class JavaCrumpleCipher implements CrumpleCipher {

  /**
   * Factory for the pure Java cipher.
   */
  public static final CrumpleCipherFactory FACTORY = new CrumpleCipherFactory() {
    @Override
    public CrumpleCipher forEncryption(SecretKey key, byte[] iv) throws GeneralSecurityException {
      return new JavaCrumpleCipher(true, key, iv);
    }

    @Override
    public CrumpleCipher forDecryption(SecretKey key, byte[] iv) throws GeneralSecurityException {
      return new JavaCrumpleCipher(false, key, iv);
    }

    @Override
    public BufferPreference bufferPreference() {
      return BufferPreference.HEAP_REQUIRED;
    }
  };

  private final Cipher cipher;
  private boolean disposed = false;

  private JavaCrumpleCipher(boolean encrypt, SecretKey key, byte[] iv)
      throws GeneralSecurityException {
    Objects.requireNonNull(iv, "iv");
    if (key.getEncoded().length != 16) {
      throw new IllegalArgumentException("key not 16 bytes");
    }
    if (iv.length != CrumpleCipherFactory.IV_LENGTH) {
      throw new IllegalArgumentException("IV not " + CrumpleCipherFactory.IV_LENGTH + " bytes");
    }
    this.cipher = Cipher.getInstance("AES/CFB8/NoPadding");
    this.cipher.init(encrypt ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE, key,
        new IvParameterSpec(iv));
  }

  @Override
  public void process(ByteBuf source) {
    ensureNotDisposed();
    if (!source.hasArray()) {
      throw new IllegalArgumentException("No source array");
    }

    int inBytes = source.readableBytes();
    int baseOffset = source.arrayOffset() + source.readerIndex();

    try {
      cipher.update(source.array(), baseOffset, inBytes, source.array(), baseOffset);
    } catch (ShortBufferException ex) {
      /* This _really_ shouldn't happen - AES CFB8 will work in place.
         If you run into this, that means that for whatever reason the Java Runtime has determined
         that the output buffer needs more bytes than the input buffer. When we are working with
         AES-CFB8, the output size is equal to the input size. See the problem? */
      throw new AssertionError("Cipher update did not operate in place and requested a larger "
              + "buffer than the source buffer");
    }
  }

  @Override
  public void close() {
    disposed = true;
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
