import argparse
import json
import pathlib

HERE = pathlib.Path(__file__).resolve().parent


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--resolved", required=True)
    parser.add_argument("--cache", required=True)
    parser.add_argument("--platform", required=True)
    parser.add_argument("--set", required=True)
    parser.add_argument("--jar", default="")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    data = json.loads(pathlib.Path(args.resolved).read_text("utf-8"))[args.platform]
    wanted = json.loads((HERE / "sets.json").read_text("utf-8"))[args.set]
    swaps = dict(m.split("=") for m in wanted if "=" in m)
    wanted = [m.split("=")[0] for m in wanted]
    missing = [m for m in wanted if m not in data["mods"]]
    queue = [m for m in wanted if m in data["mods"]]
    if args.platform.startswith("fabric"):
        queue.append("fabric-api")
    chosen = []
    while queue:
        name = queue.pop(0)
        if name not in chosen:
            chosen.append(name)
            queue.extend(data["requires"].get(name, []))
    chosen = [swaps.get(n, n) for n in chosen]
    entries = [data["mods"].get(n) or data["libraries"][n] for n in chosen]
    folder = pathlib.Path(args.cache) / args.platform
    files = [(folder / e["file"]).as_posix() for e in entries]
    if args.jar:
        files.append(args.jar)
    pathlib.Path(args.out).write_text("\n".join(files) + "\n", "utf-8")
    print(json.dumps({"platform": args.platform, "set": args.set, "missing": missing,
                      "mods": {n: e["version"] for n, e in zip(chosen, entries)}}))


main()
