"""Verify a distributable mod JAR and the language tables it actually contains (Python 3.11+)."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
PLACEHOLDER = re.compile(r"%%|%(?:(\d+)\$)?s")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def unique_keys(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, f"Duplicate JSON key: {key}")
        result[key] = value
    return result


def argument_positions(message):
    positions = []
    implicit = 0
    for match in PLACEHOLDER.finditer(message):
        if match.group() == "%%":
            continue
        if match[1]:
            positions.append(int(match[1]))
        else:
            implicit += 1
            positions.append(implicit)
    return sorted(positions)


def verify(jar, cfg):
    mod_id = cfg["mod_id"]
    lang_prefix = f"assets/{mod_id}/lang/"
    with ZipFile(jar) as archive:
        require(archive.testzip() is None, "JAR failed CRC check")
        metadata = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        mod, = metadata["mods"]
        require((mod["modId"], mod["version"]) == (mod_id, cfg["mod_version"]), "Incorrect mod ID or version")
        require(mod["displayName"] == "可编程法杖", "Incorrect display name or text encoding")
        require(metadata["license"] == cfg["mod_license"], "License differs from Gradle metadata")
        dependencies = {item["modId"]: item for item in metadata["dependencies"][mod_id]}
        require(dependencies["minecraft"]["versionRange"] == cfg["minecraft_version_range"], "Incorrect Minecraft range")
        for file in ("LICENSE", "THIRD_PARTY_NOTICES.md", "licenses/StaffOfTheKingOrange-MIT.txt"):
            require(archive.read("META-INF/" + file) == (ROOT / file).read_bytes(), f"Packaged notice differs: {file}")
        names = archive.namelist()
        entries = set(names)
        prefix = f"assets/{mod_id}/"
        item_models = [n for n in names if n.startswith(prefix + "models/item/") and n.endswith(".json")]
        require(bool(item_models), "No item models in player JAR")
        # Unstitched sprites are atlas entries, not individual files in the JAR.
        atlas = "assets/minecraft/atlases/blocks.json"
        sprites = set()
        if atlas in entries:
            for source in json.loads(archive.read(atlas))["sources"]:
                if source["type"] == "minecraft:unstitch":
                    require(source["resource"].startswith("minecraft:"), "Expected a vanilla atlas source")
                    sprites.update(region["sprite"] for region in source["regions"])
        for model in item_models:
            textures = json.loads(archive.read(model)).get("textures", {})
            for reference in textures.values():
                if reference.startswith(mod_id + ":"):
                    target = prefix + "textures/" + reference.split(":", 1)[1] + ".png"
                    require(target in entries or reference in sprites, f"Missing texture {target} for {model}")
        require(not any("GameTests.class" in n or n.endswith("/survival_qa_room.nbt") for n in names),
                "Development GameTests included in player JAR")
        catalogs = {Path(n).stem: json.loads(archive.read(n), object_pairs_hook=unique_keys)
                    for n in names if n.startswith(lang_prefix) and n.endswith(".json")}
        declared = set(cfg["release_locales"].split(","))
        require(declared == catalogs.keys(), f"Language declaration differs from JAR: {declared ^ catalogs.keys()}")
        base = catalogs["en_us"]
        require(bool(base), "Empty English catalog")
        for locale, messages in catalogs.items():
            require(messages.keys() == base.keys(), f"Key set differs in {locale}")
            for key, message in messages.items():
                require(isinstance(message, str) and bool(message.strip()), f"Empty translation: {locale}/{key}")
                require(argument_positions(message) == argument_positions(base[key]), f"Placeholder mismatch: {locale}/{key}")
    return {"artifact": jar.name, "sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
            "minecraft": cfg["minecraft_version"], "loader": "neoforge", "build_loader_version": cfg["neo_version"],
            "version": mod["version"], "locales": {k: len(catalogs[k]) for k in sorted(catalogs)}}


if __name__ == "__main__":
    properties = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text("utf-8").splitlines()
                      if "=" in line and not line.lstrip().startswith(("#", "!")))
    default = ROOT / "build/libs" / f"{properties['mod_id']}-{properties['mod_version']}.jar"
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path, nargs="?", default=default)
    print(json.dumps(verify(parser.parse_args().jar, properties), indent=2))
