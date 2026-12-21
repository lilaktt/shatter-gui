import argparse
import json
import pathlib

WORDS = {"OK": "OK", "NOTE": "ЗАУВАЖЕННЯ", "ERROR": "ПОМИЛКА", "SKIP": "пропущено"}
ORDER = ["OK", "NOTE", "SKIP", "ERROR"]
GROUPS = [("cycle plain", "Екран і закриття"), ("gather plain", "Збирання (opening glass)"), ("stress plain", "20 разів, швидко, E, перемикання"),
          ("containers", "applyTo = containers"), ("cycle shaders", "Шейдери: екран і закриття"), ("gather shaders", "Шейдери: збирання"),
          ("stress shaders", "Шейдери: 20 разів, швидко, E, перемикання")]


def place(scenario):
    kind, _, name = scenario.partition(" ")
    if kind == "run":
        return "run", "run"
    if kind == "containers":
        return "containers", name
    tag, _, case = name.partition("_")
    if kind in ("cycle", "gather"):
        return f"{kind} {tag}", case
    return f"stress {tag}", f"{kind} {case}".strip()


def worst(verdicts):
    return max(verdicts, key=ORDER.index)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("runs")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    short, full, total = [], [], {}
    heads = [title for _, title in GROUPS]
    short.append("| Платформа | Набір | " + " | ".join(heads) + " |")
    short.append("|" + "---|" * (len(heads) + 2))
    for run in sorted(pathlib.Path(args.runs).iterdir()):
        if not (run / "verdict.json").exists() or "smoke" in run.name or "_perf" in run.name:
            continue
        data = json.loads((run / "verdict.json").read_text("utf-8"))
        platform, name, _ = run.name.split("_", 2)
        cells = {}
        for row in data["rows"]:
            group, case = place(row["scenario"])
            cells.setdefault(group, {})[case] = row["verdict"]
            total[row["verdict"]] = total.get(row["verdict"], 0) + 1
        line = []
        for key, _ in GROUPS:
            group = cells.get(key)
            if not group:
                line.append("-")
                continue
            counts = {v: list(group.values()).count(v) for v in ORDER}
            line.append(f"{WORDS[worst([v for v in group.values() if v != 'SKIP'] or ['SKIP'])]} ({', '.join(f'{WORDS[v]} {n}' for v, n in counts.items() if n)})")
        short.append(f"| {platform} | {name}{'' if data['finished'] else ' (не завершено)'} | " + " | ".join(line) + " |")
        full.append(f"\n### {platform}, {name}\n")
        screens = [k for k, _ in GROUPS if not k.startswith("stress") and k in cells]
        titles = dict(GROUPS)
        full.append("| Екран | " + " | ".join(titles[k] for k in screens) + " |")
        full.append("|" + "---|" * (len(screens) + 1))
        for case in dict.fromkeys(c for k in screens for c in cells[k]):
            full.append(f"| {case} | " + " | ".join(WORDS.get(cells[k].get(case), "-") for k in screens) + " |")
        for key in ("stress plain", "stress shaders"):
            if key in cells:
                full.append(f"\n{titles[key]}: " + ", ".join(f"{c} {WORDS[v]}" for c, v in cells[key].items()))
    pathlib.Path(args.out).write_text("\n".join(short) + "\n\n" + json.dumps(total) + "\n" + "\n".join(full) + "\n", "utf-8")
    print("\n".join(short))
    print(total)


main()
