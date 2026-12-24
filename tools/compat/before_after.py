import argparse
import json
import pathlib

ORDER = {"OK": 0, "NOTE": 1, "SKIP": 1, "ERROR": 2}
WORDS = {"OK": "OK", "NOTE": "ЗАУВАЖЕННЯ", "ERROR": "ПОМИЛКА", "SKIP": "пропущено"}


def load(run):
    verdict = json.loads((run / "verdict.json").read_text("utf-8"))
    rows = {row["scenario"]: row for row in verdict["rows"]}
    expect = run / "expect.json"
    checks = json.loads(expect.read_text("utf-8")) if expect.exists() else []
    return verdict["finished"], rows, checks


def counts(rows, names):
    found = {}
    for name in names:
        word = WORDS[rows[name]["verdict"]]
        found[word] = found.get(word, 0) + 1
    return ", ".join(f"{word} {n}" for word, n in sorted(found.items(), key=lambda item: -item[1]))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("folder")
    parser.add_argument("--tag", default="new")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    folder = pathlib.Path(args.folder)
    lines = ["| Платформа, набір | Спільні перевірки: було | Спільні перевірки: стало | Краще / гірше | Нові перевірки етапу 1: було | стало | Лише в новому прогоні |",
             "|---|---|---|---|---|---|---|"]
    changes = []
    for new in sorted(folder.glob(f"*_functional_{args.tag}")):
        old = folder / new.name[:-len(args.tag) - 1]
        if not (new / "verdict.json").exists() or not (old / "verdict.json").exists():
            continue
        done_new, rows_new, checks_new = load(new)
        done_old, rows_old, checks_old = load(old)
        both = [name for name in rows_new if name in rows_old]
        better = [name for name in both if ORDER[rows_new[name]["verdict"]] < ORDER[rows_old[name]["verdict"]]]
        worse = [name for name in both if ORDER[rows_new[name]["verdict"]] > ORDER[rows_old[name]["verdict"]]]
        changes += [(new.name, name, rows_old[name], rows_new[name]) for name in better + worse]
        passed = lambda checks: f"{sum(c['passed'] is True for c in checks)} з {sum(c['passed'] is not None for c in checks)}" + (
            f", пропущено {sum(c['passed'] is None for c in checks)}" if any(c['passed'] is None for c in checks) else "")
        only = [name for name in rows_new if name not in rows_old]
        platform, rest = new.name.split("_", 1)
        label = f"{platform}, {rest.rsplit('_functional', 1)[0]}" + ("" if done_new else " (не завершено)")
        lines.append(f"| {label} | {counts(rows_old, both)} | {counts(rows_new, both)} | {len(better)} / {len(worse)} | "
                     f"{passed(checks_old)} | {passed(checks_new)} | {counts(rows_new, only) if only else '-'} |")
    lines += ["", "Що змінилося в спільних перевірках:", ""]
    for run, name, old, new in changes:
        why = " | ".join(new["why"])[:160] or "-"
        lines.append(f"- `{run}` {name}: {WORDS[old['verdict']]} → {WORDS[new['verdict']]}. Стало: {why}")
    pathlib.Path(args.out).write_text("\n".join(lines) + "\n", "utf-8")
    print("\n".join(lines))


main()
