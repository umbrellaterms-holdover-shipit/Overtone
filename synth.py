"""Optional local FluidSynth PCM worker and FFmpeg export. No installation/network."""
import sys, os, subprocess, struct
from pathlib import Path

PYTHON_SOUNDFONT = r'C:\SoundFonts\GeneralUser-GS.sf2'
FFMPEG = 'ffmpeg'
RATE = 44100


def worker(soundfont):
    import fluidsynth
    synth = fluidsynth.Synth(gain=0.38, samplerate=float(RATE))
    sf = synth.sfload(soundfont)
    if sf < 0:
        raise RuntimeError('Cannot load SoundFont: ' + soundfont)
    for ch in range(16):
        synth.program_select(ch, sf, 0, 0)
    out = sys.stdout.buffer
    out.write(b'OKAY'); out.flush()
    try:
        for line in sys.stdin:
            a = line.split()
            if not a: continue
            cmd = a[0]
            if cmd == 'on': synth.noteon(*map(int,a[1:4]))
            elif cmd == 'off': synth.noteoff(*map(int,a[1:3]))
            elif cmd == 'program':
                ch, program = map(int,a[1:3]); synth.program_select(ch,sf,0,program)
            elif cmd == 'render':
                n = int(a[1]); samples = synth.get_samples(n)
                # pyfluidsynth returns a NumPy int16 array; no soundfile dependency.
                out.write(samples.astype('<i2',copy=False).tobytes()); out.flush()
            elif cmd == 'quit': break
    finally:
        synth.delete()


if __name__ == '__main__':
    if len(sys.argv)>1 and sys.argv[1]=='export':
        # Explicitly selected files only. No shell and no implicit downloads.
        subprocess.run([os.environ.get('OVERTONE_FFMPEG',FFMPEG),'-nostdin','-n','-i',sys.argv[2],sys.argv[3]],check=True)
    else:
        worker(sys.argv[1] if len(sys.argv)>1 else PYTHON_SOUNDFONT)
