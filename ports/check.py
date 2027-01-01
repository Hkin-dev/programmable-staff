import os, sys, subprocess as sp, concurrent.futures as cf, re
from universal import jar, out, prefix, VERSION, MOD, native
import json, zipfile, tomllib, hashlib
from compile_port import jdk, javac, home, targets


def verify(v):
    d = out / v
    cp = (d / "cp.txt").read_text(encoding="utf8").split(os.pathsep)
    mc = [
        p
        for p in cp
        if "minecraft-client-patched" in p or p.endswith(("-client.jar", "-srg.jar"))
    ]
    if v == "1.21.1":
        mc = [next(p for p in cp if p.endswith("neoforge-21.1.228.jar"))]
    asm = os.pathsep.join(
        [p for p in cp if re.search("/asm(?:-tree)?-[0-9]", p)] + [str(d)]
    )
    sp.run([javac, "-cp", asm, "-d", d, home / "Check.java"], check=True)
    cmd = [
        jdk / ("java.exe" if os.name == "nt" else "java"),
        "-cp",
        asm,
        "Check",
        jar,
        mc[0],
        mc[-1],
        prefix(v).replace(".", "/") + "/",
    ]
    log = sp.check_output(cmd).decode().replace("\r", "")
    (d / "mixin.tsv").write_text(log, encoding="utf8")
    rows = log.splitlines()
    miss = [x for x in rows if x.endswith("MISS")]
    print(v, len(rows), len(miss), flush=True)
    return bool(miss) or len(rows) < 100


def verify_archive():
    formats = [
        (34, 48),
        (42, 57),
        (42, 57),
        (46, 61),
        (55, 71),
        (63, 80),
        (64, 81),
        (64, 81),
        (69, 88),
        (69, 88),
        (75, 94),
    ]
    with zipfile.ZipFile(jar) as z, zipfile.ZipFile(native) as original:
        entries = set(z.namelist())
        assert len(entries) == len(z.namelist()) and z.testzip() is None
        meta = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
        assert meta["mods"][0]["version"] == VERSION
        assert set(x["config"] for x in meta["mixins"]) == {
            x for x in entries if x.endswith("mixins.json")
        }
        assert len(meta["mixins"]) == 2 * len(targets)
        deps = {x["modId"]: x["versionRange"] for x in meta["dependencies"][MOD]}
        assert deps["minecraft"] == ",".join(f"[{v}]" for v in targets)
        assert all(n in deps["neoforge"] for n in targets.values())
        for n in entries:
            if n.endswith(".class"):
                assert (
                    n.startswith("com/hkin/")
                    and "GameTests" not in n
                    and z.read(n)[6:8] == bytes([0, 65])
                ), n
            if n.endswith(".json"):
                json.loads(z.read(n))
            if n.startswith(
                (
                    "META-INF/license",
                    "META-INF/LICENSE",
                    "META-INF/THIRD_PARTY",
                    f"assets/{MOD}/lang/",
                    f"assets/{MOD}/staff_meshes/",
                )
            ):
                assert original.read(n) == z.read(n), n
            if n.endswith("mixins.json"):
                cfg = json.loads(z.read(n))
                for item in cfg.get("mixins", cfg.get("client", [])):
                    assert (cfg["package"] + "." + item).replace(
                        ".", "/"
                    ) + ".class" in entries
        layers = json.loads(z.read("pack.mcmeta"))["overlays"]["entries"]
        for v, (res, data) in zip(targets, formats, strict=True):
            active = {}
            for base, fmt in [("assets/", res), ("data/", data)]:
                for layer in [""] + [
                    s["directory"] + "/"
                    for s in layers
                    if s["min_format"] <= fmt <= s["max_format"]
                ]:
                    active.update(
                        {
                            n[len(layer) :]: n
                            for n in entries
                            if n.startswith(layer + base)
                        }
                    )
            recipes = {
                n.rsplit("/", 1)[1][:-5]: json.loads(z.read(path))
                for n, path in active.items() if "/recipe/" in n
            }
            assert len(recipes) == 205, v
            assert [name for name, r in recipes.items() if r["type"] == MOD + ":staff_upgrade"] == ["staff_slot_upgrade"]
            expansion = recipes["staff_slot_upgrade"]
            assert expansion["addition"] in ["minecraft:diamond", {"item": "minecraft:diamond"}]
            assert len(expansion["base"]) == 27 and "result" not in expansion
            for name in ("apprentice_staff_v2", "sorcerer_staff", "expert_staff", "master_staff"):
                assert recipes[name]["type"] == "minecraft:crafting_shaped"
            copy = recipes["slot_upgrade_component"]
            template = MOD + ":slot_upgrade_component"
            assert copy["pattern"] == ["CAC", "ATA", "CAC"]
            assert copy["key"]["T"] in [template, {"item": template}]
            assert copy["result"] == {"id": template, "count": 2}
            assert f"data/{MOD}/loot_table/chests/slot_template.json" in active
            assert sum("/models/item/" in n for n in active) == 362
            assert sum("/items/" in n and n.startswith("assets/") for n in active) == (
                362 if res >= 46 else 0
            )
            (atlas,) = [n for n in active if "/atlases/" in n]
            sprites = set()
            for s in json.loads(z.read(active[atlas]))["sources"]:
                if "sprite" in s:
                    sprites.add(s["sprite"])
                sprites.update(x["sprite"] for x in s.get("regions", []))
            for n, path in active.items():
                if "/models/item/" not in n:
                    continue
                for ref in json.loads(z.read(path)).get("textures", {}).values():
                    if ref.startswith(MOD + ":"):
                        assert (
                            ref in sprites
                            or f"assets/{MOD}/textures/{ref.split(':')[1]}.png"
                            in active
                        ), (v, n, ref)
    print("verified", jar.name, hashlib.sha256(jar.read_bytes()).hexdigest())


if __name__ == "__main__":
    verify_archive()
    with cf.ThreadPoolExecutor(3) as pool:
        sys.exit(max(pool.map(verify, sys.argv[1:] or targets)))
