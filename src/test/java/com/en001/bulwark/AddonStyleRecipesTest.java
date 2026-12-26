package com.en001.bulwark;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AddonStyleRecipesTest {
    private static final Path DIR = Path.of("src/main/resources/data/create_bulwark/recipe/compat");
    private static final Path STYLES = Path.of("src/main/resources/assets/create_bulwark/create_bulwark/style");

    @Test
    void everyAddonRecipeIsConditionalAndGivesARealStyle() throws Exception {
        List<Path> files;
        try (Stream<Path> s = Files.list(DIR)) {
            files = s.filter(p -> p.toString().endsWith(".json")).toList();
        }
        assertTrue(files.size() >= 50, "one recipe per add-on, found " + files.size());
        for (Path f : files) {
            JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject cond = o.getAsJsonArray("neoforge:conditions").get(0).getAsJsonObject();
            assertEquals("neoforge:mod_loaded", cond.get("type").getAsString(), f.toString());
            String modid = cond.get("modid").getAsString();
            assertTrue(f.getFileName().toString().equals("style_card_" + modid + ".json"), f + " is named after its add-on");
            String style = o.getAsJsonObject("result").getAsJsonObject("components").get("create_bulwark:style").getAsString();
            assertTrue(style.startsWith("create_bulwark:"), style);
            assertTrue(Files.exists(STYLES.resolve(style.substring("create_bulwark:".length()) + ".json")), f + ": no style " + style);
            assertEquals("create_bulwark:style_card", o.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("item").getAsString());
        }
    }
}
