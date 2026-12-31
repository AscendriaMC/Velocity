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

package io.papermc.crumple.internal.compression;

import static io.papermc.crumple.internal.compression.CompressorUtils.ZLIB_BUFFER_SIZE;

import io.netty.buffer.ByteBuf;
import io.papermc.crumple.BufferPreference;
import io.papermc.crumple.compression.CrumpleCompressor;
import io.papermc.crumple.compression.CrumpleCompressorFactory;
import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Implements deflate compression by wrapping {@link Deflater} and {@link Inflater}.
 */
public class JavaCrumpleCompressor implements CrumpleCompressor {

  /**
   * Factory for the pure Java compressor.
   */
  public static final CrumpleCompressorFactory FACTORY = new CrumpleCompressorFactory() {
    @Override
    public CrumpleCompressor create(int level) {
      return new JavaCrumpleCompressor(level);
    }

    @Override
    public BufferPreference bufferPreference() {
      return BufferPreference.DIRECT_PREFERRED;
    }
  };

  private final Deflater deflater;
  private final Inflater inflater;
  private boolean disposed = false;

  private JavaCrumpleCompressor(int level) {
    this.deflater = new Deflater(level);
    this.inflater = new Inflater();
  }

  @Override
  public void inflate(ByteBuf source, ByteBuf destination, int uncompressedSize)
      throws DataFormatException {
    ensureNotDisposed();

    // We (probably) can't nicely deal with >=1 buffer nicely, so let's scream loudly.
    if (source.nioBufferCount() != 1) {
      throw new IllegalArgumentException("source has multiple backing buffers");
    }
    if (destination.nioBufferCount() != 1) {
      throw new IllegalArgumentException("destination has multiple backing buffers");
    }

    final int origIdx = source.readerIndex();
    inflater.setInput(source.nioBuffer());

    int totalProduced = 0;
    try {
      final int readable = source.readableBytes();
      while (!inflater.finished() && inflater.getBytesRead() < readable) {
        if (totalProduced >= uncompressedSize) {
          throw new DataFormatException("Decompressed data exceeds the claimed uncompressed size "
              + "of " + uncompressedSize + " bytes");
        }

        final int remaining = uncompressedSize - totalProduced;
        if (!destination.isWritable()) {
          destination.ensureWritable(Math.min(ZLIB_BUFFER_SIZE, remaining));
        }

        ByteBuffer destNioBuf = destination.nioBuffer(destination.writerIndex(),
            destination.writableBytes());

        // Never let a single inflate step write past the claimed size
        if (destNioBuf.remaining() > remaining) {
          destNioBuf.limit(destNioBuf.position() + remaining);
        }

        int produced = inflater.inflate(destNioBuf);
        if (produced == 0 && !inflater.finished()) {
          // Output space was available yet the inflater made no progress: the stream is truncated
          // or corrupt (this also covers a peer that over-reported the uncompressed size).
          throw new DataFormatException("Received a truncated or malformed deflate stream, "
              + "expected " + uncompressedSize + " bytes");
        }
        totalProduced += produced;
        destination.writerIndex(destination.writerIndex() + produced);
      }

      if (!inflater.finished()) {
        throw new DataFormatException("Received a truncated or malformed deflate stream, expected "
            + uncompressedSize + " bytes");
      }

      source.readerIndex(origIdx + (int) inflater.getBytesRead());
    } finally {
      inflater.reset();
    }
  }

  @Override
  public void deflate(ByteBuf source, ByteBuf destination) throws DataFormatException {
    ensureNotDisposed();
    if (destination.capacity() == 0) {
      throw new IllegalArgumentException("destination has zero capacity");
    }

    // We (probably) can't nicely deal with >=1 buffer nicely, so let's scream loudly.
    if (source.nioBufferCount() != 1) {
      throw new IllegalArgumentException("source has multiple backing buffers");
    }
    if (destination.nioBufferCount() != 1) {
      throw new IllegalArgumentException("destination has multiple backing buffers");
    }

    final int origIdx = source.readerIndex();
    deflater.setInput(source.nioBuffer());
    deflater.finish();

    while (!deflater.finished()) {
      if (!destination.isWritable()) {
        destination.ensureWritable(ZLIB_BUFFER_SIZE);
      }

      ByteBuffer destNioBuf = destination.nioBuffer(destination.writerIndex(),
          destination.writableBytes());
      int produced = deflater.deflate(destNioBuf);
      destination.writerIndex(destination.writerIndex() + produced);
    }

    source.readerIndex(origIdx + (int) deflater.getBytesRead());
    deflater.reset();
  }

  @Override
  public void close() {
    disposed = true;
    deflater.end();
    inflater.end();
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