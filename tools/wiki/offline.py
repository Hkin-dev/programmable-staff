"""Render the Markdown wiki and a filterable recipe browser into one local file."""

import base64
import json
import re
import markdown
from generate import root, wiki, rows, version, display_version, groups, routes
from icons import icons, assets

tools = root / "tools/wiki"
pages = {
    "home": ("百科首页", "README.md"),
    "guide": ("生存入门", "../guide.zh-CN.md"),
    "runes": ("符文图鉴", "runes.md"),
    "builds": ("配装实验", "builds.md"),
    "casting": ("施法规则", "casting.md"),
    "equipment": ("法杖与附魔", "equipment.md"),
    "potions": ("状态与药水", "potions.md"),
    "exploration": ("探索法杖", "exploration.md"),
    "magic": ("大型魔法", "magic.md"),
    "advancements": ("全部进度", "advancements.md"),
    "sun": ("种太阳", "sun.md"),
    "alchemy": ("伟大之作", "alchemy.md"),
}
by_path = {(wiki / p).resolve(): k for k, (_, p) in pages.items()}


def article(path):
    p = wiki / path
    s = p.read_text("utf8").strip()
    # The offline sidebar replaces repository navigation and the source-only flowchart.
    s = re.sub(r"(?m)^\[(百科首页|项目首页)\].*$", "", s)
    s = re.sub(
        r"\x60{3}mermaid.*?\x60{3}",
        "按住使用键 → 检查法杖和法力 → 吟唱 → 就绪后松手 → 扣费并执行 → 冷却",
        s,
        flags=re.S,
    )
    s = s.replace("> [!WARNING]\n", "").replace("> [!TIP]\n", "")
    s = s.replace("<details>", '<details markdown="1">')

    def link(m):
        dest, _, section = m[1].partition("#")
        return (
            "](#"
            + by_path[(p.parent / dest).resolve()]
            + ("/" + section if section else "")
            + ")"
        )

    s = re.sub(r"\]\(((?!https:)[^()\s]+\.md(?:#[^()\s]*)?)\)", link, s)
    result = markdown.markdown(s, extensions=["tables", "md_in_html"])

    def pic(m):
        b = (p.parent / m[1]).read_bytes()
        return 'src="data:image/png;base64,' + base64.b64encode(b).decode() + '"'

    return (
        re.sub('src="([^"]+.png)"', pic, result)
        .replace("<table>", '<div class="scroll"><table>')
        .replace("</table>", "</table></div>")
    )


articles = {k: article(path) for k, (_, path) in pages.items() if k != "runes"}
data = dict(
    pages={k: t for k, (t, _) in pages.items()},
    articles=articles,
    rows=rows,
    icons=icons,
    sources=assets,
    groups=groups,
    routes=list(routes),
)
html = (tools / "reader.html").read_text("utf8").replace("VERSION Beta", display_version)
html = html.replace("/*SPRITES*/", (tools / "sprite.js").read_text("utf8"))
html = html.replace(
    "/*PAYLOAD*/",
    json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/"),
)
out = root / "USER_AREA/outputs" / f"可编程法杖百科-{version}.html"
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(html, "utf8")
print(out, out.stat().st_size)
