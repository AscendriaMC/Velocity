/*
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
 * Something with a {@link BufferPreference}: a codec, its factory, or a loaded
 * {@link CrumpleImplementation}. Pass any of them to {@link CrumpleBuffers} to get a matching
 * buffer.
 */
public interface BufferPreferring {

  /**
   * Returns which kind of Netty buffer this needs or performs best with. A codec, the factory that
   * created it and the {@link CrumpleImplementation} holding that factory all return the same
   * value.
   *
   * @return the buffer preference
   */
  BufferPreference bufferPreference();
}
