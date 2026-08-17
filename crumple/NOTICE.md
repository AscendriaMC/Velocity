# crumple, vendored

Source: https://github.com/PaperMC/crumple, tag `v1.0.0`
(`3c88d8541e5cc83750deafc63b544eacfda9bd73`). License: GPL-3.0-or-later, see `LICENSE`.

The libraries in `src/main/resources` come from the published `io.papermc.crumple:crumple:1.0.0` jar
(sha256 `b02aa111a3e002afcc1dcb778e81af72b355f5bd9dbd371bbfa0fd27a407da8a`). crumple builds them in
CI and does not commit them.

Changed: `Crumple.java` tries mccrypt (`<platform>/mccrypt.{so,dylib}`, see `../mccrypt`) before
crumple's own ciphers. Those three libraries are ours, not crumple's. `BatchingCrumpleCipher` and
`CrumpleCipherBatch` are added, and `NativeCrumpleCipher` and `OpenSslCipherImpl` have the methods
they need.

Left out: the gradle wrapper and settings, CI workflows, publishing, the checkstyle config
(identical to Velocity's) and the packaged-jar check (`src/nativeTest`,
`build-support/verify-natives.sh`). `build.gradle.kts` is replaced by one for this build.
`README.md` and `MIGRATING.md` are unmodified and still describe the parts left out.
