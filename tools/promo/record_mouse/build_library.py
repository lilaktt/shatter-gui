import argparse
import csv
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
REST_MS = 60.0
REST_PX = 1.0
START_PX = 2.0
MAX_STEP_PX_PER_MS = 12.0


def load(csv_path):
    t, x, y, b = [], [], [], []
    with open(csv_path, newline="", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            t.append(float(row["time_ms"]))
            x.append(float(row["x"]))
            y.append(float(row["y"]))
            b.append(int(row["buttons"]))
    return t, x, y, b


def rest_flags(t, x, y):
    n = len(t)
    rest = [False] * n
    j = 0
    for i in range(n):
        j = max(j, i)
        while j + 1 < n and math.hypot(x[j + 1] - x[i], y[j + 1] - y[i]) <= REST_PX:
            j += 1
        rest[i] = t[j] - t[i] >= REST_MS or (j == n - 1 and t[j] - t[i] >= REST_MS / 2)
    return rest


def edges(b, bit):
    down, up = [], []
    for i in range(1, len(b)):
        if b[i] & bit and not b[i - 1] & bit:
            down.append(i)
        if not b[i] & bit and b[i - 1] & bit:
            up.append(i)
    return down, up


def segment(t, x, y, b, slot):
    rest = rest_flags(t, x, y)
    n = len(t)
    moves = []
    i = 0
    while i < n and not rest[i]:
        i += 1
    while i < n:
        j = i + 1
        while j < n and math.hypot(x[j] - x[i], y[j] - y[i]) <= START_PX:
            j += 1
        if j >= n:
            break
        s = j - 1
        k = j
        while k < n and not rest[k]:
            k += 1
        if k >= n:
            break
        moves.append((s, k))
        i = k
    out = []
    downs, ups = edges(b, 1)
    for idx, (s, e) in enumerate(moves):
        d = math.hypot(x[e] - x[s], y[e] - y[s])
        dur = t[e] - t[s]
        if d < 0.4 * slot or dur < 60 or dur > 2500:
            continue
        path = sum(math.hypot(x[i + 1] - x[i], y[i + 1] - y[i]) for i in range(s, e))
        if path / d > 3:
            continue
        if any(math.hypot(x[i + 1] - x[i], y[i + 1] - y[i]) > MAX_STEP_PX_PER_MS * max(0.5, t[i + 1] - t[i])
               for i in range(s, e)):
            continue
        held = [b[i] & 1 for i in range(s, e + 1)]
        if all(held):
            kind = "drag"
        elif not any(held):
            kind = "free"
        else:
            continue
        entry = {"kind": kind, "s": s, "e": e}
        if kind == "free":
            nxt = next((p for p in downs if p > e), None)
            stop = moves[idx + 1][0] if idx + 1 < len(moves) else n - 1
            if nxt is not None and nxt <= stop and t[nxt] - t[e] <= 1200:
                rel = next((u for u in ups if u > nxt), None)
                if rel is not None:
                    entry["beforeMs"] = round(t[nxt] - t[e], 1)
                    entry["holdMs"] = round(t[rel] - t[nxt], 1)
                    nmove = next((m[0] for m in moves if m[0] >= rel), None)
                    if nmove is not None:
                        entry["afterMs"] = round(min(1000.0, t[nmove] - t[rel]), 1)
                    entry["shift"] = bool(b[nxt] & 8)
        out.append(entry)
    return out


def normalise(t, x, y, s, e, slot):
    dx, dy = x[e] - x[s], y[e] - y[s]
    d = math.hypot(dx, dy)
    c, si = dx / d, dy / d
    ts, xs, ys = [], [], []
    for i in range(s, e + 1):
        u, v = x[i] - x[s], y[i] - y[s]
        ts.append(round(t[i] - t[s], 3))
        xs.append(round((u * c + v * si) / slot, 5))
        ys.append(round((-u * si + v * c) / slot, 5))
    return d / slot, ts, xs, ys


def main():
    p = argparse.ArgumentParser(description="Cuts recorded mouse CSVs into moves and clicks for the promo director.")
    p.add_argument("--recordings", default=str(HERE / "recordings"))
    p.add_argument("--out", default=str(HERE.parent / "mouse-library.json"))
    a = p.parse_args()
    moves = []
    sources = []
    for csv_path in sorted(Path(a.recordings).glob("mouse-*.csv")):
        meta_path = csv_path.with_suffix(".json")
        meta = json.loads(meta_path.read_text(encoding="utf-8")) if meta_path.exists() else {}
        slot = 18.0 * meta.get("guiScale", 3)
        t, x, y, b = load(csv_path)
        found = segment(t, x, y, b, slot)
        for n, m in enumerate(found):
            length, ts, xs, ys = normalise(t, x, y, m["s"], m["e"], slot)
            item = {"id": f"{csv_path.stem}#{n + 1}", "kind": m["kind"], "length": round(length, 4), "t": ts, "x": xs,
                    "y": ys}
            for key in ("beforeMs", "holdMs", "afterMs", "shift"):
                if key in m:
                    item[key] = m[key]
            moves.append(item)
        sources.append({"file": csv_path.name, "moves": len(found), "rateHz": meta.get("rateHz"),
                        "guiScale": meta.get("guiScale", 3)})
    library = {"sources": sources, "moves": moves}
    Path(a.out).write_text(json.dumps(library, separators=(",", ":")), encoding="utf-8")
    free = sum(1 for m in moves if m["kind"] == "free")
    clicks = sum(1 for m in moves if "holdMs" in m)
    print(f"{len(moves)} moves ({free} free, {len(moves) - free} drags, {clicks} followed by a click) from "
          f"{len(sources)} recording(s) -> {a.out}")


if __name__ == "__main__":
    main()
