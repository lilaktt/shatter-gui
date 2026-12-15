import csv
import math
import statistics
import sys


def main(path):
    rows = list(csv.DictReader(open(path, encoding="utf-8")))
    pts = [[float(x) for x in r["probe"].split()] if r["probe"] else [] for r in rows]
    ticks = [int(r["clientTicks"]) for r in rows]
    inside, boundary, starts = [], [], 0
    frames = 0
    for i in range(2, len(rows)):
        if float(rows[i]["rate"]) > 0.999 or not (pts[i] and pts[i - 1] and pts[i - 2]):
            continue
        frames += 1
        cross_now = ticks[i] != ticks[i - 1]
        cross_before = ticks[i - 1] != ticks[i - 2]
        n = min(len(pts[i]), len(pts[i - 1]), len(pts[i - 2])) // 3
        for k in range(n):
            a, b, c = (pts[j][3 * k:3 * k + 3] for j in (i - 2, i - 1, i))
            d1 = math.dist(a, b)
            d2 = math.dist(b, c)
            if d1 < 1e-3:
                if d2 >= 1e-3:
                    starts += 1
                continue
            v1 = d1 / float(rows[i - 1]["deltaTicks"])
            v2 = d2 / float(rows[i]["deltaTicks"])
            ratio = v2 / v1
            if not cross_now and not cross_before:
                inside.append(ratio)
            elif cross_now:
                boundary.append(ratio)
    if not inside:
        print("no slow-motion frames with moving shards")
        return
    q = sorted(boundary)
    print(f"slow-motion frames: {frames}; inside a tick: {len(inside)} steps, speed ratio {min(inside):.4f}..{max(inside):.4f}; "
          f"at tick boundaries: {len(boundary)} steps, median {statistics.median(q):.3f}, 5-95% {q[len(q) // 20]:.3f}.."
          f"{q[len(q) * 19 // 20]:.3f}, max {q[-1]:.2f}; shard steps starting from rest (< 0.001 block/frame): {starts}")


if __name__ == "__main__":
    main(sys.argv[1])
