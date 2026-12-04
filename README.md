# Overtone — Processor workspace

A small Java desktop sound workspace. Open the project in IntelliJ IDEA with JDK 17+ and run Overtone.java. Run.bat is also supported. No new dependencies.

- + Processor opens the processor menu; Amplitude graph is the first type. Click a pane to select it. Split right/down adds a new amplitude processor alongside the selected pane.
- Drag dividers to resize. Drag a pane title onto another pane to dock against its nearest edge. Close a pane with ×; its sibling expands. Closing the last pane leaves an empty workspace.
- Each pane has its own source menu: default microphone, individually enumerated capture devices, or Open WAV. Imported WAVs remain selectable by all panes for the session.
- Graphs with the same source share capture or WAV data; the last microphone subscriber closing stops capture. Default microphone and an explicit device may be aliases; distinct OS device handles may have hardware-dependent concurrency limits.
- Live microphone displays the latest ten seconds, at 48 kHz or 44.1 kHz fallback. WAVs are decoded to 16-bit PCM and downmixed to mono (30 million frames per file maximum). No playback or monitoring.
- Preserve the cyan/violet graph, actual extrema per physical display pixel, and responsive axes. File extrema are cached for repeated painting.
- Layout/source selection lasts for the current session. Tab groups and persistent layouts are not implemented yet.

## Tests
`javac --release 17 -d out src/*.java tests/WorkspaceTest.java`
`java -Djava.awt.headless=true -cp out WorkspaceTest`

Tests exercise nested splits, move/close/collapse, independent source selection, sharing/reference counts, real WAV decoding and graph painting. Physical audio devices and Windows mouse/driver behavior remain unverified.
