# MelodySync Android Performance Benchmarks

## 1. Cold-Start & First-Frame Targets
- **Target Device Class:** Mid-range Android 13+ (`60Hz` / `90Hz` / `120Hz`)
- **Cold Start to `StartupSplash` First Frame:** `<= 650 ms`
- **Splash Choreography to Interactive Studio:** `<= 2200 ms`

## 2. Jetpack Compose 60/120fps Frame Timing
- **Screens Covered:** `TunerScreen`, `ChordsScreen` (`AnimatedFretboard` + `LazyVerticalGrid`), `MetronomeScreen`, `TunaAiScreen`, `ProfileScreen`
- **Target Frame Budget:** `<= 16.6 ms` (60fps) / `<= 8.3 ms` (120fps), `0` frozen frames (`> 700 ms`)
- **Verification Command (Connected Device/Emulator):**
  ```powershell
  adb shell dumpsys gfxinfo com.smamove.melodysync framestats
  ```

## 3. Audio DSP & Pitch Detection Latency
- **AcousticGuitarSynth (`AudioTrack` 16-bit PCM, 44.1 kHz):**
  - Buffer write & soft-knee compressor/limiter pass: `< 5 ms` per strum event
  - High-BPM Strumming (`240 BPM`, 16th-note subdivisions): zero audio dropouts or main-thread blocking
- **YinPitchDetector (`AudioRecord` 4096-sample window, 44.1 kHz):**
  - YIN CMNDF + parabolic interpolation on `Dispatchers.IO`: `< 4 ms` per frame
  - UI needle updates throttled safely to display refresh rate
