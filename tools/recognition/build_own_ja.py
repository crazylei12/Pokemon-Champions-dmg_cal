"""Build offline Japanese aliases from PokeAPI data/v2/csv/*_names.csv."""

import csv
import json
import re
from collections import defaultdict
from pathlib import Path
from unicodedata import normalize

root = Path(__file__).resolve().parents[2]
entries = json.loads(
    (root / "src/data/localization/zh-Hans.json").read_text(encoding="utf8")
)


def key(text):
    return re.sub(r"[\s’'·・-]", "", normalize("NFKC", text)).lower()


aliases = {}
for kind in ("species", "ability", "move", "item"):
    stem = "pokemon_species" if kind == "species" else kind
    names = defaultdict(dict)
    with open(stem + "_names.csv", encoding="utf8") as source:
        for row in list(csv.reader(source))[1:]:
            names[row[0]][row[1]] = row[2]
    lookup = defaultdict(set)
    for translations in names.values():
        if "1" not in translations:
            continue
        for lang in ("9", "12"):
            if translations.get(lang):
                lookup[key(translations[lang])].add(translations["1"])
    if kind == "species":
        species_names = lookup
    missing = []
    for entry in entries:
        if entry["entityType"] != kind:
            continue
        en = entry["englishName"]
        zh = entry["localizedNames"]["zh-Hans"][0]
        matches = lookup[key(en)] or lookup[key(zh)]
        if not matches and kind == "item" and "进化石" in zh:
            base, suffix = normalize("NFKC", zh).split("进化石")
            matches = {name + "ナイト" + suffix for name in species_names[key(base)]}
        if not matches and kind == "ability" and en == "Special Order":
            matches = {"とくじょう"}
        if len(matches) == 1:
            aliases[entry["canonicalId"]] = next(iter(matches))
        elif kind != "species" or "-" not in en:
            missing.append(en)
    print(kind, sum(k.startswith(kind + ".") for k in aliases), "unmatched:", missing)
target = root / "android-app/app/src/main/assets/own-ja.json"
target.write_text(
    json.dumps(aliases, ensure_ascii=False, indent=2, sort_keys=True) + "\n",
    encoding="utf8",
)
