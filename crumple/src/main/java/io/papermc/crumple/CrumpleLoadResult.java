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

import io.papermc.crumple.compression.CrumpleCompressorFactory;
import io.papermc.crumple.encryption.CrumpleCipherFactory;
import java.util.List;

/**
 * What {@link Crumple#load(CrumpleOptions)} loaded.
 */
public final class CrumpleLoadResult {

  private final CrumpleImplementation<CrumpleCompressorFactory> compress;
  private final CrumpleImplementation<CrumpleCipherFactory> cipher;
  private final List<CrumpleLoadFailure> failures;

  CrumpleLoadResult(CrumpleImplementation<CrumpleCompressorFactory> compress,
      CrumpleImplementation<CrumpleCipherFactory> cipher, List<CrumpleLoadFailure> failures) {
    this.compress = compress;
    this.cipher = cipher;
    this.failures = List.copyOf(failures);
  }

  /**
   * Returns the loaded compression implementation, the same instance as
   * {@link Crumple#compress()}.
   *
   * @return the compression implementation
   */
  public CrumpleImplementation<CrumpleCompressorFactory> compress() {
    return compress;
  }

  /**
   * Returns the loaded encryption implementation, the same instance as {@link Crumple#cipher()}.
   *
   * @return the encryption implementation
   */
  public CrumpleImplementation<CrumpleCipherFactory> cipher() {
    return cipher;
  }

  /**
   * Returns the native variants that matched this platform but failed to load, in the order they
   * were tried: compression first, then encryption. Variants for other platforms, and all variants
   * when natives are disabled through {@link CrumpleOptions#nativesEnabled()}, are not tried and
   * not listed.
   *
   * @return an unmodifiable list of failures, empty if every first choice loaded
   */
  public List<CrumpleLoadFailure> failures() {
    return failures;
  }
}
