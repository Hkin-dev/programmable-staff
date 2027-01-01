import json, re, zipfile
from pathlib import Path
from compile_port import root, home

MOD = "programmable_staff"
VERSION = re.search(
    r"(?m)^mod_version=(.+)$", (root / "gradle.properties").read_text(encoding="utf8")
)[1]
native = root / "build/libs" / f"{MOD}-{VERSION}.jar"


def json_bytes(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode("utf8")


def ingredient(x):
    if type(x) == list:
        return [ingredient(i) for i in x]
    if not isinstance(x, dict):
        return x
    if x.get("type") == "neoforge:components":
        return {
            "neoforge:ingredient_type": "neoforge:components",
            "items": x["items"],
            "components": x["components"],
        }
    if set(x) == {"item"}:
        return x["item"]
    if set(x) == {"tag"}:
        return "#" + x["tag"]
    raise ValueError(x)


def recipe(d):
    if "key" in d:
        d["key"] = {k: ingredient(val) for k, val in d["key"].items()}
    for k in ("template", "base", "addition", "ingredients"):
        if k in d:
            d[k] = ingredient(d[k])
    return d


def resources(v):
    m = int(v.split(".")[-1])
    files = {}
    with zipfile.ZipFile(native) as z:
        source = {
            n: z.read(n)
            for n in z.namelist()
            if not n.endswith((".class", "/"))
            and n not in ("META-INF/MANIFEST.MF", "META-INF/neoforge.mods.toml")
        }
    if m == 1:
        return source
    for n, b in source.items():
        if m >= 5 and n == "assets/minecraft/atlases/blocks.json":
            if v == "1.21.11":
                n = "assets/minecraft/atlases/items.json"
            atlas = json.loads(b)
            paths = {
                "minecraft:entity/chicken": "minecraft:entity/chicken/temperate_chicken",
                "minecraft:entity/pig/pig": "minecraft:entity/pig/temperate_pig",
                "minecraft:entity/sheep/sheep_fur": "minecraft:entity/sheep/sheep_wool",
            }
            for sprite in atlas["sources"]:
                if sprite.get("resource") in paths:
                    sprite["resource"] = paths[sprite["resource"]]
            if v == "1.21.11":
                for block in ("cobweb", "tnt_side"):
                    atlas["sources"].append(
                        {
                            "type": "minecraft:single",
                            "resource": "minecraft:block/" + block,
                            "sprite": MOD + ":copy/" + block,
                        }
                    )
            b = json_bytes(atlas)
        if n.startswith("data/"):
            if "/recipe/" in n:
                b = json_bytes(recipe(json.loads(b)))
            if b"programmable_staff:staves" in b:
                b = re.sub(
                    rb'\{\s*"type"\s*:\s*"programmable_staff:staves"\s*\}',
                    b'"#programmable_staff:staves"',
                    b,
                )
        elif m >= 4 and "/models/item/" in n:
            name = Path(n).stem
            if m >= 5 and b"minecraft:item/spawn_egg" in b:
                egg = (
                    "minecraft:item/" + name.removeprefix("rune_spawn_") + "_spawn_egg"
                )
                b = json_bytes(
                    {
                        "parent": "minecraft:item/generated",
                        "textures": {
                            "layer0": egg,
                            "layer1": MOD + ":item/r16/corners",
                        },
                    }
                )
            if v == "1.21.11":
                b = b.replace(
                    b"minecraft:block/cobweb", b"programmable_staff:copy/cobweb"
                ).replace(
                    b"minecraft:block/tnt_side", b"programmable_staff:copy/tnt_side"
                )
            model = {"type": "minecraft:model", "model": MOD + ":item/" + name}
            if json.loads(b).get("parent") == "minecraft:builtin/entity":
                model = {
                    "type": "minecraft:special",
                    "base": MOD + ":item/" + name,
                    "model": {"type": MOD + ":staff"},
                }
                d = json.loads(b)
                del d["parent"]
                d["textures"] = {"particle": "minecraft:item/stick"}
                b = json_bytes(d)
            files[f"assets/{MOD}/items/{name}.json"] = json_bytes({"model": model})
        elif "/particles/" in n or (
            "/shaders/" in n and not n.endswith((".vsh", ".fsh"))
        ):
            continue
        files[n] = b
    files[f"assets/{MOD}/textures/entity/solid.png"] = (
        home / "overlays/neo/solid.png"
    ).read_bytes()
    ids = sorted(
        Path(n).stem
        for n in source
        if n.startswith(f"assets/{MOD}/staff_meshes/") and n.endswith(".json")
    )
    files[f"data/{MOD}/tags/item/staves.json"] = json_bytes(
        {"replace": False, "values": [MOD + ":" + i for i in ids]}
    )
    return files
