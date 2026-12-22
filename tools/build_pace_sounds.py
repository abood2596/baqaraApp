#!/usr/bin/env python3
"""يحزم أصوات «بلا لمس» في app/src/main/res/raw.

المدخل: مجلد فيه لكل طقم (habba, qatra, zaytoun, nafas) تسعة ملفات wav أحادية.
الناتج: pace_<طقم>.bin = تسعة أطوال (int32 صغير الطرف) ثم العينات بضغط µ-law بثمانية بتات، 24 كيلوهرتز.
الاستعمال: python3 tools/build_pace_sounds.py مجلد_الأصوات   (يحتاج numpy وffmpeg)
"""
import pathlib
import struct
import subprocess
import sys

import numpy as np

PARTS = ["pulse_1", "pulse_2", "pulse_3", "pulse_4", "pulse_5", "start", "pause", "hundred", "end"]
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/raw"


def pcm(path):
    cmd = ["ffmpeg", "-v", "error", "-i", str(path), "-ac", "1", "-ar", "24000", "-f", "s16le", "-"]
    return np.frombuffer(subprocess.run(cmd, capture_output=True, check=True).stdout, "<i2") / 32768


def mulaw(x):
    return np.round(np.sign(x) * np.log1p(255 * np.abs(x)) / np.log(256) * 127).astype(np.int8).tobytes()


OUT.mkdir(parents=True, exist_ok=True)
for name in ("habba", "qatra", "zaytoun", "nafas"):
    clips = [mulaw(pcm(pathlib.Path(sys.argv[1]) / name / f"{p}.wav")) for p in PARTS]
    data = struct.pack("<9i", *map(len, clips)) + b"".join(clips)
    (OUT / f"pace_{name}.bin").write_bytes(data)
    print(name, len(data))
