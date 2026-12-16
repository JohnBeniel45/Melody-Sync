# MelodySync Android QA & Automation Suite

Isolated QA, security, performance, and test-management framework for the **MelodySync Android** app.

## Directory Layout
- `testing/mobile/` — JUnit4 Kotlin unit tests (`InputValidatorTest`, `ChordDataAndSkillLevelTest`, `YinPitchDetectorMathTest`)
- `testing/security/` — Static security check script (`run-mobile-security-checks.mjs`) and `mobsf-config.json`
- `testing/performance/` — Android performance benchmarks (`android-benchmarks.md`) and `k6-mobile-api-load.js`
- `testing/test-cases/` — `Complete_Software_Testing_Suite.xlsx` (1,200 test cases)
- `testing/test-data/` — Shared JSON fixtures (`sample-progressions.json`)
- `testing/documentation/` — `QA_ARCHITECTURE.md`

## Running Tests Locally (Windows PowerShell)
```powershell
# Run isolated JUnit4 mobile unit tests
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug

# Run static security & hygiene checks
node testing/security/run-mobile-security-checks.mjs
```

## Running on Linux / GitHub Actions
```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
node testing/security/run-mobile-security-checks.mjs
```
