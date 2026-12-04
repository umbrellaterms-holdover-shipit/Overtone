# Overtone — Amplitude

A deliberate reset to one beautiful, high-resolution amplitude graph.

Open this project in IntelliJ IDEA with JDK 17 or newer and run `Overtone.java` (the existing Overtone run configuration). Or double-click Run.bat with a JDK on PATH.

- Starts with the default microphone, a rolling ten-second 48 kHz signed PCM waveform. No microphone monitoring or playback.
- Open WAV (Ctrl+O) displays the entire file, downmixed to mono and decoded to 16-bit PCM using Java Sound. The import limit is 30 million frames (about 10 minutes at 48 kHz). Supported formats depend on Java Sound.
- Live mic returns to capture. Silence is real silence, not demo data.
- Cyan/violet gradient, layered glow, antialiased paths, fixed -1 to +1 axis, and one min/max bucket per physical display pixel. For short audio files, each actual sample is plotted.
- Java2D and Java Sound only. No downloads or Python dependencies.

The previous mixer, telemetry and synthesis features remain in Git history (parent commit 99dec71b9400a6cb2b9e5a5b1dbb32de6838bf00). Generated binaries are no longer tracked.

## Validation

Compile with `javac --release 17 -d out src/Overtone.java`. Local headless tests covered signed PCM, rolling buffer ordering, extrema and drawing. Physical microphone and Windows display behavior still need verification.
