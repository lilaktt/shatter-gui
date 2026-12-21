import argparse
import json
import pathlib
import urllib.parse
import urllib.request


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--resolved", required=True)
    parser.add_argument("--platform", required=True)
    parser.add_argument("--slug", required=True)
    parser.add_argument("--contains", required=True)
    parser.add_argument("--name", required=True)
    args = parser.parse_args()
    path = pathlib.Path(args.resolved)
    data = json.loads(path.read_text("utf-8"))
    target = data[args.platform]
    query = urllib.parse.urlencode({"loaders": json.dumps([target["platform"]["loader"]]),
                                    "game_versions": json.dumps([target["platform"]["mc"]])})
    request = urllib.request.Request(f"https://api.modrinth.com/v2/project/{args.slug}/version?{query}",
                                     headers={"User-Agent": "mod-compat-check/1.0"})
    with urllib.request.urlopen(request, timeout=60) as response:
        versions = json.load(response)
    found = [v for v in versions if args.contains in v["version_number"]]
    if not found:
        raise SystemExit(f"{args.platform}: no {args.slug} {args.contains}, there are {[v['version_number'] for v in versions[:6]]}")
    version = found[0]
    file = next((f for f in version["files"] if f["primary"]), version["files"][0])
    base = dict(target["mods"][args.slug])
    base.update(version=version["version_number"], version_id=version["id"], type=version["version_type"],
                published=version["date_published"][:10], file=file["filename"], url=file["url"], sha512=file["hashes"]["sha512"],
                sha1=file["hashes"]["sha1"], size=file["size"], why="exact version required by another mod")
    target["mods"][args.name] = base
    path.write_text(json.dumps(data, indent=1, ensure_ascii=False), "utf-8")
    print(args.platform, args.name, base["version"], base["type"])


main()
