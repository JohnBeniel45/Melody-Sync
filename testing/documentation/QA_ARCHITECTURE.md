# MelodySync Android QA Architecture

## 1. Scope & Isolation Policy
All automated tests, security scanners, performance scripts, test-case workbooks, and QA documentation live strictly inside `testing/` and `.github/workflows/`. Production source files under `app/src/main/`, `app/google-services.json`, and `local.properties` remain untouched.

## 2. Test Layers
1. **Unit & Validation Layer (`testing/mobile/`):**
   - Executed via `./gradlew testDebugUnitTest` (wired via `sourceSets["test"].java.srcDir("../testing/mobile")`).
   - Covers `InputValidator`, `ChordData` (~252 voicings across 12 chromatic roots), `SkillLevel`, and `YinPitchDetector` frequency/pitch math.
2. **Static Security Layer (`testing/security/`):**
   - `run-mobile-security-checks.mjs`: verifies `.gitignore` exclusions, `AndroidManifest.xml` minimal permissions, zero hardcoded secrets in Kotlin sources, and pinned Gradle dependencies.
   - `mobsf-config.json`: configuration for MobSF static APK analysis.
3. **Performance Layer (`testing/performance/`):**
   - `android-benchmarks.md`: cold-start, 120fps Compose `gfxinfo` frame budgets, and YIN/AudioTrack DSP latency targets.
   - `k6-mobile-api-load.js`: gradual ramp-up load test script.
4. **Test Case Management (`testing/test-cases/`):**
   - `Complete_Software_Testing_Suite.xlsx`: 1,200 test cases across 4 execution sheets (`Mobile`, `Web`, `Security`, `Performance`) plus a formula-driven `Summary Dashboard`.
