"""Build the Chinese wiki tables from the distribution JAR, offline."""

import json
import re
import zipfile
from pathlib import Path
from collections import Counter
from os import environ

root = Path(__file__).resolve().parents[2]
wiki = root / "docs/wiki"
version = re.search(
    r"^mod_version=(.+)$", (root / "gradle.properties").read_text("utf8"), re.M
)[1]
jar = "programmable_staff-" + version + ".jar"
src = next(
    p / jar
    for p in (root / "build/libs", root / "CODEX_AREA/dist")
    if (p / jar).exists()
)
z = zipfile.ZipFile(src)
assert f'version="{version}"' in z.read("META-INF/neoforge.mods.toml").decode()
assets = (
    Path(environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
    / "caches/neoformruntime/assets"
)
digest = json.loads((assets / "indexes/17.json").read_bytes())["objects"][
    "minecraft/lang/zh_cn.json"
]["hash"]
vanilla = json.loads((assets / "objects" / digest[:2] / digest).read_bytes())


def load(path):
    return json.loads(z.read(path + ".json"))


def content(name):
    return load("programmable_staff/content/" + name)


lang = load("assets/programmable_staff/lang/zh_cn")
recipes = {
    Path(n).stem: json.loads(z.read(n))
    for n in z.namelist()
    if n.startswith("data/programmable_staff/recipe/") and n.endswith(".json")
}


def name(k):
    return lang["item.programmable_staff." + k]


def label(obj):
    if "components" in obj:
        namespace, key = obj["components"]["minecraft:potion_contents"]["potion"].split(
            ":"
        )
        suffix = key if namespace == "minecraft" else namespace + "." + key
        return (vanilla if namespace == "minecraft" else lang)[
            "item.minecraft.potion.effect." + suffix
        ]
    ns, k = obj["item"].split(":")
    if ns == "programmable_staff":
        return name(k)
    return vanilla.get("item.minecraft." + k) or vanilla["block.minecraft." + k]


def recipe_text(r):
    if "ingredients" in r:
        return "无序 · " + " + ".join(map(label, r["ingredients"]))
    keys = {c: label(x) for c, x in r["key"].items()}
    if r["pattern"] == ["DXD", "XRX", "DXD"]:
        return "{R} / {D} / {X}".format(**keys)
    assert r["pattern"] == ["DSD", "XRX", "DXD"]
    return "{R} / {D} / {X}，上中改放{S}".format(**keys)


letters = dict(
    alpha="复制本杖首个可复制的法术或修饰。",
    gamma="复制本杖最后一个可复制的法术或修饰。",
    tau="从后面最多复制两枚可复制的法术或修饰。",
    omega="依次复制本杖所有可复制的法术和修饰。",
    mu="复制本杖的主动修饰。",
    phi="复制投掷物，含射线和召唤弹，排除大型魔法。",
    sigma="预留，当前没有复制效果。",
    zeta="随机借用背包或副手中另一把杖的一个可复制槽位。",
)
groups = [
    "基础弹体",
    "触发弹",
    "大型魔法",
    "施法与分裂",
    "弹道与修饰",
    "状态",
    "数字与字母",
    "工具",
    "召唤",
]
rows = []
display_version = version if "-beta." in version else version + " Beta"
city_pool, = load("data/programmable_staff/loot_table/chests/ancient_city_runes")["pools"]
assert city_pool["conditions"] == [{"condition": "minecraft:random_chance", "chance": 0.3}]
city_runes = {e["name"].removeprefix("programmable_staff:") for e in city_pool["entries"]}
assert len(city_runes) == len(city_pool["entries"]) == 29 and city_pool["rolls"] == 1
assert "rune_sigma" not in city_runes
assert all(e.get("weight", 1) == 1 for e in city_pool["entries"])


def add(k, group, mana, chant, desc, route="创造或指令", source="", consume=False):
    if k in recipes:
        r = recipes[k]
        assert r["result"] == {"id": "programmable_staff:" + k, "count": 1}
        route, source = "工作台", recipe_text(r)
    elif k in city_runes:
        route, source = "远古城市", f"远古城市普通宝箱或冰箱 · 约 {0.3 / len(city_runes):.4%}"
    rows.append(
        dict(
            id=k,
            name=name(k),
            group=group,
            mana=mana,
            chant=chant,
            desc=desc.replace("%%", "%").replace("0.5 s释放", "0.5 秒释放"),
            route=route,
            source=source or route,
            consume=consume,
        )
    )


def tip(k):
    return lang["tooltip.programmable_staff.rune." + k]


for x in content("spells"):
    k, kind = x["id"], x["type"]
    consume = x.get("consumable", False)
    route = "隐藏支线" if kind in ("solar_descent", "supernova") else "创造或指令"
    add(
        k,
        groups[2 if "field" in x else 0],
        x["mana"],
        x["chant"],
        tip(kind),
        route,
        consume=consume,
    )
    if "expiryIngredient" in x:
        for mode in ("collision", "timer", "expire"):
            key = kind + "_" + mode
            add(
                "rune_" + key,
                groups[1],
                x["mana"] + content("rules")["triggerMana"],
                x["chant"],
                tip(key),
                consume=consume,
            )

for x in content("modifiers"):
    k, kind = x["id"], x["type"]
    action = x.get("directive", "")
    group = 4
    if kind in letters or "digit" in action:
        group = 6
    elif "status" in x:
        group = 5
    elif kind.startswith(("split_", "cast_")) or action in ("copy", "auto", "periodic"):
        group = 3
    if kind in letters:
        desc = letters[kind]
    elif action == "reverse_digit":
        desc = f"从倒数第 {x['value']} 格向前读到第一格。"
    elif action == "homing":
        desc = f"追踪范围 {x['value']} 格。同组只取最高级。"
    elif kind == "mana_restore":
        desc = "整套预算抵扣 50 点，读到时另回复 20 点法力。"
    else:
        desc = tip(kind)
    add(k, groups[group], x["mana"], x["chant"], desc)

for kind, desc in zip(
    ["pickaxe", "axe", "shovel", "hoe", "sword"],
    [
        "采石、挖矿。",
        "伐木、去皮、刮铜或除蜡。",
        "挖土、铺路、熄灭营火。",
        "耕地或处理根系泥土。",
        "左键近战攻击。",
    ],
):
    for tier in content("tools")["tiers"]:
        add("rune_tool_" + kind + "_" + tier["id"], groups[7], 0, 0, desc)

summons = content("summons")
for x in summons["creatures"]:
    key = "rune_spawn_" + x["entity"]
    mob = name(key).removeprefix("生成").removesuffix("符文")
    desc = {"wither": "先取得原版信标进度。", "ender_dragon": "先击败末影龙。"}.get(
        x["entity"], "命中后生成" + mob + "。"
    )
    ok = x.get("available", True)
    add(
        key,
        groups[8],
        summons["mana"],
        summons["chant"],
        desc if ok else "当前版本无对应实体。",
        "生物掉落" if ok else "未开放",
        mob + "掉落 · 0.01%" if ok else "",
    )
rows.sort(key=lambda r: groups.index(r["group"]))
routes = Counter(x["route"] for x in rows)
assert len({x["id"] for x in rows}) == len(rows) == 319
assert routes == {
    "工作台": 196,
    "生物掉落": 80,
    "未开放": 5,
    "隐藏支线": 2,
    "远古城市": 29,
    "创造或指令": 7,
}, routes
assert sum(x["consume"] for x in rows) == 8
assert {k for k in recipes if k.startswith("rune_") or k == "spell_rune_v2"} == {
    x["id"] for x in rows if x["route"] == "工作台"
}


def write_tables():
    lines = [
        f"# 符文图鉴 · {display_version}",
        "",
        "[百科首页](README.md) · [配装实验](builds.md) · [附魔与工具](equipment.md)",
        "",
        "319 种注册符文中，196 种可合成，80 种来自生物掉落，2 种来自隐藏支线，29 种来自远古城市，7 种仅限创造栏或指令（含 Σ），另有 5 种未开放。",
        "",
        "远古城市的普通宝箱和冰箱首次生成战利品时，有 **30%** 概率额外出现 **1 枚**符文。破妄、魔法吞噬者、正向数字 I～X、反向数字 I～X 和 7 种希腊字母（α、Γ、τ、Ω、μ、Φ、ζ）共 29 种，等概率抽取。指定一种符文每箱的概率为 30% ÷ 29，约 **1.0345%**。Σ 尚无效果，暂不进入宝箱。符文可以直接取出，也可能与探索法杖同时出现。已生成战利品的箱子不会补发。",
        "",
        "**九格配方按「中心 / 四角 / 四边」排列**，每格 1 件，产出 1 枚。四边指上、下、左、右的中间格。例如「空符文 / 红石粉 / 青金石」需要 1 枚空符文、4 份红石粉和 4 个青金石。无序配方不受位置限制。",
        "",
        "法力和额外吟唱均为单枚基础值，20 刻约 1 秒。标有「消耗」的符文在成功施法时按用到的槽位各扣 1 枚。「无限」保留符文。召唤弹在 96 格内命中才会尝试生成实体，盔甲架按正常破坏判定掉落。",
        "",
        " · ".join(f"[{g}](#{g})" for g in groups),
    ]
    for g in groups:
        lines.extend(
            [
                "",
                "## " + g,
                "",
                "| 符文 | 法力 | 吟唱（刻） | 效果 | 获取方式或配方 |",
                "| --- | ---: | ---: | --- | --- |",
            ]
        )
        for r in rows:
            if r["group"] == g:
                title = r["name"] + (" **消耗**" if r["consume"] else "")
                lines.append(
                    "| "
                    + title
                    + " | {mana} | {chant} | {desc} | {source} |".format(**r)
                )
    (wiki / "runes.md").write_text("\n".join(lines) + "\n", "utf8")
    print(routes)


if __name__ == "__main__":
    write_tables()
