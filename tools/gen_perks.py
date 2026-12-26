import json
import os

import shapes_roster as roster

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
NS = roster.NS


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def save(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


INTRO = {
    "en_us": "$(thing)Perk cards$(): one at a time. Right-click the $(item)Shape Lens$() with the card, or use its screen."
             "$(br2)What a card saves or does costs $(thing)Pulse$(). Without Pulse the shield still holds, but the card "
             "stops helping. Its weaknesses always count.$(br2)The goggles name the card and show how strongly it works.",
    "es_es": "$(thing)Tarjetas de ventaja$(): una cada vez. Haz clic derecho en la $(item)Lente de forma$() con la tarjeta, "
             "o usa su pantalla.$(br2)Lo que una tarjeta ahorra o hace cuesta $(thing)Pulso$(). Sin Pulso el escudo aguanta, "
             "pero la tarjeta deja de ayudar. Sus debilidades siempre cuentan.$(br2)Las gafas dicen qué tarjeta hay y con "
             "cuánta fuerza actúa.",
}


def manual_pages(perks, lang, text):
    pages = [{"type": "patchouli:text", "anchor": "perks", "text": INTRO[lang]}]
    ids = [p["id"].split(":")[1] for p in perks]
    for pid in ids:
        key = "perk.%s.%s" % (NS, pid)
        pages.append({"type": "patchouli:text", "anchor": "perk_" + pid, "title": text[key], "text": text[key + ".desc"]})
    for i in range(0, len(ids), 2):
        page = {"type": "patchouli:crafting", "anchor": "perk_recipe_%d" % (i // 2), "recipe": "%s:perk_card_%s" % (NS, ids[i])}
        if i + 1 < len(ids):
            page["recipe2"] = "%s:perk_card_%s" % (NS, ids[i + 1])
        pages.append(page)
    return pages


def write_manual(shape, perks, lang, text):
    path = os.path.join(ROOT, "assets", NS, "patchouli_books", "field_manual", lang, "entries", "type_%s.json" % shape)
    d = load(path)
    d["pages"] = [p for p in d["pages"] if not p.get("anchor", "").startswith("perk")
                  and not p.get("text", "").startswith(("$(thing)Perk cards$()", "$(thing)Tarjetas de ventaja$()"))]
    d["pages"] += manual_pages(perks, lang, text)
    save(path, d)


def main():
    text = load(os.path.join(ROOT, "..", "..", "..", "tools", "lang", "shapes.json"))
    for t in roster.TYPES:
        if t.get("perks"):
            path = os.path.join(ROOT, "data", NS, "bulwark", "shield_type", t["id"] + ".json")
            d = load(path)
            d["perks"] = roster.data(t)["perks"]
            save(path, d)
            for lang in ("en_us", "es_es"):
                write_manual(t["id"], d["perks"], lang, text[lang])
    for pid, item in roster.PERK_CARD_ITEM.items():
        save(os.path.join(ROOT, "data", NS, "recipe", "perk_card_%s.json" % pid), {
            "type": "minecraft:crafting_shapeless",
            "ingredients": [{"item": "minecraft:paper"}, {"item": item}, {"tag": "c:plates/iron"}],
            "result": {"id": NS + ":perk_card", "count": 1, "components": {NS + ":shield_perk": NS + ":" + pid}}})
    for lang in ("en_us", "es_es"):
        path = os.path.join(ROOT, "assets", NS, "lang", lang + ".json")
        d = load(path)
        d.update({k: v for k, v in text[lang].items() if k.startswith("perk." + NS) or k == NS + ".shape.goggles_perk"})
        save(path, d)
    print("perks:", len(roster.PERK_CARD_ITEM))


if __name__ == "__main__":
    main()
