# Migrating from velocity-native

crumple is velocity-native moved to `io.papermc.crumple`, with an explicit load step. The codecs work the same.

## Dependency

```kotlin
repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    implementation("io.papermc.crumple:crumple:1.0.0")
}
```

Requires Java 25. Netty's `netty-buffer` is an API dependency.

## Load once at startup

velocity-native loaded on first use of `Natives` and read system properties. crumple reads none: call
`Crumple.load` exactly once, before anything else touches it.

```java
CrumpleLoadResult result = Crumple.load(CrumpleOptions.defaults()
    .withNativesEnabled(!Boolean.getBoolean("velocity.natives-disabled"))
    .withTemporaryDirectory(tmpDir)); // null = JVM default; was -Dvelocity.natives-tmpdir
```

Calling `load` twice, or using `Crumple.compress()`/`cipher()` before it, throws `IllegalStateException`.
`result.failures()` lists the native variants that failed to load, and why.

## Renames

Packages: `com.velocitypowered.natives` -> `io.papermc.crumple`.

- `Natives.compress.get()` -> `Crumple.compress().factory()`
- `Natives.cipher.get()` -> `Crumple.cipher().factory()`
- `Natives.*.getLoadedVariant()` -> `Crumple.*().name()`
- `Natives.cipher.get() == JavaVelocityCipher.FACTORY` -> `!Crumple.cipher().isNative()`
- `VelocityCompressor[Factory]` -> `CrumpleCompressor[Factory]` (`.compression`)
- `VelocityCipher[Factory]` -> `CrumpleCipher[Factory]` (`.encryption`)
- `Native`, `Disposable` -> `CrumpleCodec`
- `preferredBufferType()` -> `bufferPreference()`
- `JavaVelocityCompressor`, `LibdeflateVelocityCompressor`, `JavaVelocityCipher`, `NativeVelocityCipher` -> internal (`.internal.*`), not API; use `Crumple.compress()`/`cipher()`
- `MoreByteBufUtils` -> `CrumpleBuffers` (`ensureCompatible`, `preferredBuffer`); these take a codec or `Crumple.cipher()`/`compress()`
- `util.BufferPreference` -> `BufferPreference`

## Compression

`create(level)` takes `Deflater`'s levels everywhere: -1 (default), 0 (none) to 9. libdeflate used to reject 0 and
accept 10-12.

`deflate` throws `IllegalArgumentException` for a destination with zero capacity; libdeflate used to loop forever.

## Cipher key

Keys must be 16 bytes (AES-128). The Java cipher used to accept 24 and 32; it now throws `IllegalArgumentException`,
as the native cipher did.

## Cipher IV

`forEncryption(key)` / `forDecryption(key)` silently used the key as the IV. They are gone: every cipher now
takes its IV explicitly, and crumple has no key-as-IV shortcut.

```java
factory.forEncryption(key, iv); // iv: CrumpleCipherFactory.IV_LENGTH (16) bytes
```

Minecraft 26.3 and earlier use the shared secret as the IV, in both directions. Pass it yourself:

```java
factory.forEncryption(key, key.getEncoded()); // was forEncryption(key)
factory.forDecryption(key, key.getEncoded()); // was forDecryption(key)
```

This is insecure (it reuses the key as the IV, and both directions start in the same cipher state), which is why
it is spelled out at the call site. Only do this where the protocol requires it; Minecraft 26.4 and newer derive
a separate key and IV per direction, so pass those instead.

## Native libraries

Renamed `velocity-*` → `crumple-*`. Nothing to change unless you ship or strip them yourself.
