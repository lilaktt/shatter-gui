import argparse
import json
import pathlib
import re

BAD = re.compile(r"Mixin apply failed|InvalidInjectionException|InjectionError|ClassCastException|NoSuchMethodError|NoSuchFieldError|"
                 r"AbstractMethodError|IncompatibleClassChangeError|VerifyError|Mixin apply for mod .* failed|Could not draw closing screen")
TRACE = re.compile(r"^\s+at .*net\.shattergui\.(?!compatcheck|test)")
PROBLEM = re.compile(r"/(WARN|ERROR|FATAL)\]|^\S*(Exception|Error)(:|$)|GL_INVALID|GL error")
KNOWN = re.compile(r"narrator|flite|Ambiguity between|Can't keep up|is ahead|\[Compat\]|moved too quickly|No data fixer|"
                   r"Failed to fetch|yggdrasil|realms|Unable to retrieve|Profile|signature|text2speech|jna|Stack isn't a backpack|InvWrapper.getInv|Error executing task on Server|optimized vertex writing", re.I)
CHEST_LID = (780, 80, 1140, 320)


def segments(log):
    parts, name = {"startup": []}, "startup"
    for line in log:
        mark = re.search(r"\[Compat\] (BEGIN|END) (\S+) (\S+)", line)
        if mark:
            name = f"{mark[2]} {mark[3]}" if mark[1] == "BEGIN" else "between"
            parts.setdefault(name, [])
            continue
        parts[name].append(line)
    return parts


def inside(box, area):
    return box[0] >= area[0] and box[1] >= area[1] and box[2] <= area[2] and box[3] <= area[3]


def judge(row, lines, image):
    errors, notes = [], []
    kind = row["kind"]
    if "error" in row:
        return "SKIP", [row["error"]]
    if row.get("opened") is False:
        return "SKIP", [f"opened {row.get('screen')} instead"]
    if row.get("wavesLeft", 0) or row.get("shardsLeft", 0):
        errors.append(f"left {row['wavesLeft']} waves, {row['shardsLeft']} shards")
    if row.get("screenAfter", "none") != "none":
        errors.append(f"screen left: {row['screenAfter']}")
    if row.get("walked", 1) < 0.05:
        errors.append("the player does not move afterwards")
    if row.get("mouseGrabbed") is False:
        errors.append("mouse not grabbed")
    if kind == "cycle" and (not row.get("spawned") or row["closeEffects"] < 1):
        errors.append("no closing effect")
    if kind == "gather":
        if row["openEffects"] < 1:
            errors.append("no opening effect")
        if row["closeEffects"] < 1:
            errors.append("no closing effect")
    if kind == "containers":
        wanted = 1 if row["container"] else 0
        if min(row["closeEffects"], 1) != wanted:
            errors.append(f"applyTo=containers: container {row['container']}, closing effects {row['closeEffects']}")
    if kind == "repeat20" and row["openings"] < 20:
        notes.append(f"opened {row['openings']} of 20")
    if row.get("slowCloses"):
        notes.append(f"{row['slowCloses']} slow closes")
    bad = [line for line in lines if BAD.search(line) or TRACE.search(line)]
    if bad:
        errors.append("log: " + bad[0].strip()[:200])
    odd = [line for line in lines if PROBLEM.search(line) and not KNOWN.search(line) and line not in bad]
    if odd:
        groups = {}
        for line in odd:
            text = re.sub(r"^\[[^\]]+\] ", "", line).strip()[:200]
            groups[text] = groups.get(text, 0) + 1
        notes += [f"log x{n}: {text}" for text, n in list(groups.items())[:3]]
    if image:
        lost = image.get("outsideLost", image["lost"])
        only_lid = row["id"].endswith("_chest") and image["lostBoxes"] and all(inside(box, CHEST_LID) for box in image["lostBoxes"])
        if not only_lid and (image["lostShare"] > 0.02 or lost > 4000):
            notes.append(f"not in the shards: {image['lostShare']:.0%} at {image['lostBoxes'][:3]}")
        if image["changedShare"] > 0.04:
            notes.append(f"changed in the shards: {image['changedShare']:.0%} at {image['changedBoxes'][:2]}")
    return ("ERROR" if errors else "NOTE" if notes else "OK"), errors + notes


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("runs", nargs="+")
    parser.add_argument("--all", action="store_true")
    args = parser.parse_args()
    for run in map(pathlib.Path, args.runs):
        rows = [json.loads(line) for line in (run / "results.jsonl").read_text("utf-8").splitlines()]
        log = (run / "game.log").read_text("utf-8", errors="replace").splitlines()
        parts = segments(log)
        images = json.loads((run / "compare.json").read_text("utf-8")) if (run / "compare.json").exists() else {}
        in_world = "spatial-gui" in json.loads((run / "set.json").read_text("utf-8"))["mods"]
        out, counts = [], {}
        for row in rows:
            if row["kind"] in ("start", "discover", "shaders", "done", "failure", "perf"):
                if row["kind"] == "failure":
                    out.append({"scenario": "run", "verdict": "ERROR", "why": [row["error"]]})
                continue
            name = f"{row['kind']} {row['id']}"
            verdict, why = judge(row, parts.get(name, []), images.get(row["id"]) if row["kind"] == "cycle" and not (in_world and row.get("container")) else None)
            out.append({"scenario": name, "verdict": verdict, "why": why})
        for entry in out:
            counts[entry["verdict"]] = counts.get(entry["verdict"], 0) + 1
        finished = any(row["kind"] == "done" for row in rows)
        (run / "verdict.json").write_text(json.dumps({"finished": finished, "counts": counts, "rows": out}, indent=1), "utf-8")
        print(f"== {run.name}: {'finished' if finished else 'NOT FINISHED'} {counts}")
        for entry in out:
            if entry["verdict"] != "OK" or args.all:
                print(f"   {entry['verdict']:5} {entry['scenario']:36} {' | '.join(entry['why'])}")
        for name in ("startup", "between"):
            for line in parts.get(name, []):
                if BAD.search(line) or TRACE.search(line):
                    print(f"   {name}: {line.strip()[:220]}")


main()
