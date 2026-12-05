#!/usr/bin/env python3
"""
Convert modern Java Edition plains-village structure templates for Minecraft 1.12.2.

The source templates are read from the user's own Minecraft client JAR. Converted
files are written locally and are deliberately not bundled in this repository.
Requires: pip install -r tools/requirements.txt
"""
from __future__ import annotations

import argparse
import collections
import gzip
import io
import sys
import zipfile
from pathlib import Path

import nbtlib


WOOD_TYPES = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak")
WOOD_VARIANTS = {
    "oak": "oak", "spruce": "spruce", "birch": "birch",
    "jungle": "jungle", "acacia": "acacia", "dark_oak": "dark_oak",
}
COLOR_NAMES = (
    "white", "orange", "magenta", "light_blue", "yellow", "lime",
    "pink", "gray", "light_gray", "cyan", "purple", "blue",
    "brown", "green", "red", "black",
)

# Modern blocks that have a close 1.12.2 equivalent.
DIRECT_MAP = {
    "grass_block": ("grass", {}),
    "dirt_path": ("grass_path", {}),
    "coarse_dirt": ("dirt", {"variant": "coarse_dirt"}),
    "podzol": ("dirt", {"variant": "podzol"}),
    "stone_bricks": ("stonebrick", {"variant": "default"}),
    "mossy_stone_bricks": ("stonebrick", {"variant": "mossy"}),
    "cracked_stone_bricks": ("stonebrick", {"variant": "cracked"}),
    "chiseled_stone_bricks": ("stonebrick", {"variant": "chiseled"}),
    "cobblestone_stairs": ("stone_stairs", {}),
    "mossy_cobblestone_stairs": ("stone_stairs", {}),
    "cobblestone_slab": ("stone_slab", {"variant": "cobblestone"}),
    "stone_brick_slab": ("stone_slab", {"variant": "stonebrick"}),
    "brick_slab": ("stone_slab", {"variant": "brick"}),
    "smooth_stone_slab": ("stone_slab", {"variant": "stone"}),
    "lectern": ("bookshelf", {}),
    "barrel": ("chest", {}),
    "smoker": ("furnace", {}),
    "blast_furnace": ("furnace", {}),
    "cartography_table": ("crafting_table", {}),
    "fletching_table": ("crafting_table", {}),
    "loom": ("crafting_table", {}),
    "stonecutter": ("crafting_table", {}),
    "grindstone": ("anvil", {}),
    "composter": ("cauldron", {}),
    "lantern": ("torch", {}),
    "wall_torch": ("torch", {}),
    "soul_lantern": ("torch", {}),
    "bell": ("gold_block", {}),
    "chain": ("iron_bars", {}),
    "campfire": ("fire", {}),
    "soul_campfire": ("fire", {}),
    "jigsaw": ("air", {}),
    "structure_block": ("air", {}),
    "structure_void": ("air", {}),
    "light": ("air", {}),
    "mangrove_roots": ("fence", {}),
    "rooted_dirt": ("dirt", {}),
    "mud_bricks": ("brick_block", {}),
    "mud_brick_stairs": ("brick_stairs", {}),
    "mud_brick_slab": ("stone_slab", {"variant": "brick"}),
    "bricks": ("brick_block", {}),
    "polished_andesite": ("stone", {"variant": "andesite"}),
    "polished_diorite": ("stone", {"variant": "diorite"}),
    "polished_granite": ("stone", {"variant": "granite"}),
    "andesite": ("stone", {"variant": "andesite"}),
    "diorite": ("stone", {"variant": "diorite"}),
    "granite": ("stone", {"variant": "granite"}),
    "smooth_stone": ("stone", {"variant": "stone"}),
    "terracotta": ("hardened_clay", {}),
    "white_bed": ("bed", {}),
    "orange_bed": ("bed", {}),
    "magenta_bed": ("bed", {}),
    "light_blue_bed": ("bed", {}),
    "yellow_bed": ("bed", {}),
    "lime_bed": ("bed", {}),
    "pink_bed": ("bed", {}),
    "gray_bed": ("bed", {}),
    "light_gray_bed": ("bed", {}),
    "cyan_bed": ("bed", {}),
    "purple_bed": ("bed", {}),
    "blue_bed": ("bed", {}),
    "brown_bed": ("bed", {}),
    "green_bed": ("bed", {}),
    "red_bed": ("bed", {}),
    "black_bed": ("bed", {}),
}

# Properties that do not exist in 1.12.2 and must not be passed to its state parser.
UNSUPPORTED_PROPERTIES = {
    "waterlogged", "has_book", "instrument", "note", "hanging",
    "attached", "berries", "lit", "signal_fire",
    "honey_level", "distance", "persistent", "snowy",
}

def split_name(name: str) -> tuple[str, str]:
    if ":" in name:
        namespace, path = name.split(":", 1)
        if namespace != "minecraft":
            return namespace, path
        return namespace, path
    return "minecraft", name

def remap_block(name: str, properties: dict[str, str]) -> tuple[str, dict[str, str], str | None]:
    namespace, path = split_name(name)
    if namespace != "minecraft":
        return "minecraft:stone", {}, f"non-vanilla block {name}"

    if path in ("air", "cave_air", "void_air"):
        return "minecraft:air", {}, None

    if path in DIRECT_MAP:
        target, forced = DIRECT_MAP[path]
        converted = {**properties, **forced}
        if path.endswith("_slab") and "type" in converted:
            slab_type = converted.pop("type")
            if slab_type == "double":
                target = "double_wooden_slab" if path.startswith(tuple(f"{w}_" for w in WOOD_TYPES)) else "double_stone_slab"
            elif slab_type in ("top", "bottom"):
                converted["half"] = slab_type
        return f"minecraft:{target}", converted, None

    for wood in WOOD_TYPES:
        if path == f"{wood}_planks":
            return "minecraft:planks", {**properties, "variant": WOOD_VARIANTS[wood]}, None
        if path in (f"{wood}_log", f"{wood}_wood", f"stripped_{wood}_log", f"stripped_{wood}_wood"):
            variant = WOOD_VARIANTS[wood]
            target = "log2" if wood in ("acacia", "dark_oak") else "log"
            return f"minecraft:{target}", {**properties, "variant": variant}, None
        if path == f"{wood}_leaves":
            target = "leaves2" if wood in ("acacia", "dark_oak") else "leaves"
            return f"minecraft:{target}", {**properties, "variant": WOOD_VARIANTS[wood]}, None
        if path == f"{wood}_sapling":
            return "minecraft:sapling", {**properties, "type": WOOD_VARIANTS[wood]}, None
        if path == f"{wood}_slab":
            converted = {**properties, "variant": WOOD_VARIANTS[wood]}
            slab_type = converted.pop("type", None)
            if slab_type == "double":
                return "minecraft:double_wooden_slab", {"variant": WOOD_VARIANTS[wood]}, None
            if slab_type in ("top", "bottom"):
                converted["half"] = slab_type
            return "minecraft:wooden_slab", converted, None
        if path == f"{wood}_fence":
            return "minecraft:fence", properties, None
        if path == f"{wood}_fence_gate":
            return "minecraft:fence_gate", properties, None
        if path == f"{wood}_door":
            return "minecraft:wooden_door", properties, None
        if path == f"{wood}_trapdoor":
            return "minecraft:trapdoor", properties, None
        if path == f"{wood}_stairs":
            return f"minecraft:{wood}_stairs", properties, None
        if path == f"{wood}_button":
            return "minecraft:wooden_button", properties, None
        if path == f"{wood}_pressure_plate":
            return "minecraft:wooden_pressure_plate", properties, None
        if path == f"{wood}_sign":
            return "minecraft:standing_sign", properties, None
        if path == f"{wood}_wall_sign":
            return "minecraft:wall_sign", properties, None
        if path == f"{wood}_hanging_sign":
            return "minecraft:fence", {}, f"{path} has no 1.12.2 equivalent"

    if path.endswith("_wool") or path.endswith("_carpet") or path.endswith("_terracotta") or path.endswith("_concrete") or path.endswith("_concrete_powder"):
        color = path.split("_", 1)[0]
        if color == "light_gray":
            color = "silver"
        if color in COLOR_NAMES or color == "silver":
            target = "wool" if path.endswith("_wool") else (
                "carpet" if path.endswith("_carpet") else "stained_hardened_clay"
            )
            return f"minecraft:{target}", {**properties, "color": color}, None

    if path.endswith("_stained_glass"):
        color = path[:-len("_stained_glass")]
        if color == "light_gray":
            color = "silver"
        if color in COLOR_NAMES or color == "silver":
            return "minecraft:stained_glass", {**properties, "color": color}, None
    if path.endswith("_stained_glass_pane"):
        color = path[:-len("_stained_glass_pane")]
        if color == "light_gray":
            color = "silver"
        if color in COLOR_NAMES or color == "silver":
            return "minecraft:stained_glass_pane", {**properties, "color": color}, None

    if path == "short_grass" or path == "grass":
        return "minecraft:tallgrass", {**properties, "type": "grass"}, None
    if path == "fern":
        return "minecraft:tallgrass", {**properties, "type": "fern"}, None
    if path == "large_fern":
        return "minecraft:double_plant", {**properties, "variant": "fern"}, None
    if path == "tall_grass":
        return "minecraft:double_plant", {**properties, "variant": "grass"}, None
    if path == "dandelion":
        return "minecraft:yellow_flower", {}, None
    if path == "poppy":
        return "minecraft:red_flower", {**properties, "type": "poppy"}, None
    if path in ("blue_orchid", "allium", "oxeye_daisy", "orange_tulip",
                "pink_tulip", "red_tulip", "white_tulip"):
        return "minecraft:red_flower", {**properties, "type": path}, None
    if path == "azure_bluet":
        return "minecraft:red_flower", {"type": "houstonia"}, None
    if path == "cornflower":
        return "minecraft:red_flower", {"type": "blue_orchid"}, "cornflower approximated as blue orchid"
    if path == "lily_of_the_valley":
        return "minecraft:red_flower", {"type": "oxeye_daisy"}, "lily of the valley approximated as oxeye daisy"

    # Preserve unchanged IDs where 1.12.2 has the same registry name.
    return f"minecraft:{path}", properties, None

def convert_template(raw: bytes, source_name: str, warnings: collections.Counter) -> bytes:
    source = nbtlib.File.from_fileobj(gzip.GzipFile(fileobj=io.BytesIO(raw)))
    palette = source.get("palette")
    if palette is None:
        raise ValueError(f"{source_name}: missing palette; unsupported structure format")

    for entry in palette:
        original = str(entry["Name"])
        props_tag = entry.get("Properties", nbtlib.Compound())
        props = {str(k): str(v) for k, v in props_tag.items()}
        mapped_name, mapped_props, warning = remap_block(original, props)
        if warning:
            warnings[warning] += 1
        entry["Name"] = nbtlib.String(mapped_name)
        clean_props = nbtlib.Compound()
        for key, value in mapped_props.items():
            if key not in UNSUPPORTED_PROPERTIES:
                clean_props[key] = nbtlib.String(value)
        if clean_props:
            entry["Properties"] = clean_props
        elif "Properties" in entry:
            del entry["Properties"]

    # Newer block-entity payloads and entity NBT are not guaranteed to be
    # understood by 1.12.2. Chests therefore generate empty; villagers are
    # spawned by the town generator rather than embedded in structure files.
    for block in source.get("blocks", []):
        if "nbt" in block:
            del block["nbt"]
    if "entities" in source:
        del source["entities"]

    source["DataVersion"] = nbtlib.Int(1343)
    output = io.BytesIO()
    source.write(output)
    return gzip.compress(output.getvalue())

def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", required=True, type=Path, help="Path to a modern Java Edition client JAR")
    parser.add_argument(
        "--output", type=Path,
        default=Path("config/modernworldgeneration/village_templates"),
        help="Local output folder (default: config/modernworldgeneration/village_templates)",
    )
    args = parser.parse_args()

    if not args.jar.is_file():
        parser.error(f"client JAR not found: {args.jar}")

    roots = (
        "data/minecraft/structure/village/plains/",
        "data/minecraft/structures/village/plains/",
    )
    converted = 0
    warnings: collections.Counter = collections.Counter()

    with zipfile.ZipFile(args.jar) as jar:
        candidates = [
            name for name in jar.namelist()
            if name.endswith(".nbt")
            and any(name.startswith(root) for root in roots)
            and "/zombie/" not in name
            and "/villagers/" not in name
        ]
        if not candidates:
            parser.error("No modern plains-village structure templates were found in this JAR.")

        for name in sorted(candidates):
            relative = name.split("/village/plains/", 1)[1]
            destination = args.output / relative
            destination.parent.mkdir(parents=True, exist_ok=True)
            try:
                converted_bytes = convert_template(jar.read(name), name, warnings)
                destination.write_bytes(converted_bytes)
                converted += 1
            except Exception as exc:
                print(f"SKIPPED {name}: {exc}", file=sys.stderr)

    print(f"Converted {converted} plains-village templates into: {args.output}")
    if warnings:
        print("\nCompatibility substitutions / warnings:")
        for warning, count in sorted(warnings.items()):
            print(f"  {count:4}  {warning}")
    print("\nReview the warnings before using the templates in a world.")
    return 0 if converted else 1

if __name__ == "__main__":
    raise SystemExit(main())
