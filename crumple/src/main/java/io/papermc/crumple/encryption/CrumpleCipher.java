/*
 * Copyright (C) 2018-2023 Velocity Contributors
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

import io.netty.buffer.ByteBuf;
import io.papermc.crumple.CrumpleCodec;

/**
 * An AES-CFB8 cipher that either encrypts or decrypts one direction of a connection, depending on
 * how it was created by a {@link CrumpleCipherFactory}. The cipher is a stream: every call
 * continues where the previous one left off.
 *
 * <p>Buffers passed to {@link #process(ByteBuf)} must match {@link #bufferPreference()}; see
 * {@link io.papermc.crumple.CrumpleBuffers}. An instance is not thread-safe and must be
 * {@link #close() closed} when done to free native memory.
 */
public interface CrumpleCipher extends CrumpleCodec {

  /**
   * Encrypts or decrypts the readable bytes of {@code source} in place. The reader and writer
   * indexes are not changed.
   *
   * @param source the buffer to process
   * @throws IllegalStateException if this cipher is closed
   */
  void process(ByteBuf source);
}
