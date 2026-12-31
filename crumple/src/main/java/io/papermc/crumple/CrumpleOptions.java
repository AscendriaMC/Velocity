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

import java.nio.file.Path;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Options for loading crumple's natives, passed to {@link Crumple#load(CrumpleOptions)}. Start from
 * {@link #defaults()}; the {@code with*} methods return a modified copy, as instances are
 * immutable.
 */
public final class CrumpleOptions {

  private static final CrumpleOptions DEFAULTS = new CrumpleOptions(true, null);

  private final boolean nativesEnabled;
  private final @Nullable Path temporaryDirectory;

  private CrumpleOptions(boolean nativesEnabled, @Nullable Path temporaryDirectory) {
    this.nativesEnabled = nativesEnabled;
    this.temporaryDirectory = temporaryDirectory;
  }

  /**
   * Returns the default options: natives enabled, extracted to the JVM's default temporary
   * directory.
   *
   * @return the default options
   */
  public static CrumpleOptions defaults() {
    return DEFAULTS;
  }

  /**
   * Returns whether native libraries may be loaded at all. When {@code false}, the pure Java
   * implementations are always used. Defaults to {@code true}.
   *
   * @return whether natives are enabled
   */
  public boolean nativesEnabled() {
    return nativesEnabled;
  }

  /**
   * Returns the directory native libraries are extracted to before loading, or {@code null} for
   * the JVM's default temporary directory. Defaults to {@code null}.
   *
   * @return the extraction directory, or {@code null}
   */
  public @Nullable Path temporaryDirectory() {
    return temporaryDirectory;
  }

  /**
   * Returns a copy of these options with natives enabled or disabled.
   *
   * @param nativesEnabled whether native libraries may be loaded
   * @return the new options
   */
  public CrumpleOptions withNativesEnabled(boolean nativesEnabled) {
    return new CrumpleOptions(nativesEnabled, temporaryDirectory);
  }

  /**
   * Returns a copy of these options with a different extraction directory.
   *
   * @param temporaryDirectory an existing directory to extract native libraries to, or
   *     {@code null} for the JVM's default temporary directory
   * @return the new options
   */
  public CrumpleOptions withTemporaryDirectory(@Nullable Path temporaryDirectory) {
    return new CrumpleOptions(nativesEnabled, temporaryDirectory);
  }

  @Override
  public String toString() {
    return "CrumpleOptions[nativesEnabled=" + nativesEnabled
        + ", temporaryDirectory=" + temporaryDirectory + "]";
  }
}
