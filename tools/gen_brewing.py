"""Generates brewing recipes and potion names for Meow Alchemy.

Run from the mod folder:  python tools/gen_brewing.py
Writes src/main/resources/data/meow_alchemy/recipe/brewing/*.json and the potion keys of
src/main/resources/assets/meow_alchemy/lang/{en_us,cs_cz}.json (other lang keys are kept).
Keep POTIONS in sync with AlchemyPotions.java.
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
OUT = RES / "data/meow_alchemy/recipe/brewing"

# id, reagent from Awkward Potion, has long (redstone), has strong (glowstone), English, Czech (genitive)
POTIONS = [
    ("haste", "gold_ingot", True, True, "Haste", "spěchu"),
    ("resistance", "armadillo_scute", True, True, "Resistance", "odolnosti"),
    ("absorption", "honeycomb", True, True, "Absorption", "absorpce"),
    ("saturation", "honey_bottle", False, True, "Saturation", "sytosti"),
    ("levitation", "shulker_shell", True, True, "Levitation", "levitace"),
    ("glowing", "glow_ink_sac", True, False, "Glowing", "záře"),
    ("dolphins_grace", "nautilus_shell", True, False, "Dolphin's Grace", "delfíní milosti"),
    ("health_boost", "golden_apple", True, True, "Health Boost", "posílení zdraví"),
    ("hunger", "rotten_flesh", True, True, "Hunger", "hladu"),
    ("darkness", "echo_shard", True, False, "Darkness", "temnoty"),
]
# Potions for animals (dev.meow.alchemy.animal.AnimalPotions): id, reagent, has long, needed mod or None, English, Czech.
ANIMAL = [
    ("growth", "bone_meal", False, None, "Growth", "růstu"),
    ("fertility", "wheat", False, None, "Fertility", "plodnosti"),
    ("youth", "golden_dandelion", True, None, "Youth", "omlazení"),
    ("hen_form", "feather", True, None, "Hen Form", "proměny ve slepici"),
    ("rabbit_form", "rabbit_hide", True, None, "Rabbit Form", "proměny v králíka"),
    ("parrot_form", "wheat_seeds", True, None, "Parrot Form", "proměny v papouška"),
    ("sex_change", "chorus_fruit", False, "meow_genetics", "Sex Change", "změny pohlaví"),
]
# Vanilla Potion of Luck exists but has no recipe.
VANILLA = [("minecraft:luck", "emerald")]

CONTAINERS = ["potion", "splash_potion", "lingering_potion"]


def recipe(container_in, potion_in, reagent, container_out, potion_out):
    return {
        "type": "minecraft:brewing",
        "input": {"item": f"minecraft:{container_in}", "potion_contents": {"potions": potion_in}},
        "output": {"components": {"minecraft:potion_contents": {"potion": potion_out}}, "id": f"minecraft:{container_out}"},
        "reagent": {"item": f"minecraft:{reagent}"},
    }


def short(potion):
    return potion.split(":")[1]


recipes = {}


def add(container_in, potion_in, reagent, container_out, potion_out):
    name = f"{container_in}_{short(potion_in)}_{reagent}"
    recipes[name] = recipe(container_in, potion_in, reagent, container_out, potion_out)


def add_line(base, reagent, variants):
    for c in CONTAINERS:
        add(c, "minecraft:awkward", reagent, c, base)
        for upgrade, variant in variants:
            add(c, base, upgrade, c, variant)
    for potion in [base] + [v for _, v in variants]:
        add("potion", potion, "gunpowder", "splash_potion", potion)
        add("splash_potion", potion, "dragon_breath", "lingering_potion", potion)


for pid, reagent, has_long, has_strong, _, _ in POTIONS:
    base = f"meow_alchemy:{pid}"
    variants = []
    if has_long:
        variants.append(("redstone", f"meow_alchemy:long_{pid}"))
    if has_strong:
        variants.append(("glowstone_dust", f"meow_alchemy:strong_{pid}"))
    add_line(base, reagent, variants)
for potion, reagent in VANILLA:
    add_line(potion, reagent, [])
for pid, reagent, has_long, mod, _, _ in ANIMAL:
    before = set(recipes)
    add_line(f"meow_alchemy:{pid}", reagent, [("redstone", f"meow_alchemy:long_{pid}")] if has_long else [])
    if mod:
        for name in set(recipes) - before:
            recipes[name]["fabric:load_conditions"] = [{"condition": "fabric:all_mods_loaded", "values": [mod]}]

OUT.mkdir(parents=True, exist_ok=True)
for old in OUT.glob("*.json"):
    old.unlink()
for name, data in sorted(recipes.items()):
    (OUT / f"{name}.json").write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

EN = {"potion": "Potion of {}", "splash_potion": "Splash Potion of {}", "lingering_potion": "Lingering Potion of {}", "tipped_arrow": "Arrow of {}"}
CS = {"potion": "Lektvar {}", "splash_potion": "Vrhací lektvar {}", "lingering_potion": "Doznívající lektvar {}", "tipped_arrow": "Šíp {}"}
for lang, fmt, col in (("en_us", EN, 4), ("cs_cz", CS, 5)):
    path = RES / f"assets/meow_alchemy/lang/{lang}.json"
    data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    data = {k: v for k, v in data.items() if not k.startswith("item.minecraft.")}
    for p in POTIONS + ANIMAL:
        for kind, pattern in fmt.items():
            data[f"item.minecraft.{kind}.effect.meow_alchemy.{p[0]}"] = pattern.format(p[col])
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

print(f"{len(recipes)} recipes")
