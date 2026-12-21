import argparse
import hashlib
import json
import pathlib
import urllib.request


def digest(path, name):
    value = hashlib.new(name)
    with open(path, "rb") as stream:
        for block in iter(lambda: stream.read(1 << 20), b""):
            value.update(block)
    return value.hexdigest()


def verified(path, mod):
    return path.is_file() and path.stat().st_size == mod["size"] and digest(path, "sha512") == mod["sha512"] \
        and digest(path, "sha1") == mod["sha1"]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--resolved", required=True)
    parser.add_argument("--cache", default="~/shatter-ci/compat/cache")
    parser.add_argument("--platforms", default="")
    args = parser.parse_args()
    resolved = json.loads(pathlib.Path(args.resolved).expanduser().read_text("utf-8"))
    chosen = [p for p in args.platforms.split(",") if p] or list(resolved)
    bad = []
    for platform in chosen:
        folder = pathlib.Path(args.cache).expanduser() / platform
        folder.mkdir(parents=True, exist_ok=True)
        mods = [*resolved[platform]["mods"].values(), *resolved[platform]["libraries"].values()]
        got = 0
        for mod in mods:
            target = folder / pathlib.PurePosixPath(mod["file"]).name
            if verified(target, mod):
                continue
            part = target.with_suffix(".part")
            request = urllib.request.Request(mod["url"], headers={"User-Agent": "mod-compat-check/1.0"})
            with urllib.request.urlopen(request, timeout=120) as response, open(part, "wb") as out:
                while block := response.read(1 << 20):
                    out.write(block)
            if verified(part, mod):
                part.replace(target)
                got += 1
            else:
                part.unlink()
                bad.append(f"{platform} {mod['file']}")
        size = sum(f.stat().st_size for f in folder.glob("*.jar")) / 1e6
        print(f"{platform}: {len(mods)} files, {got} downloaded, sha512 and sha1 match, {size:.0f} MB")
    if bad:
        raise SystemExit("hash mismatch: " + ", ".join(bad))


main()
