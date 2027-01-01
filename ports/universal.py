"""Build the NeoForge 1.21.1 through 1.21.11 player JAR."""

import sys, json, re, hashlib, zipfile, tomllib
import concurrent.futures as cf
from pathlib import Path
from compile_port import compile, home, root, targets
from build_port import MOD, VERSION, native, resources, json_bytes

RELEASE = VERSION
out = root / "build/ports" / RELEASE
jar = root / "build/libs" / f"{MOD}-{RELEASE}-universal.jar"
srcRoot = home / "universal"
base = "com.hkin.programmable_staff"
neo = list(targets)


def prefix(v):
    return (
        base
        if v == "1.21.1"
        else "com.hkin.v" + v.replace(".", "") + ".programmable_staff"
    )


def read(name):
    return (srcRoot / name).read_text(encoding="utf8")


def adapt(v, files):
    result = {}
    groups = {"client": [], "common": []}
    for path, t in files.items():
        name = re.search(r"package ([\w.]+);", t)[1] + "." + path.stem
        if path.stem == "ProgrammableStaff":
            t = t.replace(
                "        com.hkin.programmable_staff.content.StaffCatalog.register();",
                '        System.out.println("STAFF_PORT active '
                + v
                + " "
                + RELEASE
                + '");\n        com.hkin.programmable_staff.content.StaffCatalog.register();',
            )
            assert "STAFF_PORT active" in t
            t = t.replace("@Mod(ProgrammableStaff.MODID)", "")
            i = t.rindex("    }")
            t = t[:i] + "        SelectedEvents.attach(modEventBus);\n" + t[i:]
        ann = re.findall(r"(?m)^@EventBusSubscriber\(.*\)$", t)
        if ann:
            assert len(ann) == 1
            groups["client" if "Dist.CLIENT" in ann[0] else "common"].append(name)
            t = t.replace(ann[0], "")
        assert "@EventBusSubscriber(" not in t and "@Mod(" not in t
        dest = name.replace(base, prefix(v))
        result[Path(dest.replace(".", "/") + ".java")] = t.replace(base, prefix(v))
    t = read("SelectedEvents.java").replace(
        "/* CLIENT */",
        "net.neoforged.fml.loading.FMLEnvironment."
        + ("dist" if int(v.split(".")[-1]) <= 8 else "getDist()")
        + ".isClient()",
    )
    if v == "1.21.2":
        # Bus 8.0.2 registers classes. Later releases also accept individual methods.
        t = (
            t.replace(
                "            for(var method:",
                "            IEventBus owner=null;\n            for(var method:",
            )
            .replace(
                "(IModBusEvent.class.isAssignableFrom(eventType)?bus:NeoForge.EVENT_BUS).register(method);",
                """var target=IModBusEvent.class.isAssignableFrom(eventType)?bus:NeoForge.EVENT_BUS;
            if(owner!=null && owner!=target)throw new IllegalStateException(name);
            owner=target;""",
            )
            .replace(
                "        } catch",
                "            if(owner!=null)owner.register(type);\n        } catch",
            )
        )
    for side, names in groups.items():
        assert names
        t = t.replace(
            "/* " + side.upper() + "_CLASSES */",
            ",".join(json.dumps(x) for x in sorted(names)),
        )
    result[Path(prefix(v).replace(".", "/")) / "SelectedEvents.java"] = t.replace(
        base, prefix(v)
    )
    if v == neo[0]:
        for name in ("NeoSelection.java", "NeoMixins.java", "NeoEntry.java"):
            result[Path("com/hkin/staffport") / name] = read(name).replace(
                "/* TARGETS */",
                "\n".join('case "' + x + '" -> "' + prefix(x) + '.";' for x in neo),
            )

    return result


def assemble():
    combined = {}
    configs = []

    def add(k, b):
        if k in combined and combined[k] != b:
            raise ValueError(k)
        combined[k] = b

    original = resources(neo[0])
    atlas = "assets/minecraft/atlases/blocks.json"
    for k, b in original.items():
        if k != atlas and not k.endswith("mixins.json"):
            add(k, b)
    for v in neo:
        d = out / v
        classes = {
            p.relative_to(d / "classes").as_posix(): p.read_bytes()
            for p in (d / "classes").rglob("*.class")
        }
        assert (
            len(classes) > 300
            and (prefix(v).replace(".", "/") + "/ProgrammableStaff.class") in classes
        ), v
        for k, b in classes.items():
            add(k, b)
        for name, b in original.items():
            if not name.endswith("mixins.json"):
                continue
            config = json.loads(b)
            config["package"] = config["package"].replace(base, prefix(v))
            config["plugin"] = "com.hkin.staffport.NeoMixins"
            folder = config["package"].replace(".", "/") + "/"
            key = "client" if "client" in config else "mixins"
            config[key] = sorted(
                k[len(folder) : -6]
                for k in classes
                if k.startswith(folder) and "$" not in k
            )
            assert config[key]
            cfg = "v" + v.replace(".", "") + "." + name
            configs.append(cfg)
            add(cfg, json_bytes(config))
    overlays = []

    def layer(name, low, high, entries):
        overlays.append(
            dict(directory=name, formats=[low, high], min_format=low, max_format=high)
        )
        for k, b in entries.items():
            add(name + "/" + k, b)

    common = resources("1.21.8")
    layer(
        "recipes",
        57,
        94,
        {
            k: b
            for k, b in common.items()
            if k.startswith("data/") and original.get(k) != b
        },
    )
    layer("classic", 34, 46, {atlas: original[atlas]})
    layer("modern", 55, 69, {atlas: common[atlas]})
    for v, a, b in [("1.21.4", 46, 46), ("1.21.5", 55, 69), ("1.21.11", 75, 75)]:
        r = resources(v)
        layer(
            "items" + str(a),
            a,
            b,
            {
                k: data
                for k, data in r.items()
                if k.startswith("assets/") and k != atlas and original.get(k) != data
            },
        )
    add(
        "assets/programmable_staff/textures/entity/solid.png",
        common["assets/programmable_staff/textures/entity/solid.png"],
    )
    add(
        "pack.mcmeta",
        json_bytes(
            {
                "pack": dict(
                    description="可编程法杖 " + VERSION,
                    pack_format=34,
                    supported_formats=[34, 94],
                    min_format=34,
                    max_format=[94, 1],
                ),
                "overlays": {"entries": overlays},
            }
        ),
    )
    add(
        "META-INF/MANIFEST.MF",
        b"Manifest-Version: 1.0\r\nAutomatic-Module-Name: com.hkin.programmable_staff\r\n\r\n",
    )
    with zipfile.ZipFile(native) as z:
        meta = z.read("META-INF/neoforge.mods.toml").decode()
    start = re.search(r"(?m)^\[\[mixins\]\]", meta).start()
    end = re.search(r"(?m)^\[\[dependencies\.", meta).start()
    meta = (
        meta[:start]
        + "".join('[[mixins]]\nconfig="' + x + '"\n' for x in configs)
        + meta[end:]
    )
    meta = meta.replace("[1.21.1]", ",".join("[" + x + "]" for x in targets)).replace(
        "[21.1,21.2)",
        "[21.1.228,21.2.0-alpha),"
        + ",".join(
            "[" + targets[x] + ",21." + str(int(x.split(".")[-1]) + 1) + ".0-alpha)"
            for x in neo[1:]
        ),
    )
    parsed = tomllib.loads(meta)
    assert parsed["mods"][0]["version"] == VERSION
    assert [entry["config"] for entry in parsed["mixins"]] == configs
    add("META-INF/neoforge.mods.toml", meta.encode())
    with zipfile.ZipFile(jar.with_suffix(".tmp"), "w") as z:
        for k in sorted(combined, key=lambda k: (k != "META-INF/MANIFEST.MF", k)):
            z.writestr(
                zipfile.ZipInfo(k, (2027, 1, 1, 0, 0, 0)),
                combined[k],
                compress_type=zipfile.ZIP_DEFLATED,
            )
    jar.with_suffix(".tmp").replace(jar)
    print(jar, len(combined), hashlib.sha256(jar.read_bytes()).hexdigest())


if __name__ == "__main__":

    def run(v):
        return compile(v, out / v, adapt)

    if sys.argv[1:] != ["--assemble"]:
        with cf.ThreadPoolExecutor(3) as pool:
            if max(pool.map(run, sys.argv[1:] or targets)):
                raise SystemExit(1)
    assemble()
