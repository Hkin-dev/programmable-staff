"""Resolve runes and ingredients from local JARs for the offline reader."""

import math
import base64
import json
import re
import zipfile
from generate import root, z, rows, recipes, label

artifacts = root / "build/moddev/artifacts"
mc = zipfile.ZipFile(next(artifacts.glob("*-resources.jar")))
keys = [r["id"] for r in rows]


def read(path):
    return json.loads(z.read(path))


atlas = {
    r["sprite"]: (s, r)
    for s in read("assets/minecraft/atlases/blocks.json")["sources"]
    if s["type"] == "minecraft:unstitch"
    for r in s["regions"]
}
assets = {}


def texture(ref):
    if ref not in assets:
        ns, path = ref.split(":")
        data = (z if ns == "programmable_staff" else mc).read(
            "assets/" + ns + "/textures/" + path + ".png"
        )
        assets[ref] = "data:image/png;base64," + base64.b64encode(data).decode()
    return ref


def icon(k):
    m = read("assets/programmable_staff/models/item/" + k + ".json")
    layers = m["textures"]
    if "elements" not in m:
        return [
            [texture(tex), 0, 0, 1, 1, 0, 0, 16, 16]
            for layer, tex in layers.items()
            if layer.startswith("layer")
        ]
    parts = []
    for e in m["elements"]:
        f = e["faces"]["south"]
        ref = layers[f["texture"][1:]]
        x, y, w, h = 0, 0, 1, 1
        if ref in atlas:
            s, r = atlas[ref]
            ref = s["resource"]
            x, w = r["x"] / s["divisor_x"], r["width"] / s["divisor_x"]
            y, h = r["y"] / s["divisor_y"], r["height"] / s["divisor_y"]
        left, t0, r, b = f["uv"]
        sx, sy = x + w * left / 16, y + h * t0 / 16
        sw, sh = w * (r - left) / 16, h * (b - t0) / 16
        x1, y1, _ = e["from"]
        x2, y2, _ = e["to"]
        parts.append([texture(ref), sx, sy, sw, sh, x1, 16 - y2, x2 - x1, y2 - y1])
    return parts


icons = {k: icon(k) for k in keys}
assert all(icons.values())

srcs = zipfile.ZipFile(next(artifacts.glob("*-sources.jar")))
data = srcs.read("net/minecraft/world/effect/MobEffects.java").decode()
color = {
    k: int(v)
    for k, v in re.findall(
        r'register\(\s*"(\w+)",\s*new \w+\(MobEffectCategory\.\w+,\s*(\d+)', data
    )
}
color["turtle_master"] = sum(
    (
        sum(
            ((color[k] >> shift) & 255) * w
            for k, w in [("slowness", 4), ("resistance", 3)]
        )
        // 7
    )
    << shift
    for shift in (0, 8, 16)
)
for k, v in dict(
    swiftness="speed",
    healing="instant_health",
    harming="instant_damage",
    leaping="jump_boost",
).items():
    color[k] = color[v]
color.update(calm=0x68DCCC, sun_sight=0xFFB330)


def tex(t):
    return texture(t if ":" in t else "minecraft:" + t)


def flat(t, tint=None):
    return [tex(t), 0, 0, 1, 1, 0, 0, 16, 16, tint]


def vanilla(p):
    return json.loads(
        mc.read("assets/minecraft/models/" + p.removeprefix("minecraft:") + ".json")
    )


def block(m):
    ts = {}
    while m:
        ts = {**m.get("textures", {}), **ts}
        if "elements" in m:
            els = m["elements"]
        m = vanilla(m["parent"]) if "parent" in m else None
    faces = []
    for el in els:
        x, y, z0 = el["from"]
        X, Y, Z = el["to"]
        rot = el.get("rotation", {})
        a = math.radians(rot.get("angle", 0))
        ox, oy, oz = rot.get("origin", [0, 0, 0])

        def proj(u, v, w):
            xx = (u - ox) * math.cos(a) + (w - oz) * math.sin(a) + ox - 8
            zz = (w - oz) * math.cos(a) - (u - ox) * math.sin(a) + oz - 8
            return [
                8 + (zz - xx) * 0.442,
                8 - (v - 8) * 0.541 + (xx + zz) * 0.221,
                (v - 8) * 0.5 + (xx + zz) * 0.612,
            ]

        for direction, points, uv, shade in [
            ("up", [(x, Y, z0), (X, Y, z0), (x, Y, Z)], [x, z0, X, Z], 1),
            (
                "north",
                [(X, Y, z0), (x, Y, z0), (X, y, z0)],
                [16 - X, 16 - Y, 16 - x, 16 - y],
                0.76,
            ),
            (
                "east",
                [(X, Y, Z), (X, Y, z0), (X, y, Z)],
                [16 - Z, 16 - Y, 16 - z0, 16 - y],
                0.86,
            ),
            (
                "west",
                [(x, Y, z0), (x, Y, Z), (x, y, z0)],
                [z0, 16 - Y, Z, 16 - y],
                0.86,
            ),
        ]:
            if direction not in el["faces"]:
                continue
            f = el["faces"][direction]
            t = f["texture"]
            while t.startswith("#"):
                t = ts[t[1:]]
            A, B, C = [proj(*pt) for pt in points]
            dx, dy = B[0] - A[0], B[1] - A[1]
            ex, ey = C[0] - A[0], C[1] - A[1]
            if dx * ey - dy * ex < 0.001:
                continue
            for _ in range(f.get("rotation", 0) // 90):
                A[0] += dx
                A[1] += dy
                dx, dy, ex, ey = ex, ey, -dx, -dy
            left, b, r, d = f.get("uv", uv)
            faces.append(
                (
                    (B[2] + C[2]) / 2,
                    [
                        tex(t),
                        left / 16,
                        b / 16,
                        (r - left) / 16,
                        (d - b) / 16,
                        0,
                        0,
                        1,
                        1,
                        None,
                        [dx, dy, ex, ey, *A[:2]],
                        shade,
                    ],
                )
            )
    return [entry for _, entry in sorted(faces)]


def ingredient(m):
    if "item" not in m:
        k = m["components"]["minecraft:potion_contents"]["potion"].split(":")[-1]
        key = "potion/" + k
        icons[key] = [flat("item/potion_overlay", color[k]), flat("item/potion")]
        return key
    ns, k = m["item"].split(":")
    if ns == "programmable_staff":
        if k not in icons:
            icons[k] = icon(k)
        return k
    assert ns == "minecraft"
    key = m["item"]
    if key not in icons:
        m = vanilla("item/" + k)
        if k == "shield":
            t = tex("entity/shield_base_nopattern")
            icons[key] = [
                [
                    t,
                    13 / 64,
                    1 / 64,
                    1 / 64,
                    22 / 64,
                    0,
                    0,
                    1,
                    1,
                    None,
                    [1, -0.45, -0.85, 13.7, 12.1, 2.2],
                    0.72,
                ],
                [
                    t,
                    1 / 64,
                    1 / 64,
                    12 / 64,
                    22 / 64,
                    0,
                    0,
                    1,
                    1,
                    None,
                    [7.5, 1.85, -0.85, 13.7, 4.6, 0.35],
                    1,
                ],
            ]
        elif "layer0" in m.get("textures", {}):
            icons[key] = [
                flat(v)
                for layer, v in sorted(m["textures"].items())
                if layer.startswith("layer")
            ]
        else:
            icons[key] = block(m)
        assert icons[key], key
    return key


for row in rows:
    r = recipes.get(row["id"])
    if not r:
        continue
    shaped = "pattern" in r
    slots = [r["key"][x] for x in "".join(r["pattern"])] if shaped else r["ingredients"]
    row["grid"] = [[ingredient(v), label(v)] for v in slots]
    assert len(slots) == (9 if shaped else 2)
