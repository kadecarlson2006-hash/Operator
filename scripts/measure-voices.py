"""How well the bundled speaker model tells voices apart, and where the threshold should sit.

Data: LibriSpeech test-clean (40 real speakers reading aloud, CC BY 4.0). Each speaker is
"taught" from three clips, as the owner is, and every other clip of every speaker is then
tried against each taught voice. Clips are cut to a few seconds and also tried at telephone
quality (8 kHz band), since the glasses are heard over Bluetooth.

usage: measure.py <speaker.onnx> <LibriSpeech/test-clean> [clips_per_speaker]
"""
import glob
import os
import random
import sys

import numpy as np
import sherpa_onnx
import soundfile as sf

model, root = sys.argv[1], sys.argv[2]
per_speaker = int(sys.argv[3]) if len(sys.argv) > 3 else 12
random.seed(7)

extractor = sherpa_onnx.SpeakerEmbeddingExtractor(
    sherpa_onnx.SpeakerEmbeddingExtractorConfig(model=model, num_threads=4, provider="cpu"))


def embed(samples, rate):
    stream = extractor.create_stream()
    stream.accept_waveform(rate, samples)
    stream.input_finished()
    v = np.array(extractor.compute(stream), dtype=np.float64)
    return v / np.linalg.norm(v)


def narrow(samples):
    """Telephone band: down to 8 kHz and back, crudely, as a Bluetooth headset link does."""
    spectrum = np.fft.rfft(samples)
    spectrum[int(len(spectrum) * 3400 / 8000):] = 0
    spectrum[: int(len(spectrum) * 300 / 8000)] = 0
    return np.fft.irfft(spectrum, len(samples)).astype(np.float32)


def run(seconds, band):
    taught, trials = {}, []
    for speaker in sorted(os.listdir(root)):
        files = sorted(glob.glob(os.path.join(root, speaker, "*", "*.flac")))
        random.Random(int(speaker)).shuffle(files)
        clips = []
        for f in files[:per_speaker]:
            samples, rate = sf.read(f, dtype="float32")
            samples = samples[: int(rate * seconds)]
            if len(samples) < rate * seconds * 0.9:
                continue
            clips.append(embed(narrow(samples) if band else samples, rate))
        if len(clips) < 5:
            continue
        mean = np.mean(clips[:3], axis=0)
        taught[speaker] = mean / np.linalg.norm(mean)
        trials += [(speaker, c) for c in clips[3:]]
    same = [float(c @ taught[s]) for s, c in trials]
    other = [float(c @ taught[t]) for s, c in trials for t in taught if t != s]
    # Among all taught voices at once, as the phone does it: the best one, if it clears the bar and leads.
    print(f"\n{seconds:g} s clips, {'telephone band' if band else 'full band'}: "
          f"{len(taught)} speakers, {len(same)} own-voice trials, {len(other)} stranger trials")
    print(f"  own voice   mean {np.mean(same):.3f}  lowest 5% {np.percentile(same, 5):.3f}  min {min(same):.3f}")
    print(f"  other voice mean {np.mean(other):.3f}  highest 1% {np.percentile(other, 99):.3f}  max {max(other):.3f}")
    for bar in (0.40, 0.45, 0.50, 0.55, 0.60, 0.65):
        missed = sum(x < bar for x in same) / len(same)
        wrong = sum(x >= bar for x in other) / len(other)
        # One taught voice (the owner alone): a stranger's clip is taken for the owner.
        print(f"  bar {bar:.2f}: own voice not known {missed:6.2%}   a stranger taken for a given voice {wrong:7.3%}")


for seconds in (2, 4):
    for band in (False, True):
        run(seconds, band)
