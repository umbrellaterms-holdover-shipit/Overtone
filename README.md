# Overtone — Dockable processor workspace

Open the project in IntelliJ IDEA with JDK 17+ and run Overtone.java. Run.bat also works. No new dependencies.

- Click + Processor or the Amplitude graph toolbar tile to add a tab. Drag the tile to create a processor at a specific location.
- Drag any tab: drop on a tab strip to reorder, center to join the group, or any edge to split. A violet overlay previews the destination. Drag dividers to resize. Closing the last tab of a group collapses its split.
- Each graph independently selects a microphone or imported WAV. Shared sources retain one capture per source identity, including hidden tabs. Only visible graphs repaint. Default and explicit microphones may alias the same hardware.
- Live microphone displays ten seconds at 48 kHz or 44.1 kHz fallback. WAVs are decoded to 16-bit mono PCM (30 million frames maximum). No monitoring or playback.
- Layout is session-only; no detached windows.
- See MIXER-DESIGN.md for the proposed next processor. The mixer is not implemented in this commit.

## Tests
`javac --release 17 -d out src/*.java tests/WorkspaceTest.java`
`java -cp out WorkspaceTest` (requires graphical desktop; Linux can use xvfb-run).
Tests cover tab group splits, merging, reordering, close/collapse, source reference counts, and an actual Robot mouse drag with a drop-preview assertion. Windows microphone hardware and native desktop behavior remain unverified.
