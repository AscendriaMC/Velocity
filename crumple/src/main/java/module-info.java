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

/**
 * Minecraft protocol compression and encryption, backed by native libraries where available and
 * pure Java otherwise. Start at {@link io.papermc.crumple.Crumple}.
 */
module io.papermc.crumple {
  requires transitive io.netty.buffer;
  requires static transitive org.checkerframework.checker.qual;

  exports io.papermc.crumple;
  exports io.papermc.crumple.compression;
  exports io.papermc.crumple.encryption;
}
