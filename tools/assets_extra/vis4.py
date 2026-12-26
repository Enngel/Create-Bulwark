for _style, _ingredient in (("deflector_screen", "minecraft:light_blue_stained_glass_pane"),
                            ("kinetic_barrier", "minecraft:lapis_lazuli")):
    put(D("recipe/style_card_%s.json" % _style), {"type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": NS + ":style_card"}, {"item": _ingredient}],
        "result": {"id": NS + ":style_card", "count": 1, "components": {NS + ":style": NS + ":" + _style}}})
