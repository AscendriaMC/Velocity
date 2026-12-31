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

package io.papermc.crumple.internal.encryption;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.papermc.crumple.Crumple;
import io.papermc.crumple.CrumpleTestSupport;
import org.junit.jupiter.api.Test;

class OpenSslCipherImplTest {

  private static final byte[] AES_KEY = new byte[16];
  private static final byte[] AES_IV = new byte[16];

  @Test
  void nativeRejectsBadArrays() {
    CrumpleTestSupport.load();
    assumeTrue(Crumple.cipher().isNative(), "No native cipher on this host");

    // These would crash the JVM rather than throw if the native code didn't check them itself.
    assertThrows(NullPointerException.class, () -> OpenSslCipherImpl.init(null, AES_IV, true));
    assertThrows(NullPointerException.class, () -> OpenSslCipherImpl.init(AES_KEY, null, true));
    assertThrows(IllegalArgumentException.class,
        () -> OpenSslCipherImpl.init(new byte[15], AES_IV, true));
    assertThrows(IllegalArgumentException.class,
        () -> OpenSslCipherImpl.init(AES_KEY, new byte[17], true));
  }
}
