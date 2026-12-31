/*
 * Copyright (C) 2018-2021 Velocity Contributors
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

package io.papermc.crumple.compression;

import io.netty.buffer.ByteBuf;
import io.papermc.crumple.CrumpleCodec;
import java.util.zip.DataFormatException;

/**
 * Compresses and decompresses zlib streams, as used by the Minecraft protocol. Created by a
 * {@link CrumpleCompressorFactory}.
 *
 * <p>Both buffers passed to a call must match {@link #bufferPreference()}; see
 * {@link io.papermc.crumple.CrumpleBuffers}. An instance is not thread-safe, may be reused
 * for any number of calls, and must be {@link #close() closed} when done to free native memory.
 */
public interface CrumpleCompressor extends CrumpleCodec {

  /**
   * Decompresses all readable bytes of {@code source}, which must be one complete zlib stream, and
   * writes exactly {@code uncompressedSize} bytes to {@code destination}, growing it if needed and
   * advancing its writer index. The reader index of {@code source} may or may not be advanced.
   *
   * @param source the compressed data
   * @param destination the buffer to write the decompressed data to
   * @param uncompressedSize the exact size of the decompressed data
   * @throws DataFormatException if the data is malformed or its decompressed size is not exactly
   *     {@code uncompressedSize}
   * @throws IllegalStateException if this compressor is closed
   */
  void inflate(ByteBuf source, ByteBuf destination, int uncompressedSize)
      throws DataFormatException;

  /**
   * Compresses all readable bytes of {@code source} into one complete zlib stream, written to
   * {@code destination}, growing it if needed and advancing its writer index. The reader index of
   * {@code source} may or may not be advanced.
   *
   * <p>{@code destination} must have a non-zero capacity, as it may be grown by doubling it.
   *
   * @param source the data to compress
   * @param destination the buffer to write the compressed data to, with a non-zero capacity
   * @throws DataFormatException if compression fails
   * @throws IllegalArgumentException if {@code destination} has a capacity of zero
   * @throws IllegalStateException if this compressor is closed
   */
  void deflate(ByteBuf source, ByteBuf destination) throws DataFormatException;
}
