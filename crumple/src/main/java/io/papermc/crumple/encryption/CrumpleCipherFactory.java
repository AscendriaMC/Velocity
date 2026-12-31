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

package io.papermc.crumple.encryption;

import io.papermc.crumple.BufferPreferring;
import java.security.GeneralSecurityException;
import javax.crypto.SecretKey;

/**
 * Creates {@link CrumpleCipher}s. Obtain one with {@code Crumple.cipher().factory()}. Its
 * {@link #bufferPreference()} is that of every cipher it creates. Thread-safe.
 */
public interface CrumpleCipherFactory extends BufferPreferring {

  /**
   * The length of the AES-CFB8 initialization vector, in bytes.
   */
  int IV_LENGTH = 16;

  /**
   * Creates an encrypting cipher.
   *
   * <p>Minecraft 26.4 and newer derive a separate key and IV for each direction: pass those.
   * Minecraft 26.3 and older use the shared secret as the IV, in both directions: pass
   * {@code forEncryption(key, key.getEncoded())}. That reuses the key as the IV and starts both
   * directions in the same cipher state, so it is insecure; only use it where the protocol
   * requires it.
   *
   * @param key the 16-byte AES-128 key
   * @param iv the {@value #IV_LENGTH}-byte IV
   * @return the cipher
   * @throws IllegalArgumentException if {@code key} or {@code iv} is not 16 bytes
   * @throws GeneralSecurityException if the cipher can't be initialized
   */
  CrumpleCipher forEncryption(SecretKey key, byte[] iv) throws GeneralSecurityException;

  /**
   * Creates a decrypting cipher.
   *
   * <p>Minecraft 26.4 and newer derive a separate key and IV for each direction: pass those.
   * Minecraft 26.3 and older use the shared secret as the IV, in both directions: pass
   * {@code forDecryption(key, key.getEncoded())}. That reuses the key as the IV and starts both
   * directions in the same cipher state, so it is insecure; only use it where the protocol
   * requires it.
   *
   * @param key the 16-byte AES-128 key
   * @param iv the {@value #IV_LENGTH}-byte IV
   * @return the cipher
   * @throws IllegalArgumentException if {@code key} or {@code iv} is not 16 bytes
   * @throws GeneralSecurityException if the cipher can't be initialized
   */
  CrumpleCipher forDecryption(SecretKey key, byte[] iv) throws GeneralSecurityException;
}
