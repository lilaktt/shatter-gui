import argparse
import csv
import subprocess
import sys
from pathlib import Path

import cv2
import numpy as np

W, H, FPS = 1080, 1920, 60
FRAME_BYTES = W * H * 3


def read_rows(video):
    with open(str(video) + ".frames.csv", newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def close_frame(rows):
    seen = False
    for row in rows:
        if row["screen"] == "InventoryScreen":
            seen = True
        elif seen and row["screen"] == "none":
            return int(row["frame"])
    raise SystemExit("no inventory close in " + str(len(rows)) + " rows")


def decoder(video):
    return subprocess.Popen(
        ["ffmpeg", "-v", "error", "-i", str(video), "-vf", "scale=in_color_matrix=bt709:in_range=tv",
         "-f", "rawvideo", "-pix_fmt", "bgr24", "-"],
        stdout=subprocess.PIPE, bufsize=FRAME_BYTES * 2)


def next_frame(proc):
    data = proc.stdout.read(FRAME_BYTES)
    if len(data) < FRAME_BYTES:
        return None
    return np.frombuffer(data, np.uint8).reshape(H, W, 3).copy()


def encoder(path, crf, preset):
    return subprocess.Popen(
        ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-framerate", str(FPS),
         "-i", "-", "-an", "-vf", "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p",
         "-c:v", "libx264", "-preset", preset, "-crf", str(crf), "-profile:v", "high", "-r", str(FPS),
         "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv",
         "-movflags", "+faststart", str(path)],
        stdin=subprocess.PIPE)


def wipe(mod, vanilla, x, soft, line, line_alpha):
    out = vanilla.copy()
    left = max(0, x - soft // 2)
    if left > 0:
        out[:, :left] = mod[:, :left]
    for c in range(left, min(W, x + (soft - soft // 2))):
        a = 1.0 - ((c - (x - soft // 2)) + 0.5) / soft
        out[:, c:c + 1] = cv2.addWeighted(mod[:, c:c + 1], a, vanilla[:, c:c + 1], 1.0 - a, 0)
    l0 = max(0, x - line // 2)
    l1 = min(W, l0 + line)
    if l1 > l0:
        white = np.full((H, l1 - l0, 3), 255, np.uint8)
        out[:, l0:l1] = cv2.addWeighted(out[:, l0:l1], 1.0 - line_alpha, white, line_alpha, 0)
    return out


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--mod", required=True)
    p.add_argument("--vanilla", required=True)
    p.add_argument("--out", required=True)
    p.add_argument("--crf", type=int, default=16)
    p.add_argument("--preset", default="slow")
    p.add_argument("--cut", type=int, default=4)
    p.add_argument("--wipe", type=int, default=40)
    p.add_argument("--soft", type=int, default=6)
    p.add_argument("--line", type=int, default=3)
    p.add_argument("--line-alpha", type=float, default=0.9)
    p.add_argument("--psnr-min", type=float, default=38.0)
    a = p.parse_args()

    mod_rows = read_rows(a.mod)
    van_rows = read_rows(a.vanilla)
    close_mod = close_frame(mod_rows)
    close_van = close_frame(van_rows)
    report = [f"close frame: mod {close_mod}, vanilla {close_van}"]
    if close_mod != close_van:
        report.append("FAIL: the runs close the inventory on different frames")
        print("\n".join(report))
        sys.exit(2)
    close = close_mod
    opening = {int(r["frame"]) for r in mod_rows if r["opening"] == "1"}
    wipe_start = close + a.cut
    wipe_end = wipe_start + a.wipe
    total = len(mod_rows)
    if len(van_rows) < wipe_end:
        raise SystemExit(f"vanilla run has {len(van_rows)} frames, needs {wipe_end}")

    dm = decoder(a.mod)
    dv = decoder(a.vanilla)
    enc = encoder(a.out, a.crf, a.preset)
    psnr = []
    lines = []
    for f in range(total):
        m = next_frame(dm)
        if m is None:
            raise SystemExit(f"mod video ended at frame {f}")
        v = next_frame(dv) if f < wipe_end else None
        if f < close:
            score = cv2.PSNR(m, v)
            psnr.append((f, score))
            frame = m
        elif f < wipe_start:
            frame = v
        elif f < wipe_end:
            t = (f - wipe_start) / (a.wipe - 1)
            x = int(round(W * (1 - (1 - t) ** 3)))
            lines.append((f, x))
            frame = wipe(m, v, x, a.soft, a.line, a.line_alpha)
        else:
            frame = m
        enc.stdin.write(frame.tobytes())
    enc.stdin.close()
    code = enc.wait()
    dm.kill()
    dv.kill()

    def summary(items, label):
        if not items:
            return f"{label}: no frames"
        worst = min(items, key=lambda it: it[1])
        finite = [s for _, s in items if s != float("inf") and s < 1000]
        mean = sum(finite) / len(finite) if finite else float("inf")
        below = sum(1 for _, s in items if s < a.psnr_min)
        return (f"{label}: {len(items)} frames, min {worst[1]:.2f} dB at frame {worst[0]}, mean {mean:.2f} dB, "
                f"{below} frames below {a.psnr_min} dB")

    open_pad = set()
    for f in opening:
        open_pad.update(range(f - 2, f + 3))
    report.append(summary(psnr, "PSNR mod vs vanilla before close (all)"))
    report.append(summary([it for it in psnr if it[0] not in open_pad],
                          "PSNR before close, opening animation excluded"))
    if opening:
        report.append(f"opening animation frames in the mod run: {min(opening)}-{max(opening)} ({len(opening)} frames)")
    report.append(f"frames {close}-{wipe_start - 1}: vanilla only; wipe {wipe_start}-{wipe_end - 1}; mod from {wipe_end} "
                  f"to {total - 1}")
    report.append("wipe x by frame: " + " ".join(f"{f}:{x}" for f, x in lines))
    report.append(f"output {a.out}: {total} frames ({total / FPS:.2f} s), ffmpeg exit {code}")
    text = "\n".join(report)
    Path(str(a.out) + ".compose.txt").write_text(text + "\n", encoding="utf-8")
    with open(str(a.out) + ".psnr.csv", "w", encoding="utf-8") as f:
        f.write("frame,psnr,opening\n")
        for fr, s in psnr:
            f.write(f"{fr},{s:.3f},{1 if fr in opening else 0}\n")
    print(text)


if __name__ == "__main__":
    main()
