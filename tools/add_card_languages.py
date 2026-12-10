#!/usr/bin/env python3
"""Adds/refreshes the fr and de sections of app/src/main/assets/catalog/card_localizations.json
from tools/card_texts_fr_de.py. en/ru/uk are left untouched. Run from the project root."""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from card_texts_fr_de import LABELS, cards

path = "app/src/main/assets/catalog/card_localizations.json"
data = json.load(open(path, encoding="utf-8"))
en = data["en"]
for lang in ("fr", "de"):
    c = cards(lang)
    missing = set(en["cards"]) - set(c)
    extra = set(c) - set(en["cards"])
    if missing or extra:
        raise SystemExit(f"{lang}: missing {sorted(missing)} extra {sorted(extra)}")
    if set(LABELS[lang]) != set(en["labels"]):
        raise SystemExit(f"{lang}: label keys differ: {set(en['labels']) ^ set(LABELS[lang])}")
    data[lang] = {"labels": LABELS[lang], "cards": {k: c[k] for k in en["cards"]}}
json.dump(data, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print("languages:", list(data))
