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
 * A native library variant that matched this platform but failed to load during
 * {@link Crumple#load(CrumpleOptions)}, after which crumple moved on to the next variant.
 *
 * <p>A failure is not always a problem: on a host with OpenSSL 1.1.x, the OpenSSL 3.x.x variant is
 * tried and fails before the OpenSSL 1.1.x one loads. It is worth logging when the loaded
 * implementation of a feature is not {@link CrumpleImplementation#isNative() native}.
 */
public final class CrumpleLoadFailure {

  private final Feature feature;
  private final String variant;
  private final Exception cause;

  CrumpleLoadFailure(Feature feature, String variant, Exception cause) {
    this.feature = feature;
    this.variant = variant;
    this.cause = cause;
  }

  /**
   * Returns the feature the variant belongs to.
   *
   * @return the feature
   */
  public Feature feature() {
    return feature;
  }

  /**
   * Returns the variant name, in the same format as {@link CrumpleImplementation#name()}.
   *
   * @return the variant name
   */
  public String variant() {
    return variant;
  }

  /**
   * Returns why the variant failed to load.
   *
   * @return the cause
   */
  public Exception cause() {
    return cause;
  }

  @Override
  public String toString() {
    return feature + " variant " + variant + ": " + cause;
  }

  /**
   * A crumple feature.
   */
  public enum Feature {
    /**
     * Compression, {@link Crumple#compress()}.
     */
    COMPRESSION,
    /**
     * Encryption, {@link Crumple#cipher()}.
     */
    ENCRYPTION
  }
}
