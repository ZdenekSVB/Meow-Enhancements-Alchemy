"""Generates plan item models, crafting recipes and lang keys for the brewing stand upgrades.

Run from the mod folder: python -I tools/gen_plans.py
Textures come from tools/GenPlanTextures.java. Existing lang keys are kept.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = ROOT / "src/main/resources"
CLIENT = ROOT / "src/client/resources"

# id: (pattern, key, english name, czech name, english hint, czech hint)
PLANS = {
    "storage_plan": (["SSS", "PBP", "GGG"], {"S": "minecraft:string", "P": "minecraft:paper", "B": "minecraft:barrel", "G": "minecraft:glass_bottle"},
                     "Storage Plan", "Plánek: Úložiště",
                     "Adds 9 slots next to the stand", "Přidá 9 slotů vedle stojanu"),
    "strong_plan": (["DDD", "PGP", " A "], {"D": "minecraft:glowstone_dust", "P": "minecraft:paper", "G": "minecraft:glowstone", "A": "minecraft:amethyst_shard"},
                    "Potency Plan", "Plánek: Silnější",
                    "Glowstone on a level II potion makes level III", "Světlitový prášek na lektvar II udělá úroveň III"),
    "fast_plan": (["BBB", "PRP", " D "], {"B": "minecraft:blaze_powder", "P": "minecraft:paper", "R": "minecraft:blaze_rod", "D": "minecraft:redstone"},
                  "Quick Brew Plan", "Plánek: Rychlé vaření",
                  "Brews twice as fast, uses twice the fuel", "Vaří 2× rychleji, spálí 2× víc paliva"),
    "mix_plan": (["GSG", "PCP"], {"G": "minecraft:glass_bottle", "S": "minecraft:slime_ball", "P": "minecraft:paper", "C": "minecraft:cauldron"},
                 "Mixing Plan", "Plánek: Míchání",
                 "Pour a potion onto a bottle, brew with a slime ball", "Přilij lektvar na lahev a uvař se slizem"),
    "chain_plan": (["RWR", "PHP"], {"R": "minecraft:redstone", "W": "minecraft:writable_book", "P": "minecraft:paper", "H": "minecraft:hopper"},
                   "Chain Plan", "Plánek: Řetěz",
                   "Brews potions from the notebook in batches", "Vaří lektvary ze zápisníku po várkách"),
}

EXTRA = {
    "en_us": {
        "item.minecraft.potion.effect.meow_alchemy.mixed": "Mixed Potion",
        "item.minecraft.splash_potion.effect.meow_alchemy.mixed": "Mixed Splash Potion",
        "item.minecraft.lingering_potion.effect.meow_alchemy.mixed": "Mixed Lingering Potion",
        "item.minecraft.tipped_arrow.effect.meow_alchemy.mixed": "Arrow of Mixed Effects",
        "gui.meow_alchemy.plan.empty": "Plan slot: %s",
        "gui.meow_alchemy.plan.insert": "Click with the plan to insert it",
        "gui.meow_alchemy.plan.installed": "Installed: %s",
        "gui.meow_alchemy.plan.remove": "Click with an empty hand to take it out",
        "gui.meow_alchemy.tab.storage": "Storage",
        "gui.meow_alchemy.tab.chain": "Chain",
        "gui.meow_alchemy.mix.added": "Mixes in: %s",
        "gui.meow_alchemy.mix.hint": "Brew with a slime ball to mix",
    },
    "cs_cz": {
        "item.minecraft.potion.effect.meow_alchemy.mixed": "Smíchaný lektvar",
        "item.minecraft.splash_potion.effect.meow_alchemy.mixed": "Smíchaný vrhací lektvar",
        "item.minecraft.lingering_potion.effect.meow_alchemy.mixed": "Smíchaný doznívající lektvar",
        "item.minecraft.tipped_arrow.effect.meow_alchemy.mixed": "Šíp smíchaných efektů",
        "gui.meow_alchemy.plan.empty": "Místo na plánek: %s",
        "gui.meow_alchemy.plan.insert": "Klikni plánkem a vlož ho",
        "gui.meow_alchemy.plan.installed": "Vloženo: %s",
        "gui.meow_alchemy.plan.remove": "Klikni prázdnou rukou a vyndej ho",
        "gui.meow_alchemy.tab.storage": "Úložiště",
        "gui.meow_alchemy.tab.chain": "Řetěz",
        "gui.meow_alchemy.mix.added": "Přimíchá se: %s",
        "gui.meow_alchemy.mix.hint": "Uvař se slizem a smíchá se",
    },
}


def write(path: Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


for pid, (pattern, key, en, cs, en_hint, cs_hint) in PLANS.items():
    write(CLIENT / f"assets/meow_alchemy/items/{pid}.json",
          {"model": {"type": "minecraft:model", "model": f"meow_alchemy:item/{pid}"}})
    write(CLIENT / f"assets/meow_alchemy/models/item/{pid}.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": f"meow_alchemy:item/{pid}"}})
    write(MAIN / f"data/meow_alchemy/recipe/{pid}.json",
          {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern,
           "result": {"id": f"meow_alchemy:{pid}"}})
    EXTRA["en_us"][f"item.meow_alchemy.{pid}"] = en
    EXTRA["en_us"][f"item.meow_alchemy.{pid}.hint"] = en_hint
    EXTRA["cs_cz"][f"item.meow_alchemy.{pid}"] = cs
    EXTRA["cs_cz"][f"item.meow_alchemy.{pid}.hint"] = cs_hint

for lang, keys in EXTRA.items():
    path = MAIN / f"assets/meow_alchemy/lang/{lang}.json"
    data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    data.update(keys)
    write(path, dict(sorted(data.items())))

print(f"{len(PLANS)} plans written")
