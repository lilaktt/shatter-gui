import argparse
import json
import pathlib
import re
import sys

FAILED = re.compile(r"Could not (draw|re-extract|capture) closing screen")
GL_ERROR = re.compile(r"GL_INVALID|GL error")
RESOLVED = ("modmenu", "keybinds", "xaero_minimap_settings", "xaero_waypoints")
OVERLAYS = {"rei", "emi", "ipn", "jei"}
FEW_PIXELS = 1500
FEW_CHANGES = 0.01
MOVED = 5000
EARLY = {"fly1": 0.03, "fly2": 0.12, "gather1": 0.03, "gather5": 0.12}
ARRIVED = 0.95


def segments(log):
    parts, name = {}, None
    for line in log:
        mark = re.search(r"\[Compat\] (BEGIN|END) (\S+) (\S+)", line)
        if mark:
            name = (mark[2], mark[3]) if mark[1] == "BEGIN" else None
        elif name:
            parts.setdefault(name, []).append(line)
    return parts


def checks(run):
    rows = [json.loads(line) for line in (run / "results.jsonl").read_text("utf-8").splitlines()]
    parts = segments((run / "game.log").read_text("utf-8", errors="replace").splitlines())
    images = json.loads((run / "compare.json").read_text("utf-8"))
    mods = set(json.loads((run / "set.json").read_text("utf-8"))["mods"])
    for row in rows:
        if row["kind"] not in ("cycle", "gather") or "error" in row or row.get("opened") is False:
            continue
        kind, name = row["kind"], row["id"]
        screen = name.split("_", 1)[1]
        lines = parts.get((kind, name), [])
        if screen in RESOLVED:
            closed = row["closeEffects"] > 0 and row.get("spawned", True)
            yield f"{kind} {name}", "closes with an effect", closed, ""
            warned = [line for line in lines if FAILED.search(line)]
            yield f"{kind} {name}", "no warning in the log", not warned, warned[0].strip()[-120:] if warned else ""
        image = images.get(name)
        if screen == "modmenu":
            wrong = [line for line in lines if GL_ERROR.search(line)]
            yield f"{kind} {name}", "no deleted textures", not wrong, f"{len(wrong)} GL errors" if wrong else ""
            if kind == "cycle" and image:
                yield f"{kind} {name}", "icons as on the screen", image["changedShare"] < FEW_CHANGES, f"{image['changedShare']:.1%} changed"
        if kind != "cycle" or not image or "overlay" not in image or "spatial-gui" in mods:
            continue
        if mods & OVERLAYS and image["overlay"] > FEW_PIXELS:
            yield f"{kind} {name}", "overlays in the shards", image["overlayLost"] <= FEW_PIXELS, f"lost {image['overlayLost']} of {image['overlay']}"
        if mods & OVERLAYS and image["overlay"] > FEW_PIXELS and "tooltip" not in screen:
            shares = image.get("ready", {})
            for moment, limit in EARLY.items():
                if moment in shares:
                    yield f"{kind} {name}", f"not ready at {moment}", shares[moment] <= limit, f"{shares[moment]:.1%} of the overlay is already in place"
            if "landed" in shares:
                yield f"{kind} {name}", "there with the window", shares["landed"] >= ARRIVED, f"{shares['landed']:.1%} of the overlay is in place"
        if "emi" in mods and "movedAfterFlyIn" in image and "tooltip" in screen:
            yield f"{kind} {name}", "list in place after flying in", None, "tooltip of the hovered item covers the list"
        elif "emi" in mods and "movedAfterFlyIn" in image:
            yield f"{kind} {name}", "list in place after flying in", image["movedAfterFlyIn"] <= MOVED, f"{image['movedAfterFlyIn']} pixels differ"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("runs", nargs="+")
    parser.add_argument("--quiet", action="store_true")
    args = parser.parse_args()
    failures = 0
    for run in map(pathlib.Path, args.runs):
        found = [{"scenario": a, "check": b, "passed": None if c is None else bool(c), "detail": d} for a, b, c, d in checks(run)]
        skipped = [entry for entry in found if entry["passed"] is None]
        found = [entry for entry in found if entry["passed"] is not None]
        bad = [entry for entry in found if not entry["passed"]]
        failures += len(bad)
        (run / "expect.json").write_text(json.dumps(found + skipped, indent=1), "utf-8")
        print(f"== {run.name}: {'FAILED' if bad else 'passed' if found else 'nothing to check'}, {len(found) - len(bad)} of {len(found)}, skipped {len(skipped)}")
        for entry in [] if args.quiet else bad:
            print(f"   {entry['scenario']:40} {entry['check']:30} {entry['detail']}")
    sys.exit(1 if failures else 0)


main()
