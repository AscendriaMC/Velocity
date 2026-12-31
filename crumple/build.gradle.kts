plugins {
    `java-library`
}

dependencies {
    api(libs.netty.buffer)
    compileOnlyApi(libs.checker.qual)
}
