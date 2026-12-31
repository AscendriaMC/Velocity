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

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;

/**
 * Helpers to get Netty buffers that match a {@link BufferPreferring#bufferPreference()}: pass the
 * codec itself, or {@code Crumple.cipher()} / {@code Crumple.compress()} when there is no codec at
 * hand. Both give the same result for codecs created by the loaded implementation.
 */
public final class CrumpleBuffers {

  private CrumpleBuffers() {
    throw new AssertionError();
  }

  /**
   * Returns a buffer with the readable bytes of {@code buf} that {@code target} can process: either
   * {@code buf} itself, retained, or a copy in a buffer of the kind {@code target} requires. Either way,
   * the caller must {@link ByteBuf#release() release} the returned buffer and still owns its
   * reference to {@code buf}.
   *
   * @param alloc the allocator for a copy, if one is needed
   * @param target the codec, factory or implementation the buffer is for
   * @param buf the buffer to make compatible
   * @return a buffer compatible with {@code target}
   */
  public static ByteBuf ensureCompatible(ByteBufAllocator alloc, BufferPreferring target,
      ByteBuf buf) {
    if (isCompatible(target, buf)) {
      return buf.retain();
    }

    // It's not, so we must make a copy.
    ByteBuf newBuf = preferredBuffer(alloc, target, buf.readableBytes());
    newBuf.writeBytes(buf);
    return newBuf;
  }

  private static boolean isCompatible(BufferPreferring target, ByteBuf buf) {
    BufferPreference preferred = target.bufferPreference();
    return switch (preferred) {
      case DIRECT_PREFERRED, HEAP_PREFERRED ->
          // The target prefers this type, but doesn't strictly require we provide it.
          true;
      case DIRECT_REQUIRED -> buf.hasMemoryAddress();
      case HEAP_REQUIRED -> buf.hasArray();
    };
  }

  /**
   * Allocates a new, empty buffer of the kind {@code target} performs best with.
   *
   * @param alloc the allocator to use
   * @param target the codec, factory or implementation the buffer is for
   * @param initialCapacity the initial capacity of the buffer
   * @return a new buffer, to be released by the caller
   */
  public static ByteBuf preferredBuffer(ByteBufAllocator alloc, BufferPreferring target,
      int initialCapacity) {
    return switch (target.bufferPreference()) {
      case HEAP_REQUIRED, HEAP_PREFERRED -> alloc.heapBuffer(initialCapacity);
      case DIRECT_PREFERRED, DIRECT_REQUIRED -> alloc.directBuffer(initialCapacity);
    };
  }
}
