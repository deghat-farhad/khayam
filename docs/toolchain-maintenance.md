# Android toolchain maintenance

The baseline and proposed versions are listed below. This is a candidate, not a
qualified release: the checks described below must run on this exact source.

| Component | Baseline | Selected | Reason |
| --- | --- | --- | --- |
| Gradle wrapper | 8.14.9 | 8.14.9 | Retained: satisfies AGP 8.13 and KSP minimums, supports Java 21, and is in Kotlin 2.3.21's fully supported range. |
| Android Gradle Plugin | 8.13.2 | 8.13.2 | Retained: supports API 36 and includes R8 8.13.19 with Kotlin 2.3 support; avoids the AGP 9 built-in Kotlin migration. |
| Kotlin Gradle plugin / Compose compiler | 2.2.20 | 2.3.21 | Upgrade together; Kotlin's documented fully supported AGP range now includes 8.13.2. |
| KSP | 2.2.20-2.0.3 | 2.3.15 | Use the independent KSP2 release, whose documented minimums include this Gradle, Kotlin and AGP combination. |
| Hilt plugin / runtime / compiler | 2.57.2 | 2.58 | Upgrade the three together; 2.58 precedes the AGP 9 requirement introduced in 2.59. |

Java 21, compile/target SDK 36 and minSdk 23 remain unchanged. The Gradle
wrapper selects the official `gradle-8.14.9-bin.zip` with SHA-256
`a74b0d619ee5e00f660528209c00d653b176ff2bdd98f449573c5817c74cb8ff`.
Room 2.7.2, Compose BOM and the pinned Compose UI test and Robolectric support
remain unchanged: they are outside this toolchain update. Room and Hilt both
run through KSP, so generated code and Kotlin metadata compatibility need actual
candidate checks; version ranges alone do not prove processor compatibility.

The migration is limited to shared version constants; all Android modules keep
their existing plugin and processor declarations. AGP 9 would require adapting
Android Kotlin plugin/DSL setup while retaining a separate JVM plugin for domain,
so that larger migration is deferred. Hilt 2.59 and later would also require
AGP 9; newer Hilt validation can add migration work. This choice avoids that
major migration but does not establish that the retained versions will remain
supported indefinitely.

Official references (documentation snapshot supplied 2026-12-16):

- [AGP 8.13 compatibility and R8](https://developer.android.com/build/releases/agp-8-13-0-release-notes)
- [Android Kotlin bytecode and R8 support](https://developer.android.com/build/kotlin-support)
- [Kotlin Gradle and AGP compatibility](https://kotlinlang.org/docs/gradle-configure-project.html)
- [AGP built-in Kotlin migration](https://developer.android.com/build/migrate-to-built-in-kotlin)
- [KSP 2.3.15](https://github.com/google/ksp/releases/tag/2.3.15) and [KSP compatibility](https://github.com/google/ksp/blob/main/README.md)
- [Dagger releases](https://github.com/google/dagger/releases) and [Hilt Gradle setup](https://dagger.dev/hilt/gradle-setup)
- [Gradle Java compatibility](https://docs.gradle.org/current/userguide/compatibility.html), [distribution](https://services.gradle.org/distributions/gradle-8.14.9-bin.zip) and [published checksums](https://gradle.org/release-checksums/)

## Verification

The coordinator must run the credential-free offline check on the candidate:

```sh
./gradlew --no-daemon --offline --console=plain --max-workers=2 --rerun-tasks --init-script /review-tools/mockk-agent.init.gradle :domain:test :app:assembleDebug testDebugUnitTest
```

The coordinator also runs Android lint and an unsigned minified release using a
protected external init script, producing deterministic `LINT_RESULT` and
`TOOLCHAIN_RESULT` evidence. Exact invocations and results for those checks are
recorded by the coordinator. No checks have been run in this model process.
An unsigned R8 artifact does not verify production signing; compilation and unit
tests do not verify device behavior, notification delivery or Play delivery.
