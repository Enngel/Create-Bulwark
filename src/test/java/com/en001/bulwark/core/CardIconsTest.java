package com.en001.bulwark.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CardIconsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/create_bulwark");
    private static final Path RECIPES = Path.of("src/main/resources/data/create_bulwark/recipe");

    @Test
    void everyCraftedCardHasAnIcon() throws IOException {
        assertEquals(new HashSet<>(CardIcons.PERKS), crafted("perk_card_", "create_bulwark:shield_perk"));
        assertEquals(new HashSet<>(CardIcons.SHAPES), crafted("shape_card_", "create_bulwark:shield_type"));
        assertEquals(CardIcons.PERKS.size(), new HashSet<>(CardIcons.PERKS).size());
    }

    @Test
    void theModelPicksThePictureOfTheCard() throws IOException {
        checkModel(CardIcons.PERKS, "perk");
        checkModel(CardIcons.SHAPES, "shape");
    }

    @Test
    void unknownAndBlankCardsKeepThePlainPicture() {
        for (List<String> ids : List.of(CardIcons.PERKS, CardIcons.SHAPES)) {
            for (String id : List.of("", "other_pack:rebound", "create_bulwark:none")) {
                assertEquals(0f, CardIcons.property(ids, id));
            }
            assertEquals(0f, CardIcons.property(ids, null));
        }
    }

    private static Set<String> crafted(String prefix, String component) throws IOException {
        Set<String> cards = new HashSet<>();
        try (Stream<Path> files = Files.list(RECIPES)) {
            for (Path file : files.filter(f -> f.getFileName().toString().startsWith(prefix)).toList()) {
                JsonObject components = json(file).getAsJsonObject("result").getAsJsonObject("components");
                if (components != null && components.has(component)) {
                    cards.add(components.get(component).getAsString());
                }
            }
        }
        return cards;
    }

    private static void checkModel(List<String> ids, String kind) throws IOException {
        JsonArray overrides = json(ASSETS.resolve("models/item/" + kind + "_card.json")).getAsJsonArray("overrides");
        for (String id : ids) {
            String name = id.substring(id.indexOf(':') + 1);
            String picked = "";
            float before = 0;
            for (JsonElement e : overrides) {
                float value = e.getAsJsonObject().getAsJsonObject("predicate").get("create_bulwark:" + kind).getAsFloat();
                assertTrue(value > before, "overrides must rise");
                before = value;
                if (CardIcons.property(ids, id) >= value) {
                    picked = e.getAsJsonObject().get("model").getAsString();
                }
            }
            assertEquals("create_bulwark:card/" + kind + "/" + name, picked);
            assertTrue(Files.exists(ASSETS.resolve("models/card/" + kind + "/" + name + ".json")), name);
            assertTrue(Files.exists(ASSETS.resolve("textures/item/" + kind + "/" + name + ".png")), name);
        }
        assertEquals(ids.size(), overrides.size());
    }

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
}
