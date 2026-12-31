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

/**
 * Base interface of crumple's compressors and ciphers: objects that may hold native memory and
 * have requirements on the Netty buffers they process.
 */
public interface CrumpleCodec extends BufferPreferring, AutoCloseable {

  /**
   * Frees this codec's resources. Not closing a codec leaks native memory. After this call, the
   * processing methods throw {@link IllegalStateException}. Calling it more than once has no effect.
   */
  @Override
  void close();
}
