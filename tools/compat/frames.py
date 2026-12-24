import argparse
import pathlib
import re
import sys

import numpy as np
from PIL import Image

THRESHOLD = 24
ALLOWED = 0.002


def frames(folder):
    found = {}
    for file in sorted(pathlib.Path(folder).rglob("*.png")):
        name = re.search(r"flyframe_\w+", file.stem)
        if name:
            found[name[0]] = file
    return found


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("before")
    parser.add_argument("after")
    parser.add_argument("--sheet")
    args = parser.parse_args()
    before, after = frames(args.before), frames(args.after)
    names = sorted(before.keys() & after.keys())
    bad, rows = 0, []
    for name in names:
        old, new = (Image.open(side[name]).convert("RGB") for side in (before, after))
        a, b = (np.asarray(image, dtype=np.int16) for image in (old, new))
        difference = np.abs(a - b).max(axis=2)
        share = float((difference > THRESHOLD).mean())
        bad += share > ALLOWED
        rows.append((share, name, old, new, difference))
        print(f"{name:36} {share:8.3%} of pixels differ, largest difference {difference.max()}")
    print(f"{len(names)} frames, {bad} differ by more than {ALLOWED:.1%}; only before: {len(before.keys() - after.keys())}, only after: {len(after.keys() - before.keys())}")
    if args.sheet and rows:
        tw, th = 640, 360
        worst = sorted(rows, key=lambda row: row[0], reverse=True)[:6]
        sheet = Image.new("RGB", (tw * 3, th * len(worst)))
        for i, (_, _, old, new, difference) in enumerate(worst):
            marks = Image.fromarray(np.clip(difference * 4, 0, 255).astype(np.uint8)).convert("RGB")
            for x, image in enumerate((old, new, marks)):
                sheet.paste(image.resize((tw, th), Image.BILINEAR), (x * tw, i * th))
        sheet.save(args.sheet, quality=88)
    sys.exit(1 if bad or not names else 0)


main()
