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

import io.papermc.crumple.CrumpleLoadFailure.Feature;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * The implementation of a crumple feature (compression or encryption) that was loaded for this
 * platform: either a native library or the pure Java fallback. Obtained from
 * {@link Crumple#compress()} and {@link Crumple#cipher()}. Its {@link #bufferPreference()} is
 * that of its factory and of every codec the factory creates.
 *
 * @param <T> the factory type of the feature
 */
public final class CrumpleImplementation<T extends BufferPreferring> implements BufferPreferring {

  private final T factory;
  private final String name;
  private final boolean isNative;

  private CrumpleImplementation(Variant<T> variant) {
    this.factory = variant.factory;
    this.name = variant.name;
    this.isNative = variant.isNative;
  }

  /**
   * Tries {@code variants} in order and returns the first one that is available and sets up,
   * adding a failure to {@code failures} for each available variant whose setup throws.
   */
  static <T extends BufferPreferring> CrumpleImplementation<T> select(Feature feature, List<Variant<T>> variants,
      List<CrumpleLoadFailure> failures) {
    for (Variant<T> variant : variants) {
      if (!variant.available.getAsBoolean()) {
        continue;
      }
      try {
        variant.setup.run();
        return new CrumpleImplementation<>(variant);
      } catch (Exception e) {
        failures.add(new CrumpleLoadFailure(feature, variant.name, e));
      }
    }
    throw new IllegalStateException("No " + feature + " variant could be loaded; "
        + "the Java fallback is missing");
  }

  /**
   * Returns the factory of the loaded implementation. Always the same instance.
   *
   * @return the factory
   */
  public T factory() {
    return factory;
  }

  /**
   * Returns a human-readable name of the loaded implementation, for logging, such as
   * {@code "libdeflate (Linux x86_64)"}, {@code "OpenSSL 3.x.x (Linux x86_64)"} or {@code "Java"}.
   * The exact text is not part of the API; use {@link #isNative()} to branch on it.
   *
   * @return the implementation name
   */
  public String name() {
    return name;
  }

  /**
   * Returns whether a native library was loaded, as opposed to the pure Java fallback.
   *
   * @return {@code true} if the loaded implementation is native
   */
  public boolean isNative() {
    return isNative;
  }

  /**
   * Returns the buffer preference of the loaded implementation: that of its {@link #factory()}.
   *
   * @return the buffer preference
   */
  @Override
  public BufferPreference bufferPreference() {
    return factory.bufferPreference();
  }

  static final class Variant<T> {

    private final BooleanSupplier available;
    private final Runnable setup;
    private final String name;
    private final T factory;
    private final boolean isNative;

    private Variant(BooleanSupplier available, Runnable setup, String name, T factory,
        boolean isNative) {
      this.available = available;
      this.setup = setup;
      this.name = name;
      this.factory = factory;
      this.isNative = isNative;
    }

    /**
     * A native variant, tried when {@code available} is true; {@code setup} loads the library and
     * throws if that fails.
     */
    static <T> Variant<T> ofNative(BooleanSupplier available, Runnable setup, String name,
        T factory) {
      return new Variant<>(available, setup, name, factory, true);
    }

    /**
     * The pure Java fallback, always available.
     */
    static <T> Variant<T> ofJava(T factory) {
      return new Variant<>(() -> true, () -> { }, "Java", factory, false);
    }
  }
}
