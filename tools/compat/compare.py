import argparse
import json
import pathlib

import numpy as np
from PIL import Image, ImageDraw

THRESHOLD = 24
CELL = 20
CHEST_LID = (800, 130, 1120, 320)
ENCHANTING_BOOK = (840, 220, 1080, 300)
MOVING_BLOCKS = {"_chest": CHEST_LID, "_enchanting": ENCHANTING_BOOK}


def load(path, mode="RGB"):
    return np.asarray(Image.open(path).convert(mode), dtype=np.int16)


def differs(a, b):
    return np.abs(a - b).max(axis=2) > THRESHOLD


def boxes(mask, limit=8):
    h, w = mask.shape
    rows, cols = h // CELL, w // CELL
    cells = mask[:rows * CELL, :cols * CELL].reshape(rows, CELL, cols, CELL).sum(axis=(1, 3)) > CELL * CELL * 0.06
    seen = np.zeros_like(cells)
    found = []
    for y in range(rows):
        for x in range(cols):
            if not cells[y, x] or seen[y, x]:
                continue
            stack, part = [(y, x)], []
            seen[y, x] = True
            while stack:
                cy, cx = stack.pop()
                part.append((cy, cx))
                for ny in range(max(0, cy - 1), min(rows, cy + 2)):
                    for nx in range(max(0, cx - 1), min(cols, cx + 2)):
                        if cells[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
            ys = [p[0] for p in part]
            xs = [p[1] for p in part]
            box = [min(xs) * CELL, min(ys) * CELL, (max(xs) + 1) * CELL, (max(ys) + 1) * CELL]
            found.append((int(mask[box[1]:box[3], box[0]:box[2]].sum()), box))
    return [b for _, b in sorted(found, reverse=True)[:limit]]


def ready(shots, name, screen, overlay):
    found = {}
    for moment in ("fly1", "fly2", "fly3", "gather1", "gather5", "landed"):
        file = shots / f"{name}_{moment}.png"
        if file.exists():
            found[moment] = round(float((overlay & ~differs(screen, load(file))).sum() / max(1, overlay.sum())), 4)
    return found


def compare(shots, name, panel):
    screen = load(shots / f"{name}_screen.png")
    capture = load(shots / f"{name}_capture.png", "RGBA")
    alpha = capture[..., 3:].astype(np.float32) / 255
    kind, fewest, content, wrong, rebuilt = None, None, None, None, None
    for file in sorted(shots.glob(f"{name}_blank_*.png")):
        blank = load(file)
        seen = differs(screen, blank)
        redrawn = np.clip(blank * (1 - alpha) + capture[..., :3], 0, 255).astype(np.int16)
        bad = differs(screen, redrawn)
        content = seen if content is None else content & seen
        wrong = bad if wrong is None else wrong & bad
        if fewest is None or seen.sum() < fewest:
            kind, fewest, rebuilt = file.stem.rsplit("_", 1)[1], seen.sum(), redrawn
    covered = alpha[..., 0] > 0.03
    lost = content & ~covered & wrong
    result = {"background": kind, "content": int(content.sum()), "captured": int(covered.sum()),
              "lost": int(lost.sum()), "changed": int((wrong & covered).sum()),
              "lostShare": round(float(lost.sum() / max(1, content.sum())), 4),
              "changedShare": round(float((wrong & covered).sum() / max(1, covered.sum())), 4),
              "lostBoxes": boxes(lost), "changedBoxes": boxes(wrong & covered, 5)}
    if panel:
        h, w = content.shape
        x0, y0, x1, y1 = int(panel[0] * w), int(panel[1] * h), int(np.ceil(panel[2] * w)), int(np.ceil(panel[3] * h))
        outside = np.ones_like(content)
        outside[y0:y1, x0:x1] = False
        result["outsideContent"] = int((content & outside).sum())
        result["outsideLost"] = int((lost & outside).sum())
        for left, top, right, bottom in (box for screen_name, box in MOVING_BLOCKS.items() if name.endswith(screen_name)):
            outside[top:bottom, left:right] = False
        result["overlay"] = int((content & outside).sum())
        result["overlayLost"] = int((lost & outside).sum())
        result["ready"] = ready(shots, name, screen, content & outside)
        gathered = shots / f"{name}_gathered.png"
        if gathered.exists():
            result["movedAfterFlyIn"] = int((differs(screen, load(gathered)) & outside).sum())
    return result, screen, capture, rebuilt, lost, wrong & covered


def sheet(screen, capture, rebuilt, lost, changed, title, out, extra):
    h, w = lost.shape
    ys, xs = np.mgrid[0:h, 0:w]
    checker = np.where(((ys // 24 + xs // 24) % 2)[..., None] == 0, 90, 130).astype(np.float32)
    alpha = capture[..., 3:].astype(np.float32) / 255
    seen = np.clip(checker * (1 - alpha) + capture[..., :3], 0, 255)
    marks = (screen * 0.35).astype(np.float32)
    marks[lost] = (255, 40, 40)
    marks[changed] = (255, 220, 0)
    tiles = [("screen", screen), ("captured into the shards", seen), ("red: lost, yellow: changed", marks)]
    tiles += [(label, load(path)) for label, path in extra if path.exists()]
    tw, th = 800, 450
    rows = (len(tiles) + 2) // 3
    image = Image.new("RGB", (tw * 3, (th + 22) * rows + 24), (20, 20, 24))
    draw = ImageDraw.Draw(image)
    draw.text((8, 6), title, fill=(255, 255, 255))
    for i, (label, data) in enumerate(tiles):
        x, y = (i % 3) * tw, 24 + (i // 3) * (th + 22)
        draw.text((x + 8, y + 5), label, fill=(200, 200, 200))
        tile = Image.fromarray(np.clip(data, 0, 255).astype(np.uint8)).resize((tw - 4, th), Image.BILINEAR)
        image.paste(tile, (x, y + 22))
    image.save(out, quality=88)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("runs", nargs="+")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    out = pathlib.Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    for run in map(pathlib.Path, args.runs):
        rows = [json.loads(line) for line in (run / "results.jsonl").read_text("utf-8").splitlines()]
        found = {}
        for row in rows:
            name = row["id"]
            if row["kind"] != "cycle" or not (run / "shots" / f"{name}_capture.png").exists():
                continue
            result, *images = compare(run / "shots", name, row.get("panel"))
            found[name] = result
            shots = run / "shots"
            sheet(*images, f"{run.name} {name} {row.get('screen')}", out / f"{run.name}__{name}.jpg",
                  [("first frame after closing", shots / f"{name}_t1.png"), ("gathering, tick 1", shots / f"{name}_gather1.png"),
                   ("gathering, tick 5", shots / f"{name}_gather5.png")])
            print(f"{run.name:50} {name:28} lost {result['lostShare']:.1%} changed {result['changedShare']:.1%}"
                  f" outside panel {result.get('outsideLost', '-')}/{result.get('outsideContent', '-')} lost at {result['lostBoxes'][:4]}")
        (run / "compare.json").write_text(json.dumps(found, indent=1), "utf-8")


main()
