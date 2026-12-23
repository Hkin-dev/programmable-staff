"""Create a separate YSM model with the staff use poses, without repacking the mod.

Usage: python tools/ysm_staff_poses.py source.zip path/to/custom/fox_staff
Tested with 小狐帽 and Starmoon Mage 0.3.0 on YSM 2.6.5. The source must be an
editable, trusted model ZIP. Keep the source model's license and attribution.
The destination must not exist. Select the new model in YSM after reloading.
"""
import argparse
import json
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

MESHES = Path(__file__).resolve().parents[1] / "src/main/resources/assets/programmable_staff/staff_meshes"
ARM_FILE = "animations/arm.animation.json"
HANDS = (("Right", "mainhand", 1), ("Left", "offhand", -1))


def use_pose(side, sign):
    # Counter-rotate the hand locator as the elbow lifts. The item renderer supplies
    # the wrist roll and forward cast, so applying the elbow angle twice tips the staff over.
    return {
        "loop": "hold_on_last_frame",
        "animation_length": 0.4,
        "bones": {
            side + "Arm": {"rotation": {
                "0.0": [0, 0, 0], "0.15": [-26, 6 * sign, 11 * sign],
                "0.30": [-57, 3 * sign, 5 * sign], "0.4": [-65, 0, 3 * sign],
            }},
            side + "ForeArm": {"rotation": {
                "0.0": [0, 0, 0], "0.15": [-28, 0, 0], "0.3": [-19, 0, 0], "0.4": [-12, 0, 0],
            }},
            side + "HandLocator": {"rotation": {
                "0.0": [0, 0, 0], "0.15": [48, 0, 0], "0.3": [74, 0, 0], "0.4": [82, 0, 0],
            }},
        },
    }


def validate_rig(model, name):
    bones = {b["name"]: b.get("parent") for b in model["minecraft:geometry"][0]["bones"]}
    for side, _, _ in HANDS:
        chain = [side + part for part in ("Arm", "ForeArm", "Hand", "HandLocator")]
        for parent, child in zip(chain, chain[1:]):
            if parent not in bones or bones.get(child) != parent:
                raise ValueError(f"{name} needs {parent} -> {child}")


def adapt(source, destination):
    destination = destination.resolve()
    if destination.exists():
        raise FileExistsError(destination)
    ids = sorted(p.stem for p in MESHES.glob("*.json"))
    if not ids:
        raise ValueError(f"Missing meshes under {MESHES}")
    with ZipFile(source) as model:
        manifests = [n for n in model.namelist() if PurePosixPath(n).name == "ysm.json"]
        if len(manifests) != 1:
            raise ValueError("Expected one YSM model in the archive")
        prefix = manifests[0][:-len("ysm.json")]
        files = {}
        for entry in model.infolist():
            if entry.is_dir() or not entry.filename.startswith(prefix):
                continue
            name = entry.filename[len(prefix):]
            path = destination / name
            if (":" in name or "\\" in name or ".." in PurePosixPath(name).parts
                    or not path.resolve().is_relative_to(destination) or path in files):
                raise ValueError(f"Unsafe or duplicate archive path {name!r}")
            files[path] = entry
        for name in ("models/main.json", "models/arm.json"):
            validate_rig(json.loads(model.read(prefix + name)), name)
        manifest = json.loads(model.read(manifests[0]))
        arm = json.loads(model.read(prefix + ARM_FILE))
        for item in ids:
            for side, hand, sign in HANDS:
                key = f"use_{hand}$programmable_staff:{item}"
                if key in arm["animations"]:
                    raise ValueError(f"Already has {key}")
                arm["animations"][key] = use_pose(side, sign)
        metadata = manifest["metadata"]
        metadata["name"] += " · 可编程法杖"
        metadata["tips"] = metadata.get("tips", "") + f"  0.20.0 · 添加了 {len(ids)} 把法杖的主副手动作。"
        patches = {destination / "ysm.json": manifest, destination / ARM_FILE: arm}
        destination.mkdir(parents=True, exist_ok=False)
        for path, entry in files.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open("xb") as out:
                if path in patches:
                    out.write(json.dumps(patches[path], ensure_ascii=False, indent=2).encode("utf8"))
                else:
                    out.write(model.read(entry))
    print(f"{destination} ({len(ids) * 2} poses)")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    adapt(args.source, args.destination)
