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

import java.util.List;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Loads {@link Crumple} once for all test classes, since {@link Crumple#load(CrumpleOptions)} may
 * only be called once per JVM.
 */
public final class CrumpleTestSupport {

  private static @Nullable CrumpleLoadResult result;

  private CrumpleTestSupport() {
  }

  /**
   * Loads crumple with the default options, unless a test already did.
   *
   * @return the load result
   */
  public static synchronized CrumpleLoadResult load() {
    if (result == null) {
      result = Crumple.load(CrumpleOptions.defaults());
    }
    return result;
  }

  /**
   * Returns the load failures, for assertion messages.
   *
   * @return the failures
   */
  public static List<CrumpleLoadFailure> failures() {
    return load().failures();
  }
}
