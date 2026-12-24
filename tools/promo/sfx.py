import argparse
import csv
import json
import os
import re
import subprocess
import wave
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
FPS = 60
SR = 48000
OS = 96000
EDGE = 0.003


def db(v):
    return 10 ** (v / 20)


def to_db(v):
    return 20 * np.log10(max(float(v), 1e-12))


def read_csv(path):
    with open(path, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def asset_roots():
    home = Path.home()
    roots = [home / ".gradle/caches/fabric-loom/assets"]
    if os.environ.get("APPDATA"):
        roots += [Path(os.environ["APPDATA"]) / ".minecraft/assets"]
    return roots


class Sounds:
    def __init__(self, names, root):
        self.cache = {}
        self.used = {}
        for base in ([Path(root)] if root else asset_roots()):
            for name in names:
                path = base / "indexes" / f"{name}.json"
                if path.exists():
                    self.base, self.index = base, name
                    self.objects = json.loads(path.read_text(encoding="utf-8"))["objects"]
                    return
        raise SystemExit(f"no Minecraft asset index {names}")

    def get(self, name, recipe):
        key = f"minecraft/sounds/{name}.ogg"
        if key not in self.objects:
            raise SystemExit(f"{key} is not in the asset index {self.index}")
        digest = self.objects[key]["hash"]
        self.used.setdefault(key, {"hash": digest, "recipes": set()})["recipes"].add(recipe)
        if name not in self.cache:
            raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(self.base / "objects" / digest[:2] / digest), "-ac", "1",
                                  "-ar", str(OS), "-f", "f32le", "-"], capture_output=True, check=True).stdout
            x = np.frombuffer(raw, np.float32).astype(np.float64)
            x = x / np.abs(x).max()
            self.cache[name] = x[int(np.argmax(np.abs(x) > 0.03)):]
        return self.cache[name]


def cubic(x, pos):
    i = np.floor(pos).astype(np.int64)
    f = pos - i
    p = np.concatenate([[0.0, 0.0], x, [0.0, 0.0, 0.0]])
    i = np.clip(i + 2, 1, len(p) - 3)
    a, b, c, d = p[i - 1], p[i], p[i + 1], p[i + 2]
    return b + 0.5 * f * (c - a + f * (2 * a - 5 * b + 4 * c - d + f * (3 * (b - c) + d - a)))


def edges(x, fade_in=EDGE, fade_out=0.03):
    n = len(x)
    a, b = min(n // 2, int(fade_in * OS)), min(n // 2, int(fade_out * OS))
    if a:
        x[:a] *= 0.5 - 0.5 * np.cos(np.pi * np.arange(a) / a)
    if b:
        x[n - b:] *= 0.5 + 0.5 * np.cos(np.pi * np.arange(1, b + 1) / b)
    return x


def panned(x, pan):
    angle = (np.clip(pan, -1, 1) + 1) * np.pi / 4
    return np.stack([x * np.cos(angle), x * np.sin(angle)], axis=1)


class Clock:
    def __init__(self, timeline, frames):
        rate = np.array([float(frames[t["clip"]][int(t["clipFrame"])]["rate"]) if t["segment"] != "card" else 1.0
                         for t in timeline])
        self.frames = len(rate)
        self.rate = rate
        t = np.arange(int(self.frames * OS / FPS)) / OS * FPS
        self.speed = np.interp(t, np.arange(self.frames), rate)
        self.game = np.concatenate([[0.0], np.cumsum(self.speed)[:-1]]) / OS


class Event:
    def __init__(self, frame, recipe, clip, cut, what, length=None):
        self.frame, self.recipe, self.clip, self.cut, self.what, self.length = frame, recipe, clip, cut, what, length
        self.start = int(round(frame * OS / FPS))


def render_layer(layer, sounds, clock, event, end_at=None):
    x = sounds.get(layer["sound"], event.recipe)
    x = x[int(layer.get("from", 0) * OS):]
    pitch = layer.get("pitch", 1.0)
    if end_at is not None:
        span = end_at - event.start
        need = int(span * pitch)
        x = x[:need] if layer.get("reverse") else x
        if layer.get("reverse"):
            x = x[::-1]
        take = min(len(x), need)
        pos = np.arange(int(take / pitch)) * pitch
        y = cubic(x, pos)
        begin = end_at - len(y)
    else:
        begin = event.start + int(layer.get("at", 0) * OS)
        game = (clock.game[begin:] - clock.game[begin]) * OS * pitch
        limit = min(len(x) - 2, int(layer["dur"] * OS * pitch) if "dur" in layer else len(x))
        pos = game[:int(np.searchsorted(game, limit))]
        y = cubic(x, pos)
    part = np.linspace(0, 1, len(y))
    if "env" in layer:
        points = np.array(layer["env"], float)
        base = pos / pos[-1] if len(pos) and pos[-1] > 0 else part
        y = y * np.interp(base, points[:, 0], points[:, 1])
    y = edges(y, fade_out=0.002 if end_at is not None else min(0.08, len(y) / OS / 4)) * db(layer["gain"])
    pan = np.interp(part, [0, 1], layer.get("pan", [0, 0]))
    if "spin" in layer:
        pan = 0.75 * np.sin(2 * np.pi * layer["spin"] * np.arange(len(y)) / OS)
    return begin, panned(y, pan)


def render_assemble(recipe, sounds, clock, event, total):
    rng = np.random.default_rng(recipe["seed"] + event.frame)
    parts = []
    span = event.length / FPS
    n = recipe["grains"]
    low, high = recipe["pitch"]
    for i in range(n):
        u = (i / (n - 1)) ** 0.7
        name = recipe["sounds"][i % len(recipe["sounds"])]
        x = sounds.get(name, event.recipe)
        pitch = (low + (high - low) * u) * rng.uniform(0.94, 1.06)
        size = int(rng.uniform(0.09, 0.16) * OS) if i < n - 1 else int(0.35 * OS)
        y = cubic(x, np.arange(min(size, int((len(x) - 4) / pitch))) * pitch)
        y = edges(y, fade_out=len(y) / OS * 0.6) * db(recipe["gain"]) * (0.5 + 0.5 * u)
        spread = (1 - u) * 0.8 * (1 if i % 2 else -1)
        parts.append((event.start + int(u * span * OS), panned(y, np.full(len(y), spread))))
    air = recipe["air"]
    x = sounds.get(air["sound"], event.recipe)
    count = min(int(span * OS), int((len(x) - 4) / air["pitch"]))
    y = cubic(x, np.arange(count) * air["pitch"]) * np.linspace(0.05, 1, count) ** 1.5
    parts.append((event.start, panned(edges(y, fade_out=0.06) * db(air["gain"]), np.zeros(count))))
    return parts


def render_wipe(recipe, sounds, clock, event, width, n):
    parts = []
    tail = int(0.12 * OS)
    count = int(n * OS / FPS)
    u = np.arange(count + tail) / count
    move = np.clip(1 - u, 0, 1) ** 2
    loud = np.sqrt(move)
    pan = np.interp(u, np.linspace(0, 1, n + 1), [2 * (1 - (1 - k / n) ** 3) - 1 for k in range(n + 1)])
    for layer in recipe["layers"]:
        x = sounds.get(layer["sound"], event.recipe)
        pos = np.concatenate([[0.0], np.cumsum(layer["pitch"] * (0.6 + 0.4 * move))[:-1]])
        pos = pos[pos < len(x) - 3]
        y = edges(cubic(x, pos) * loud[:len(pos)], fade_out=0.02) * db(layer["gain"])
        parts.append((event.start, panned(y, pan[:len(pos)] * 0.85)))
    return parts


def stem(event, recipe, sounds, clock, total, tail, wipe_frames):
    out = np.zeros((total, 2))
    if event.recipe == "assemble":
        parts = render_assemble(recipe, sounds, clock, event, total)
    elif recipe.get("motion"):
        parts = render_wipe(recipe, sounds, clock, event, 1080, wipe_frames)
    elif event.recipe == "suck":
        end = int(round((event.frame + event.length) * OS / FPS))
        parts = [render_layer(l, sounds, clock, event, end) for l in recipe["layers"]]
    else:
        parts = [render_layer(l, sounds, clock, event) for l in recipe["layers"]]
    for begin, y in parts:
        stop = min(total, begin + len(y))
        if stop > begin:
            out[begin:stop] += y[:stop - begin]
    if event.cut is not None:
        a = int((event.cut / FPS - 0.04) * OS)
        b = min(total, int((event.cut / FPS + tail) * OS))
        out[a:b] *= (0.5 + 0.5 * np.cos(np.pi * np.arange(b - a) / (b - a)))[:, None]
        out[b:] = 0
    last = int(0.25 * OS)
    out[-last:] *= (0.5 + 0.5 * np.cos(np.pi * np.arange(1, last + 1) / last))[:, None]
    return out


def find_events(timeline, frames, config):
    at = {}
    for t in timeline:
        at.setdefault((t["clip"], int(t["clipFrame"])), int(t["frame"]))
    events = []
    segments = []
    for t in timeline:
        if not segments or segments[-1][0] != t["clip"].replace("_vanilla", ""):
            segments.append([t["clip"].replace("_vanilla", ""), int(t["frame"]), int(t["frame"])])
        segments[-1][2] = int(t["frame"]) + 1
    for i, (clip, first, stop) in enumerate(segments):
        rows = frames[clip]
        cut = stop if i < len(segments) - 1 else None
        shown = [int(r["frame"]) for r in rows if r["screen"] != "none"]
        opened, closed = shown[0], shown[-1] + 1
        if (clip, opened) in at:
            opening = sum(1 for r in rows if r["opening"] == "1")
            events.append(Event(at[(clip, opened)], "assemble", clip, cut, f"screen opens (clip frame {opened})", opening))
        recipe = config["effects"][clip]
        frame = at[(clip, closed)]
        vanilla = [int(t["frame"]) for t in timeline if t["segment"] == "vanilla" and t["clip"].startswith(clip)]
        if recipe == "glass":
            length = len(vanilla) if vanilla else int(round(config["recipes"]["suck"]["before"] * FPS))
            events.append(Event(frame - length, "suck", clip, None, "ends on the break", length))
        if vanilla:
            events.append(Event(frame, "wipe", clip, cut, "hook line starts moving"))
        events.append(Event(frame, recipe, clip, cut, f"screen closes (clip frame {closed})"))
    return events


def band(x, cut=20000.0, top=23500.0, low=35.0):
    n = len(x)
    size = 1 << int(np.ceil(np.log2(n + OS)))
    f = np.fft.rfftfreq(size, 1 / OS)
    g = np.clip((top - f) / (top - cut), 0, 1) * (1j * f / (1j * f + low)) ** 2
    return np.fft.irfft(np.fft.rfft(x, size, axis=0) * g[:, None], size, axis=0)[:n]


def true_level(x):
    n = len(x)
    spectrum = np.fft.rfft(x, axis=0)
    up = np.fft.irfft(np.concatenate([spectrum, np.zeros((2 * n + 1 - len(spectrum), 2))]), 4 * n, axis=0) * 4
    return np.abs(up).reshape(n, 4, 2).max(axis=(1, 2))


def limiter(x, ceiling, hold=0.004, release=0.09):
    level = true_level(x)
    level = np.maximum(level, np.concatenate([level[1:], level[-1:]]))
    level = np.maximum(level, np.concatenate([level[:1], level[:-1]]))
    need = np.minimum(1.0, ceiling / np.maximum(level, 1e-9))
    look = int(hold * SR)
    padded = np.concatenate([need, np.ones(look)])
    windows = np.lib.stride_tricks.sliding_window_view(padded, look + 1)
    floor = windows.min(axis=1)
    gain = np.empty(len(x))
    coef = np.exp(-1 / (release * SR))
    g = 1.0
    for i, t in enumerate(floor):
        g = t if t < g else 1 - (1 - g) * coef
        g = min(g, t)
        gain[i] = g
    k = np.hanning(look + 2)[1:-1]
    k = k / k.sum()
    smooth = np.convolve(np.concatenate([np.full(look - 1, gain[0]), gain]), k, "valid")
    smooth = np.minimum(smooth, need)
    return x * smooth[:, None], smooth


def write_wav(path, x):
    data = np.clip(np.round(x * 32767), -32768, 32767).astype("<i2")
    with wave.open(str(path), "wb") as f:
        f.setnchannels(2)
        f.setsampwidth(2)
        f.setframerate(SR)
        f.writeframes(data.tobytes())


def loudness(path):
    text = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-i", str(path), "-map", "0:a", "-af",
                           "ebur128=peak=true+sample:framelog=verbose", "-f", "null", "-"], capture_output=True).stderr.decode()
    tail = text[text.rindex("Summary:"):]

    def pick(pattern):
        return float(re.search(pattern, tail, re.S).group(1))
    return {"integrated": pick(r"I:\s+(-?[\d.]+) LUFS"), "range": pick(r"LRA:\s+(-?[\d.]+) LU"),
            "samplePeak": pick(r"Sample peak:\s+Peak:\s+(-?[\d.]+) dBFS"),
            "truePeak": pick(r"True peak:\s+Peak:\s+(-?[\d.]+) dBFS")}


def momentary(path):
    text = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-v", "verbose", "-i", str(path), "-map", "0:a", "-af",
                           "ebur128=framelog=verbose", "-f", "null", "-"], capture_output=True).stderr.decode()
    return [(float(a), float(b)) for a, b in re.findall(r"t:\s*([\d.]+)\s+TARGET.*?M:\s*(-?[\d.]+)", text)]


def decode(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-map", "0:a", "-ac", "2", "-ar", str(SR), "-f", "f32le",
                          "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).astype(np.float64)


def onset(x, threshold=-40):
    level = np.abs(x).max(axis=1)
    return int(np.argmax(level > level.max() * db(threshold)))


def lag(reference, mixed, around):
    a, b = max(0, around - SR // 20), min(len(mixed), len(reference), around + SR // 4)
    r, m = reference[a:b].sum(axis=1), mixed[a:b].sum(axis=1)
    size = 1 << int(np.ceil(np.log2(2 * len(r))))
    c = np.fft.irfft(np.fft.rfft(m, size) * np.conj(np.fft.rfft(r, size)), size)
    k = int(np.argmax(c))
    return k - size if k > size // 2 else k


def main():
    p = argparse.ArgumentParser(description="Places game sounds on the logged events and mixes them under the silent promo.")
    p.add_argument("--out", required=True)
    p.add_argument("--video", required=True)
    p.add_argument("--assets")
    p.add_argument("--config", default=str(HERE / "sfx.json"))
    a = p.parse_args()
    clips, video = Path(a.out), Path(a.video)
    folder = video.parent
    config = json.loads(Path(a.config).read_text(encoding="utf-8"))
    timeline = read_csv(str(video) + ".timeline.csv")
    frames = {c: read_csv(clips / f"{c}.mp4.frames.csv") for c in {t["clip"] for t in timeline}}
    sounds = Sounds(config["indexes"], a.assets)
    clock = Clock(timeline, frames)
    total = int(clock.frames * OS / FPS)
    wipe_frames = sum(1 for t in timeline if t["segment"] == "wipe")
    events = find_events(timeline, frames, config)
    stems = [stem(e, config["recipes"][e.recipe], sounds, clock, total, config["sceneTail"], wipe_frames) for e in events]
    stems48 = [band(s, *config["recipes"][e.recipe].get("soften", []))[::2] for e, s in zip(events, stems)]
    probe = folder / "stem.tmp.wav"
    for i, e in enumerate(events):
        target = config["recipes"][e.recipe]["level"]
        for _ in range(4):
            peak = np.abs(stems48[i]).max()
            write_wav(probe, stems48[i] / peak * 0.9)
            level = max(v for _, v in momentary(probe)) + to_db(peak / 0.9)
            stems48[i] = limiter(stems48[i] * db(target - level), db(target + config["crestDb"]), 0.0015, 0.03)[0]
    probe.unlink()
    mix = np.sum(stems48, axis=0)
    ceiling = config["ceilingDb"]
    wav, film = folder / "sfx_mix.wav", folder / video.name.replace("_silent", "")
    gain = 0.0
    for _ in range(12):
        done, reduction = limiter(mix * db(gain), db(ceiling))
        write_wav(wav, done)
        stats = loudness(wav)
        if abs(stats["integrated"] - config["targetLufs"]) > 0.15:
            gain += config["targetLufs"] - stats["integrated"]
            continue
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(video), "-i", str(wav), "-map", "0:v", "-map", "1:a",
                        "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", str(film)], check=True)
        coded = loudness(film)
        over = max(coded["truePeak"], coded["samplePeak"]) + 3.1
        if over <= 0:
            break
        ceiling -= over
    else:
        raise SystemExit("the mix does not settle on the loudness and peak targets")
    heard = decode(film)
    report = [f"{film.name}: {clock.frames} frames, {clock.frames / FPS:.2f} s, sounds from Minecraft asset index {sounds.index}",
              f"mix gain {gain:+.1f} dB, ceiling {ceiling:.1f} dBTP, limiter reduction at most {-to_db(reduction.min()):.1f} dB, over 3 dB for "
              f"{np.mean(reduction < db(-3)) * 100:.1f} % of the time"]
    for name, s in (("sfx_mix.wav", stats), (film.name, coded)):
        report.append(f"{name}: {s['integrated']:.1f} LUFS integrated, sample peak {s['samplePeak']:.1f} dBFS, true peak "
                      f"{s['truePeak']:.1f} dBTP, loudness range {s['range']:.1f} LU "
                      f"({'PASS' if s['samplePeak'] <= -3 and s['truePeak'] <= -3 else 'FAIL'})")
    loud = momentary(wav)
    active = [v for v in loud if v[1] > -70]
    top, bottom = max(active, key=lambda v: v[1]), min(active, key=lambda v: v[1])
    report.append(f"momentary loudness (400 ms): max {top[1]:.1f} LUFS at {top[0]:.2f} s, min {bottom[1]:.1f} LUFS at "
                  f"{bottom[0]:.2f} s, silence in {len(loud) - len(active)} of {len(loud)} windows")
    worst = 0.0
    sync = ["recipe,clip,event,eventFrame,eventSeconds,soundSeconds,diffFrames,codedLagSamples,peakDb"]
    for e, s, s48 in zip(events, stems, stems48):
        begin = onset(s48)
        seconds = begin / SR
        diff = seconds * FPS - e.frame
        shift = lag(s48, heard, begin)
        worst = max(worst, abs(diff) + abs(shift) / SR * FPS)
        sync.append(f"{e.recipe},{e.clip},{e.what},{e.frame},{e.frame / FPS:.4f},{seconds:.4f},{diff:+.3f},{shift},"
                    f"{to_db(np.abs(s48).max()) + gain:.1f}")
        tip = max(np.abs(s[0]).max(), np.abs(s[-1]).max())
        if tip > 1e-4:
            report.append(f"FAIL: {e.recipe} at frame {e.frame} does not start and end in silence")
    report.append(f"sync: worst difference between an event frame and the start of its sound {worst:.3f} frame "
                  f"({'PASS' if worst <= 1 else 'FAIL'})")
    slow = np.flatnonzero(clock.rate < 0.999)
    if len(slow):
        step = np.abs(np.diff(clock.speed)).max()
        report.append(f"slow motion: output frames {slow[0]}-{slow[-1]}, sound speed and pitch down to "
                      f"{clock.rate.min():.2f} ({12 * np.log2(clock.rate.min()):.1f} semitones), back to 1.00 without a jump "
                      f"(largest change per sample {step:.6f})")
    (folder / "sync.csv").write_text("\n".join(sync) + "\n", encoding="utf-8")
    (folder / "sounds.csv").write_text("asset,sha1,usedFor,index\n" + "".join(
        f"{k},{v['hash']},{' '.join(sorted(v['recipes']))},{sounds.index}\n" for k, v in sorted(sounds.used.items())),
        encoding="utf-8")
    text = "\n".join(report)
    (folder / "sfx.txt").write_text(text + "\n\n" + "\n".join(sync) + "\n", encoding="utf-8")
    print(text)
    print("\n".join(sync))


if __name__ == "__main__":
    main()
