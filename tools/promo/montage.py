import argparse
import csv
import json
import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

import system_cursor
from compose import FPS, H, W, decoder, encoder, next_frame, wipe

FONTS = Path(__file__).resolve().parent / "fonts"


def markers(out, clip):
    return json.loads((out / (clip + ".mp4.markers.json")).read_text(encoding="utf-8"))


def rows(out, clip):
    with open(out / (clip + ".mp4.frames.csv"), newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def font(weight, size):
    return ImageFont.truetype(str(FONTS / f"Inter-{weight}.ttf"), size)


def text_layer(lines, top, shadow=0.5, blur=9, center_y=None):
    canvas = Image.new("L", (W, H), 0)
    draw = ImageDraw.Draw(canvas)
    boxes = []
    for text, weight, size, gap, alpha in lines:
        f = font(weight, size)
        box = draw.textbbox((0, 0), text, font=f)
        boxes.append((text, f, box, gap, alpha))
    total = sum(b[2][3] - b[2][1] + b[3] for b in boxes)
    y = top if center_y is None else int(center_y - total / 2)
    masks = []
    for text, f, box, gap, alpha in boxes:
        layer = Image.new("L", (W, H), 0)
        d = ImageDraw.Draw(layer)
        width = box[2] - box[0]
        d.text(((W - width) / 2 - box[0], y - box[1]), text, font=f, fill=int(255 * alpha))
        masks.append(np.array(layer))
        y += box[3] - box[1] + gap
    text = np.max(np.stack(masks), axis=0).astype(np.float32) / 255.0
    soft = cv2.GaussianBlur(text, (0, 0), blur)
    shade = np.clip(soft * shadow * 1.6, 0, shadow)
    ys, xs = np.nonzero(shade > 0.002)
    y0, y1 = max(0, ys.min() - 2), min(H, ys.max() + 3)
    return {"y0": y0, "y1": y1, "text": text[y0:y1], "shade": shade[y0:y1]}


def overlay(frame, layer, alpha):
    if alpha <= 0:
        return frame
    y0, y1 = layer["y0"], layer["y1"]
    roi = frame[y0:y1].astype(np.float32)
    shade = layer["shade"][..., None] * alpha
    text = layer["text"][..., None] * alpha
    roi = cv2.multiply(roi, cv2.merge([1 - shade[..., 0]] * 3))
    white = np.full_like(roi, 255.0)
    roi = cv2.add(cv2.multiply(roi, cv2.merge([1 - text[..., 0]] * 3)), cv2.multiply(white, cv2.merge([text[..., 0]] * 3)))
    out = frame.copy()
    out[y0:y1] = np.clip(roi, 0, 255).astype(np.uint8)
    return out


def blurred(frame, amount):
    small = cv2.resize(frame, (W // 4, H // 4), interpolation=cv2.INTER_AREA)
    small = cv2.GaussianBlur(small, (0, 0), 5.5)
    big = cv2.resize(small, (W, H), interpolation=cv2.INTER_CUBIC)
    dark = cv2.addWeighted(big, 0.72, np.zeros_like(big), 0.0, 0)
    return cv2.addWeighted(frame, 1.0 - amount, dark, amount, 0)


class Clip:
    def __init__(self, out, name, stamp):
        self.name = name
        self.path = out / (name + ".mp4")
        self.proc = decoder(self.path)
        self.rows = rows(out, name)
        self.stamp = stamp
        self.at = 0

    def frame(self, index):
        while self.at < index:
            if next_frame(self.proc) is None:
                raise SystemExit(f"{self.name} ended at {self.at}")
            self.at += 1
        f = next_frame(self.proc)
        if f is None:
            raise SystemExit(f"{self.name} ended at {index}")
        self.at += 1
        row = self.rows[index]
        if row["cursorVisible"] == "1":
            self.stamp.draw(f, int(row["cursorX"]), int(row["cursorY"]))
        return f

    def close(self):
        self.proc.kill()


def ease_out_cubic(t):
    return 1 - (1 - t) ** 3


def smooth(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def required(spec, what):
    names = []
    for s in spec["scenes"]:
        if what == "cursor" and s["name"] != spec["montage"].get("cursorTest", {}).get("scene", "cursor_test"):
            continue
        if what == "promo" and s["name"] not in [spec["montage"]["hook"]["scene"]] + spec["montage"]["scenes"]:
            continue
        names.append(s["name"])
        if s.get("vanilla"):
            names.append(s["name"] + "_vanilla")
    return names


def check_manifest(out, spec, what, report):
    path = out / "manifest.json"
    clips = json.loads(path.read_text(encoding="utf-8"))["clips"] if path.exists() else {}
    need = required(spec, what)
    missing = [n for n in need if not clips.get(n, {}).get("done")]
    if missing:
        raise SystemExit(f"not all scenes are recorded yet ({', '.join(missing)}): no montage")
    hook = spec["montage"]["hook"]["scene"]
    if what == "promo":
        a, b = clips[hook], clips[hook + "_vanilla"]
        if (a["machine"], a["run"]) != (b["machine"], b["run"]):
            raise SystemExit(f"hook clips come from different runs: {a['machine']}/{a['run']} vs {b['machine']}/{b['run']}")
    for n in need:
        c = clips[n]
        report.append(f"  clip {n}: machine {c['machine']}, run {c['run']}, {c['frames']} frames, clock {c['clock']}, "
                      f"tooltip {c['tooltip']}, cursor {c['cursor']}")
    return clips


def cursor_rows_check(out, names, report):
    bad = 0
    shown = 0
    for n in names:
        for row in rows(out, n):
            if row["cursorVisible"] == "1":
                shown += 1
                if row["screen"] == "none":
                    bad += 1
            elif row["screen"] != "none":
                bad += 1
    report.append(f"cursor only with an open screen: {shown} frames with the cursor, {bad} mismatches "
                  f"({'PASS' if bad == 0 else 'FAIL'})")


def build_promo(out, spec, final, report, crf, preset, stamp, variant):
    m = spec["montage"]
    base = m.get("output", "promo_v2.mp4")
    target = final / (base if variant == "A" else base.replace(".mp4", f"_{variant}.mp4"))
    enc = encoder(target, crf, preset)
    timeline = []
    written = 0
    title = m["title"]
    title_layer = text_layer([(t, 800, title.get("size", 96), 6, 1.0) for t in title["lines"]], title.get("top", 170),
                             shadow=0.55, blur=10)
    title_in = title.get("in", 6)
    title_out_end = int(round(title.get("outEnd", 1.9) * FPS))
    title_out = title.get("out", 6)

    source = []

    def emit(frame, segment, clip_name, clip_frame):
        nonlocal written
        source.append((written, segment, clip_name, clip_frame))
        f = written
        a = 0.0
        if f < title_out_end:
            a = smooth((f + 1) / title_in) if f < title_in else 1.0
            if f >= title_out_end - title_out:
                a = min(a, smooth((title_out_end - f) / title_out))
        if a > 0:
            frame = overlay(frame, title_layer, a)
        enc.stdin.write(frame.tobytes())
        written += 1

    hook = m["hook"]
    hm = markers(out, hook["scene"])
    hv = markers(out, hook["scene"] + "_vanilla")
    if hm["close"] != hv["close"] or hm["clip_start"] != hv["clip_start"]:
        report.append(f"FAIL: hook takes differ: mod close {hm['close']} start {hm['clip_start']}, vanilla close "
                      f"{hv['close']} start {hv['clip_start']}")
        enc.stdin.close()
        enc.wait()
        sys.exit(2)
    close = hm["close"]
    rm, rv = rows(out, hook["scene"]), rows(out, hook["scene"] + "_vanilla")
    differ = sum(1 for a, b in zip(rm[:close], rv[:close])
                 if (a["cursorVisible"], a["cursorX"], a["cursorY"]) != (b["cursorVisible"], b["cursorX"], b["cursorY"]))
    report.append(f"hook cursor positions mod vs vanilla before close: {differ} of {close} frames differ "
                  f"({'PASS' if differ == 0 else 'FAIL'})")
    start = hm["clip_start"] - hook.get("before", 3)
    van = hook.get("vanillaFrames", 5)
    wipe_n = hook.get("wipeFrames", 24)
    end = min(hm["frames"], close + van + wipe_n + int(round(hook.get("tail", 0.55) * FPS)))
    mod = Clip(out, hook["scene"], stamp)
    vanc = Clip(out, hook["scene"] + "_vanilla", stamp)
    psnr = []
    xs = []
    end = min(hm["frames"] + van, end)
    for f in range(start, end):
        if f < close:
            a = mod.frame(f)
            b = vanc.frame(f)
            psnr.append((f, cv2.PSNR(a, b)))
            emit(a, "before", hook["scene"], f)
        elif f < close + van:
            emit(vanc.frame(f), "vanilla", hook["scene"] + "_vanilla", f)
        elif f < close + van + wipe_n:
            k = f - close - van
            a = mod.frame(close + k)
            b = vanc.frame(f)
            t = (k + 1) / wipe_n
            x = int(round(W * ease_out_cubic(t)))
            xs.append(x)
            emit(wipe(a, b, x, hook.get("soft", 6), hook.get("line", 3), hook.get("lineAlpha", 0.9)),
                 "wipe", hook["scene"], close + k)
        else:
            emit(mod.frame(f - van), "after", hook["scene"], f - van)
    mod.close()
    vanc.close()
    worst = min(psnr, key=lambda p: p[1])
    finite = [p[1] for p in psnr if p[1] < 1000]
    report.append(f"hook: frames {start}-{end - 1} of {hook['scene']}, close at {close}, vanilla-only {van} frames, wipe "
                  f"{wipe_n} frames (x: {' '.join(map(str, xs))}); PSNR mod vs vanilla before close: {len(psnr)} frames, "
                  f"min {worst[1]:.2f} dB at {worst[0]}, mean {sum(finite) / max(1, len(finite)):.2f} dB, "
                  f"{sum(1 for p in psnr if p[1] < 38)} below 38 dB")
    timeline.append((hook["scene"], 0, written))

    card = m["card"]
    for name in m["scenes"]:
        mk = markers(out, name)
        cut = m.get("trim", {}).get(name, {})
        s0 = max(0, mk.get("open_input", 0) - cut.get("before", 6))
        s1 = mk["frames"]
        if "after" in cut:
            s1 = min(s1, mk["close"] + int(round(cut["after"] * FPS)))
        is_card = name == card["scene"]
        card_from = mk["close"] + int(round(card.get("startAfterClose", 1.6) * FPS)) if is_card else None
        card_frames = int(round(card.get("seconds", 2.0) * FPS)) if is_card else 0
        if is_card:
            s1 = card_from
        clip = Clip(out, name, stamp)
        first = written
        for f in range(s0, s1):
            emit(clip.frame(f), "scene", name, f)
        timeline.append((name, first, written))
        if is_card:
            layer = text_layer([(card["title"], 800, card.get("titleSize", 150), 34, 1.0)]
                               + [(line, 600, card.get("lineSize", 46), 18, 0.92) for line in card["lines"]],
                               0, shadow=0.45, blur=12, center_y=int(H * card.get("centerY", 0.46)))
            fade = card.get("fade", 10)
            first = written
            for k in range(card_frames):
                f = s1 + k
                frame = clip.frame(f) if f < mk["frames"] else frame
                a = smooth((k + 1) / fade)
                emit(overlay(blurred(frame, a), layer, a), "card", name, f)
            timeline.append(("card", first, written))
        clip.close()
    enc.stdin.close()
    code = enc.wait()
    for name, a, b in timeline:
        report.append(f"  {name}: frames {a}-{b - 1} ({(b - a) / FPS:.2f} s), starts at {a / FPS:.2f} s")
    report.append(f"promo: {target} {written} frames ({written / FPS:.2f} s), ffmpeg exit {code}")
    report.append(stamp.summary())
    with open(str(target) + ".timeline.csv", "w", encoding="utf-8", newline="\n") as f:
        f.write("frame,segment,clip,clipFrame\n")
        for line in source:
            f.write(",".join(map(str, line)) + "\n")
    with open(str(target) + ".psnr.csv", "w", encoding="utf-8") as f:
        f.write("frame,psnr\n")
        for fr, s in psnr:
            f.write(f"{fr},{s:.3f}\n")


def build_cursor_test(out, spec, final, report, crf, preset, stamp, variant):
    name = spec["montage"].get("cursorTest", {}).get("scene", "cursor_test")
    total = len(rows(out, name))
    target = final / f"{name}_{variant}.mp4"
    enc = encoder(target, crf, preset)
    clip = Clip(out, name, stamp)
    for f in range(total):
        enc.stdin.write(clip.frame(f).tobytes())
    clip.close()
    enc.stdin.close()
    code = enc.wait()
    report.append(f"cursor test {variant}: {target} {total} frames ({total / FPS:.2f} s), ffmpeg exit {code}")
    report.append(stamp.summary())


def write_scenes(out, spec, final, crf, preset, stamp, report):
    scenes_dir = final / "scenes"
    scenes_dir.mkdir(exist_ok=True)
    hook = spec["montage"]["hook"]["scene"]
    for name in [hook, hook + "_vanilla"] + spec["montage"]["scenes"]:
        total = len(rows(out, name))
        enc = encoder(scenes_dir / (name + ".mp4"), crf, preset)
        clip = Clip(out, name, stamp)
        for f in range(total):
            enc.stdin.write(clip.frame(f).tobytes())
        clip.close()
        enc.stdin.close()
        enc.wait()
    report.append(f"scene clips with cursor {stamp.name}: {scenes_dir}; " + stamp.summary())


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--out", required=True)
    p.add_argument("--scenes", default=str(Path(__file__).resolve().parent / "scenes.json"))
    p.add_argument("--final", default=None)
    p.add_argument("--what", default="all")
    p.add_argument("--crf", type=int, default=16)
    p.add_argument("--preset", default="slow")
    p.add_argument("--variants", default="A")
    p.add_argument("--no-scenes", action="store_true")
    p.add_argument("--b", type=float, default=1.6)
    a = p.parse_args()
    out = Path(a.out)
    final = Path(a.final) if a.final else out / "final"
    final.mkdir(parents=True, exist_ok=True)
    spec = json.loads(Path(a.scenes).read_text(encoding="utf-8"))
    report = []
    variants = {v: (1.0 if v == "A" else a.b) for v in a.variants.split(",")}
    gui = {json.loads((out / (s["name"] + ".mp4.markers.json")).read_text(encoding="utf-8")).get("guiScale")
           for s in spec["scenes"] if (out / (s["name"] + ".mp4.markers.json")).exists()}
    if len(gui) != 1 or None in gui:
        raise SystemExit(f"clips disagree on the GUI scale: {gui}")
    meta = system_cursor.ensure(gui.pop(), {"A": 1.0, "B": a.b})
    report.append(f"cursor source {meta['source']}, current cursor is the arrow: {meta['currentCursorIsArrow']}, "
                  f"file render at base size matches the current cursor: {meta.get('fileRenderAtBaseMatchesCurrentCursor')}")
    for v in variants:
        d = meta["variants"][v]
        report.append(f"cursor {v}: {d['width']}x{d['height']} px, hotspot {d['hotspot']}, cell {d['cell']}, height/slot "
                      f"{d['heightToSlot']}, sha256 {d['sha256']}")
    whats = ["cursor", "promo"] if a.what == "all" else [a.what]
    for what in whats:
        check_manifest(out, spec, what, report)
        cursor_rows_check(out, required(spec, what), report)
        for v in variants:
            if what == "cursor":
                build_cursor_test(out, spec, final, report, a.crf, a.preset, system_cursor.Stamp(v), v)
            else:
                build_promo(out, spec, final, report, a.crf, a.preset, system_cursor.Stamp(v), v)
        if what == "promo" and "A" in variants and not a.no_scenes:
            write_scenes(out, spec, final, a.crf, a.preset, system_cursor.Stamp("A"), report)
    text = "\n".join(report)
    with open(final / "montage.txt", "a", encoding="utf-8") as f:
        f.write(text + "\n")
    print(text)


if __name__ == "__main__":
    main()
