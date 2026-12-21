import argparse
import json
import pathlib
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://api.modrinth.com/v2"
HERE = pathlib.Path(__file__).resolve().parent
RANK = {"release": 0, "beta": 1, "alpha": 2}


def get(path, **query):
    url = API + path + ("?" + urllib.parse.urlencode(query) if query else "")
    request = urllib.request.Request(url, headers={"User-Agent": "mod-compat-check/1.0"})
    for attempt in range(5):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                return json.load(response)
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return None
            if error.code != 429 and error.code < 500:
                raise
        except urllib.error.URLError:
            pass
        time.sleep(3 * (attempt + 1))
    raise RuntimeError("no answer from " + url)


def versions(project, platform):
    found = get(f"/project/{urllib.parse.quote(project)}/version",
                loaders=json.dumps([platform["loader"]]), game_versions=json.dumps([platform["mc"]]))
    return found or []


def newest(found):
    best = min(RANK[v["version_type"]] for v in found)
    return max((v for v in found if RANK[v["version_type"]] == best), key=lambda v: v["date_published"])


def entry(version, project, why):
    file = next((f for f in version["files"] if f["primary"]), version["files"][0])
    return {"slug": project["slug"], "title": project["title"], "project": project["id"], "version": version["version_number"],
            "version_id": version["id"], "type": version["version_type"], "published": version["date_published"][:10],
            "file": file["filename"], "url": file["url"], "sha512": file["hashes"]["sha512"], "sha1": file["hashes"]["sha1"],
            "size": file["size"], "why": why, "license": project["license"]["id"],
            "incompatible": [d["project_id"] for d in version["dependencies"] if d["dependency_type"] == "incompatible"]}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    spec = json.loads((HERE / "candidates.json").read_text("utf-8"))
    projects = {}

    def project(key):
        if key not in projects:
            projects[key] = get("/project/" + urllib.parse.quote(key))
        return projects[key]

    result = {}
    for platform in spec["platforms"]:
        mods, missing, requires = {}, {}, {}
        for name, slugs in spec["candidates"].items():
            chosen = None
            for slug in slugs:
                info = project(slug)
                if info is None:
                    continue
                found = versions(slug, platform)
                if found:
                    chosen = newest(found)
                    mods[name] = entry(chosen, info, "candidate")
                    mods[name]["deps"] = chosen["dependencies"]
                    break
            if chosen is None:
                known = [s for s in slugs if project(s) is not None]
                missing[name] = "no version for this loader and game version: " + ", ".join(known) if known else "no such project"
        libraries, problems = {}, []
        queue = [(name, d) for name, m in mods.items() for d in m["deps"]]
        own = {m["project"]: name for name, m in mods.items()}
        while queue:
            parent, dep = queue.pop(0)
            if dep["dependency_type"] != "required":
                continue
            pid = dep["project_id"]
            pinned = get("/version/" + dep["version_id"]) if dep.get("version_id") else None
            if pid is None and pinned:
                pid = pinned["project_id"]
            requires.setdefault(parent, [])
            if pid in own:
                requires[parent].append(own[pid])
                target = mods if own[pid] in mods else libraries
                if pinned and pinned["id"] != target[own[pid]]["version_id"]:
                    problems.append(f"{parent} pins {own[pid]} {pinned['version_number']}, newest was {target[own[pid]]['version']}")
                    target[own[pid]] = {**entry(pinned, project(pid), "pinned by " + parent), "deps": pinned["dependencies"]}
                continue
            info = project(pid)
            found = versions(pid, platform)
            if not found:
                problems.append(f"{parent} requires {info['slug']}: no version for {platform['id']}")
                continue
            lib = entry(newest(found), info, "required by " + parent)
            libraries[info["slug"]] = lib
            own[pid] = info["slug"]
            requires[parent].append(info["slug"])
            queue.extend((info["slug"], d) for d in newest(found)["dependencies"])
        for m in [*mods.values(), *libraries.values()]:
            m.pop("deps", None)
            m["incompatible"] = [own[p] for p in m["incompatible"] if p in own]
        result[platform["id"]] = {"platform": platform, "mods": mods, "libraries": libraries, "missing": missing,
                                  "requires": requires, "problems": problems}
        print("==", platform["id"], len(mods), "mods", len(libraries), "libraries")
        for name, m in sorted(mods.items()):
            print(f"  {name:24} {m['version']:38} {m['type']:8} {m['published']} {m['file']}"
                  + (f"  incompatible with {m['incompatible']}" if m["incompatible"] else ""))
        for name, m in sorted(libraries.items()):
            print(f"  + {name:22} {m['version']:38} {m['type']:8} {m['why']}")
        for name, why in missing.items():
            print(f"  - {name:22} {why}")
        for p in problems:
            print("  ! " + p)
    out = pathlib.Path(args.out).expanduser()
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(result, indent=1, ensure_ascii=False), "utf-8")


main()
