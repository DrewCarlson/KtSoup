# Download
[![Maven Central](https://img.shields.io/maven-central/v/org.drewcarlson/ktsoup-core-jvm?label=maven&color=blue)](https://search.maven.org/search?q=g:org.drewcarlson%20a:ktsoup-*)
![Sonatype Nexus (Snapshots)](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fcentral.sonatype.com%2Frepository%2Fmaven-snapshots%2Forg%2Fdrewcarlson%2Fktsoup-core-jvm%2Fmaven-metadata.xml&label=nexus)

![](https://img.shields.io/static/v1?label=&message=Platforms&color=grey)
![](https://img.shields.io/static/v1?label=&message=Js&color=blue)
![](https://img.shields.io/static/v1?label=&message=Jvm&color=blue)
![](https://img.shields.io/static/v1?label=&message=Linux&color=blue)
![](https://img.shields.io/static/v1?label=&message=macOS&color=blue)
![](https://img.shields.io/static/v1?label=&message=Windows&color=blue)
![](https://img.shields.io/static/v1?label=&message=iOS&color=blue)

### Repository

Releases are published to Maven Central and snapshots are published to the Maven Central snapshot repository.
Make sure the required repository is in your build script:

```kotlin
repositories {
    mavenCentral()
    // Or snapshots
    maven("https://central.sonatype.com/repository/maven-snapshots/")
}
```


### Kotlin Gradle Script

```kotlin
dependencies {
    implementation("org.drewcarlson:ktsoup-core:{{ lib_version }}")
    implementation("org.drewcarlson:ktsoup-fs:{{ lib_version }}")
    implementation("org.drewcarlson:ktsoup-ktor:{{ lib_version }}")
}
```

### Version Catalog Toml

```toml
[versions]
ktsoup = "{{ lib_version }}"

[libraries]
ktsoup-core = { module = "org.drewcarlson:ktsoup-core", version.ref = "ktsoup" }
ktsoup-fs = { module = "org.drewcarlson:ktsoup-fs", version.ref = "ktsoup" }
ktsoup-ktor = { module = "org.drewcarlson:ktsoup-ktor", version.ref = "ktsoup" }
```

