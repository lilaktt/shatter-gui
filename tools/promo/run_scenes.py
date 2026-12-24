import argparse
import io
import json
import os
import shlex
import subprocess
import sys
import tarfile
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
REMOTE = "shatter-ci/promo"
HOST = "pc"


def log(text):
    print(time.strftime("[%H:%M:%S] ") + text, flush=True)


def ssh(command, data=None, timeout=None, capture=True):
    return subprocess.run(["ssh", "-o", "ConnectTimeout=8", "-o", "BatchMode=yes", "-o", "ServerAliveInterval=15",
                           "-o", "ServerAliveCountMax=4", HOST, command], input=data, capture_output=capture,
                          timeout=timeout)


def pc_up():
    try:
        return ssh("uname -s", timeout=25).returncode == 0
    except subprocess.TimeoutExpired:
        return False


def required(spec):
    clips = []
    for s in spec["scenes"]:
        clips.append(s["name"])
        if s.get("vanilla"):
            clips.append(s["name"] + "_vanilla")
    return clips


def read_manifest(path):
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"clips": {}}


def write_manifest(path, data):
    tmp = path.with_suffix(".json.tmp")
    tmp.write_text(json.dumps(data, indent=2), encoding="utf-8")
    os.replace(tmp, path)


def pending(spec, manifest):
    clips = manifest.get("clips", {})
    todo = [c for c in required(spec) if not clips.get(c, {}).get("done")]
    for s in spec["scenes"]:
        if s.get("vanilla"):
            a, b = s["name"], s["name"] + "_vanilla"
            ca, cb = clips.get(a, {}), clips.get(b, {})
            same = ca.get("done") and cb.get("done") and (ca["machine"], ca["run"]) == (cb["machine"], cb["run"])
            if not same:
                for c in (a, b):
                    if c not in todo:
                        todo.append(c)
    order = required(spec)
    return sorted(todo, key=order.index)


def tar_bytes(entries):
    buf = io.BytesIO()
    with tarfile.open(fileobj=buf, mode="w") as tar:
        for local, arc in entries:
            tar.add(str(local), arcname=arc, filter=lambda ti: None if "__pycache__" in ti.name
                    or "/recordings/" in ti.name else ti)
    return buf.getvalue()


def sync_code(out_name, template_dir, template_name):
    data = tar_bytes([(HERE, "tools/promo"), (REPO / "platform-1.21.1" / "build.gradle", "platform-1.21.1/build.gradle"),
                      (REPO / ".gitignore", ".gitignore")])
    r = ssh(f"cd ~/{REMOTE} && rm -rf tools/promo && tar xf -", data=data, timeout=300)
    if r.returncode != 0:
        raise SystemExit("code sync to the PC failed: " + r.stderr.decode(errors="replace"))
    remote_template = f"~/{REMOTE}/promo-out/{out_name}/world-template/{template_name}"
    if ssh(f"test -d {remote_template}", timeout=60).returncode != 0:
        data = tar_bytes([(template_dir, f"promo-out/{out_name}/world-template/{template_name}")])
        r = ssh(f"cd ~/{REMOTE} && tar xf -", data=data, timeout=900)
        if r.returncode != 0:
            raise SystemExit("template sync to the PC failed")
        log(f"world template copied to the PC ({len(data) // 1024} KiB)")
    log("code synced to the PC")


def pull(out, out_name, local_manifest_path):
    r = ssh(f"cat ~/{REMOTE}/promo-out/{out_name}/manifest.json", timeout=60)
    if r.returncode != 0:
        return 0
    remote = json.loads(r.stdout.decode())
    local = read_manifest(local_manifest_path)
    got = 0
    for clip, entry in remote.get("clips", {}).items():
        mine = local["clips"].get(clip)
        if not entry.get("done") or (mine and mine.get("finished") == entry.get("finished")):
            continue
        cmd = f"cd ~/{REMOTE}/promo-out/{out_name} && tar cf - {shlex.quote(clip)}.mp4 {shlex.quote(clip)}.mp4.*"
        proc = subprocess.Popen(["ssh", "-o", "BatchMode=yes", HOST, cmd], stdout=subprocess.PIPE)
        with tarfile.open(fileobj=proc.stdout, mode="r|") as tar:
            tar.extractall(out, filter="data")
        proc.stdout.read()
        if proc.wait() != 0:
            log(f"pull of {clip} failed")
            continue
        local["clips"][clip] = entry
        write_manifest(local_manifest_path, local)
        got += 1
        log(f"pulled {clip} ({entry['machine']}, run {entry['run']})")
    cmd = f"cd ~/{REMOTE}/promo-out/{out_name} && tar cf - $(ls run-*.log session-*.events.log 2>/dev/null)"
    proc = subprocess.Popen(["ssh", "-o", "BatchMode=yes", HOST, cmd], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    try:
        with tarfile.open(fileobj=proc.stdout, mode="r|") as tar:
            for member in tar:
                member.name = "pc-" + member.name
                tar.extract(member, out, filter="data")
    except tarfile.ReadError:
        pass
    proc.stdout.read()
    proc.wait()
    return got


def run_pc(out_name, run_id, only, vanilla, timeout):
    args = ["-PpromoMachine=pc", f"-PpromoRun={run_id}", "-PpromoOnly=" + ",".join(only)]
    if vanilla:
        args.append("-PpromoMod=off")
    cmd = (f"cd ~/{REMOTE} && PROMO_OUT=$HOME/{REMOTE}/promo-out/{out_name} PROMO_TIMEOUT={timeout} "
           f"bash tools/promo/run-promo.sh {' '.join(shlex.quote(a) for a in args)}")
    log("PC session: " + " ".join(args))
    r = ssh(cmd, timeout=timeout + 600, capture=True)
    sys.stdout.write(r.stdout.decode(errors="replace")[-4000:])
    return r.returncode


def run_laptop(out, run_id, only, vanilla, timeout):
    args = ["-PpromoMachine=laptop", f"-PpromoRun={run_id}", "-PpromoOnly=" + ",".join(only)]
    if vanilla:
        args.append("-PpromoMod=off")
    env = dict(os.environ, PROMO_OUT=str(out.resolve()), PROMO_TIMEOUT=str(timeout))
    log("laptop session: " + " ".join(args))
    bash = os.environ.get("BASH", r"C:\Program Files\Git\bin\bash.exe")
    r = subprocess.run([bash, str(HERE / "run-promo-local.sh")] + args, env=env, cwd=str(REPO))
    return r.returncode


def main():
    p = argparse.ArgumentParser(description="Records every unfinished scene, resuming after a power cut.")
    p.add_argument("--out", default="promo-out/v2")
    p.add_argument("--scenes", default=str(HERE / "scenes.json"))
    p.add_argument("--template-from", default="promo-out/v1")
    p.add_argument("--machine", default="auto", choices=["auto", "pc", "laptop"])
    p.add_argument("--status", action="store_true")
    p.add_argument("--timeout", type=int, default=3600)
    a = p.parse_args()
    out = (REPO / a.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    spec = json.loads(Path(a.scenes).read_text(encoding="utf-8"))
    template_name = spec.get("template", "default")
    template_dir = out / "world-template" / template_name
    if not template_dir.exists():
        source = (REPO / a.template_from / "world-template" / template_name).resolve()
        if not source.exists():
            raise SystemExit(f"no world template {source}: run -PpromoMode=prepare first")
        import shutil
        shutil.copytree(source, template_dir)
        log(f"world template copied from {source}")
    manifest_path = out / "manifest.json"
    machine = a.machine
    up = pc_up() if machine in ("auto", "pc") else False
    if machine == "auto":
        machine = "pc" if up else "laptop"
    if machine == "pc" and not up:
        raise SystemExit("the PC does not answer over ssh")
    if up:
        pull(out, out.name, manifest_path)
    todo = pending(spec, read_manifest(manifest_path))
    log(f"machine {machine}; pending: {', '.join(todo) if todo else 'none'}")
    if a.status or not todo:
        return
    run_id = time.strftime("%Y%m%d-%H%M%S")
    names = [s["name"] for s in spec["scenes"]]
    vanilla_only = [c[:-len("_vanilla")] for c in todo if c.endswith("_vanilla")]
    mod_only = [c for c in todo if c in names]
    if machine == "pc":
        sync_code(out.name, template_dir, template_name)
    sessions = ([(vanilla_only, True)] if vanilla_only else []) + ([(mod_only, False)] if mod_only else [])
    for only, vanilla in sessions:
        if machine == "pc":
            code = run_pc(out.name, run_id, only, vanilla, a.timeout)
            pull(out, out.name, manifest_path)
        else:
            code = run_laptop(out, run_id, only, vanilla, a.timeout)
        if code != 0:
            log(f"session ended with exit {code}; run this script again to continue from the first unfinished scene")
            break
    left = pending(spec, read_manifest(manifest_path))
    log("all scenes recorded" if not left else f"still pending: {', '.join(left)}")
    sys.exit(0 if not left else 3)


if __name__ == "__main__":
    main()
