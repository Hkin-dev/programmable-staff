"""Prepare mapped client libraries using the pinned NeoForge installer profiles.

Only public version manifests, JARs, mappings and build tools are needed.
Nothing under build/neo-libraries goes into the player JAR.
"""

import concurrent.futures as cf
import hashlib
import json
import os
import re
import subprocess as sp
import zipfile

from compile_port import home, root, targets, jdk

kit = root / "build/neo-libraries"
libs = kit / "libs"
versions = json.loads((home / "versions.json").read_text(encoding="utf8"))


def download(url, dest, digest, algorithm="sha1"):
    def valid(p):
        return (
            p.is_file() and hashlib.new(algorithm, p.read_bytes()).hexdigest() == digest
        )

    if not valid(dest):
        dest.parent.mkdir(parents=True, exist_ok=True)
        tmp = dest.with_suffix(dest.suffix + ".partial")
        sp.run(
            [
                "curl",
                "-fsSL",
                "--retry",
                "4",
                "--retry-all-errors",
                "--max-time",
                "240",
                url,
                "-o",
                tmp,
            ],
            check=True,
        )
        if not valid(tmp):
            raise ValueError(f"Checksum mismatch: {url}")
        tmp.replace(dest)
    return dest


def fetch(v):
    lock = versions[v]
    n = targets[v]
    meta = json.loads(
        download(lock["url"], kit / (v + ".json"), lock["sha1"]).read_bytes()
    )
    url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{n}/neoforge-{n}-installer.jar"
    installer = download(url, kit / (n + ".jar"), lock["installer"], "sha256")
    with zipfile.ZipFile(installer) as z:
        profile = json.loads(z.read("install_profile.json"))
        loader = json.loads(z.read("version.json"))
    if profile["minecraft"] != v:
        raise ValueError(v)
    for key, filename in [
        ("client", "vanilla.jar"),
        ("client_mappings", "mappings.txt"),
    ]:
        item = meta["downloads"][key]
        download(item["url"], kit / v / filename, item["sha1"])
    required = set((home / (v + ".txt")).read_text(encoding="utf8").splitlines())
    for group in [profile, loader, meta]:
        for item in group["libraries"]:
            f = item.get("downloads", {}).get("artifact")
            if (
                not f
                or not f["url"]
                or (group is not profile and f["path"] not in required)
            ):
                continue
            yield libs / f["path"], f


def data(v):
    with zipfile.ZipFile(kit / (targets[v] + ".jar")) as z:
        return json.loads(z.read("install_profile.json"))


def art(x):
    spec, _, ext = x.strip("[]").partition("@")
    g, a, n, *extra = spec.split(":")
    return (
        libs
        / g.replace(".", "/")
        / a
        / n
        / ("-".join([a, n] + extra) + "." + (ext or "jar"))
    )


def patch(v):
    n = targets[v]
    d = data(v)
    wd = kit / v
    wd.mkdir(exist_ok=True)
    java = jdk / ("java.exe" if os.name == "nt" else "java")
    values = {k: val["client"] for k, val in d["data"].items()}
    with zipfile.ZipFile(kit / (n + ".jar")) as z:
        (wd / "patch.lzma").write_bytes(z.read(values["BINPATCH"][1:]))
    values.update(
        BINPATCH=str(wd / "patch.lzma"),
        SIDE="client",
        ROOT=str(kit),
        MINECRAFT_JAR=str(wd / "vanilla.jar"),
        MOJMAPS=str(wd / "mappings.txt"),
    )
    if (
        art(values["PATCHED"]).exists()
        and (wd / "patched.ok").exists()
        and (wd / "patched.ok").read_text() == versions[v]["installer"]
    ):
        return

    def arg(x):
        for k, vv in values.items():
            x = x.replace("{" + k + "}", vv)
        if x.startswith("["):
            q = art(x)
            q.parent.mkdir(parents=True, exist_ok=True)
            return str(q)
        return x

    with open(wd / "patch.log", "wb") as log:
        for proc in d["processors"]:
            if (
                "client" not in proc.get("sides", ["client"])
                or "DOWNLOAD_MOJMAPS" in proc["args"]
            ):
                continue
            jar = art(proc["jar"])
            with zipfile.ZipFile(jar) as z:
                main = (
                    re.search(
                        "Main-Class: (.+)",
                        z.read("META-INF/MANIFEST.MF").decode().replace("\r\n ", ""),
                    )
                    .group(1)
                    .strip()
                )
            args = [
                str(java),
                "-XX:ActiveProcessorCount=3",
                "-Xmx1400m",
                "-cp",
                os.pathsep.join(map(str, [jar] + [art(l) for l in proc["classpath"]])),
                main,
            ] + [arg(x) for x in proc["args"]]
            r = sp.run(args, cwd=wd, stdout=log, stderr=sp.STDOUT)
            if r.returncode:
                raise ValueError(proc["jar"])
    with zipfile.ZipFile(art(values["PATCHED"])) as z:
        assert z.testzip() == None
    (wd / "patched.ok").write_text(versions[v]["installer"])
    print("patched", v, flush=True)


def dependency(pair):
    dest, f = pair
    download(f["url"], dest, f["sha1"])


if __name__ == "__main__":
    print("Fetching verified build dependencies", flush=True)
    with cf.ThreadPoolExecutor(6) as pool:
        items = dict(pair for v in versions for pair in fetch(v))
        list(pool.map(dependency, items.items()))
    with cf.ThreadPoolExecutor(2) as pool:
        list(pool.map(patch, versions))
