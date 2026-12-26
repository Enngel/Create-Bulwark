package com.en001.bulwark.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemSummariesTest {
    private static final Path LANG = Path.of("src/main/resources/assets/create_bulwark/lang");

    private static JsonObject lang(String l) throws Exception {
        return JsonParser.parseString(Files.readString(LANG.resolve(l + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static List<String> itemIds() throws Exception {
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/assets/create_bulwark/models/item"))) {
            List<String> ids = new ArrayList<>();
            s.forEach(p -> ids.add(p.getFileName().toString().replace(".json", "")));
            return ids;
        }
    }

    @Test
    void everyItemHasASummaryInBothLanguages() throws Exception {
        for (String l : new String[]{"en_us", "es_es"}) {
            JsonObject o = lang(l);
            List<String> ids = itemIds();
            assertTrue(ids.size() >= 19, "item models found");
            for (String id : ids) {
                String base = (o.has("block.create_bulwark." + id) ? "block" : "item") + ".create_bulwark." + id + ".tooltip";
                assertTrue(o.has(base + ".summary"), l + " lacks " + base + ".summary");
                for (int i = 1; i < 10; i++) {
                    boolean cond = o.has(base + ".condition" + i), beh = o.has(base + ".behaviour" + i);
                    assertEquals(cond, beh, l + " " + base + ": condition" + i + " and behaviour" + i + " go together");
                }
            }
        }
    }

    @Test
    void highlightsArePaired() throws Exception {
        for (String l : new String[]{"en_us", "es_es"}) {
            JsonObject o = lang(l);
            for (String k : o.keySet()) {
                if ((k.startsWith("block.create_bulwark.") || k.startsWith("item.create_bulwark.")) && k.contains(".tooltip.")) {
                    String v = o.get(k).getAsString();
                    assertEquals(0, v.chars().filter(c -> c == '_').count() % 2, l + " " + k + " has an unpaired _: " + v);
                }
            }
        }
    }
}
