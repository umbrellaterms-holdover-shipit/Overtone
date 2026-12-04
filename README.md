# Overtone — Dockable processor workspace

Open in IntelliJ IDEA with JDK 17+ and run Overtone.java. Run.bat also works. No new dependencies.

- Drag Amplitude graph or Mixer from the toolbar; click to add a tab. Drag tabs onto edges to split or center/tab strips to merge and reorder. Drag dividers to resize.
- Flat dark custom tabs and dividers, vector title icon. Fit on each amplitude graph adjusts the real vertical scale; turn it off for fixed ±1 full scale.
- Mixer: add/remove channels, select microphones or WAVs independently, drag dB faders (double-click for unity), pan, mute, solo, stereo peak meters, RMS and latched clipping indicators. Master gain and meters.
- Each mixer publishes its output as a source for amplitude graphs. Input WAVs automatically loop. Monitoring is off by default; enable with headphones to avoid feedback. Hardware behavior, output latency, clock drift and simultaneous device behavior are not yet verified on Windows.
- Mixer uses 48 kHz float stereo blocks, resampling mono inputs; monitor output is clipped to 16-bit PCM. Mixer-to-mixer routing, stereo-preserving WAV capture/import, recording, true peak hold and persistent layouts are not implemented yet. Graphs show the mono sum of a mixer output. Existing WAV size limit: 30 million frames.

## Tests
Compile: javac --release 17 -d out src/*.java tests/*.java
Run: java -Djava.awt.headless=true -cp out MixerTest
Run: java -cp out WorkspaceTest (graphical display; Linux can use xvfb-run).

Both passed in the development environment, including real mouse drag and synthetic mixer routing, stereo pan, mute/solo, clipping and lifecycle.
