package com.en001.bulwark.shape;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtectionPerksTest {
    private static final Path DATA = Path.of("src/main/resources/data/create_bulwark");
    private static final Path LANG = Path.of("src/main/resources/assets/create_bulwark/lang");

    @BeforeEach
    void load() throws IOException {
        JsonObject all = new JsonObject();
        try (Stream<Path> s = Files.list(DATA.resolve("bulwark/shield_type"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String id = "create_bulwark:" + p.getFileName().toString().replace(".json", "");
                all.add(id, JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)));
            }
        }
        ShieldTypes.acceptSync(all.toString());
    }

    @AfterEach
    void unload() {
        ShieldTypes.acceptSync("{}");
    }

    @Test
    void theKeptTypesCarryTheirPerks() {
        ShieldTypeDef dome = ShieldTypes.get("create_bulwark:dome");
        ShieldTypeDef.Perk rim = dome.perk("create_bulwark:rim_bracing");
        assertNotNull(rim);
        assertEquals(0.8, rim.zoneFor(ShapeSpec.Zone.RIM));
        assertEquals(1.0, rim.zoneFor(ShapeSpec.Zone.BODY));
        assertEquals(1.0, rim.zoneFor(null));
        assertEquals(1.0, rim.resistFor("create_bulwark:explosive"));
        ShieldTypeDef.Perk skirt = dome.perk("create_bulwark:blast_skirt");
        assertEquals(0.7, skirt.resistFor("create_bulwark:explosive"));
        assertEquals(1.1, skirt.resistFor("create_bulwark:kinetic"));

        ShieldTypeDef bubble = ShieldTypes.get("create_bulwark:bubble");
        assertNotNull(bubble.perk(ShieldTypeDef.REBOUND));
        assertEquals(0.6, bubble.perk("create_bulwark:thermal_lining").resistFor("create_bulwark:thermal"));
        assertNull(bubble.perk("create_bulwark:rim_bracing"), "a card only works on its own type");

        ShieldTypeDef hull = ShieldTypes.get("create_bulwark:hull_skin");
        assertEquals(0.7, hull.perk("create_bulwark:blast_baffles").resistFor("create_bulwark:explosive"));
        assertEquals(0.7, hull.perk("create_bulwark:ram_plating").resistFor("create_bulwark:impact"));
        assertEquals(1.2, hull.perk("create_bulwark:ram_plating").resistFor("create_bulwark:thermal"));

        for (ShieldTypeDef t : List.of(dome, bubble, hull)) {
            assertEquals(5, t.perks().stream().map(ShieldTypeDef.Perk::ability).distinct().count(), t.id() + " offers five different abilities");
            for (ShieldTypeDef.Perk p : t.perks()) {
                assertTrue(p.cost() > 0, p.id() + " is paid in Pulse");
                assertTrue(p.ability() != PerkAbility.NONE, p.id() + " does something, not only a number");
                assertTrue(p.resist().values().stream().anyMatch(v -> v > 1.0) || !p.zones().isEmpty()
                                || p.param("first", 1) > 1 || p.param("still", 1) > 1 || p.param("moving", 1) < 1,
                        p.id() + " has a price beside its Pulse cost, or is the plain rim fix");
            }
        }
    }

    @Test
    void everyPerkHasACardRecipeAndTextAndIsInTheTab() throws IOException {
        Set<String> inData = new TreeSet<>();
        for (ShieldTypeDef t : ShieldTypes.all()) {
            t.perks().forEach(p -> inData.add(p.id()));
        }
        assertEquals(inData, new TreeSet<>(ShieldTypeDef.BUILT_IN_PERKS), "creative tab list = data pack perks");
        JsonObject en = JsonParser.parseString(Files.readString(LANG.resolve("en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject es = JsonParser.parseString(Files.readString(LANG.resolve("es_es.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        for (String id : inData) {
            String path = id.substring(id.indexOf(':') + 1);
            Path recipe = DATA.resolve("recipe/perk_card_" + path + ".json");
            if (!Files.exists(recipe)) {
                missing.add(recipe.toString());
            } else {
                JsonObject r = JsonParser.parseString(Files.readString(recipe, StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals(id, r.getAsJsonObject("result").getAsJsonObject("components").get("create_bulwark:shield_perk").getAsString());
            }
            for (String key : List.of("perk.create_bulwark." + path, "perk.create_bulwark." + path + ".desc")) {
                if (!en.has(key)) missing.add("en_us " + key);
                if (!es.has(key)) missing.add("es_es " + key);
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void protectionCostsPulseInProportion() {
        ShieldTypeDef.Perk p = new ShieldTypeDef.Perk("x:p", 1.5, java.util.Map.of());
        assertEquals(45.0, p.pulseFor(100, 0.7), 1e-9, "cost x damage x share saved");
        assertEquals(0.0, p.pulseFor(100, 1.1), "a weakness is never paid for");
        assertEquals(0.0, p.pulseFor(0, 0.7));
        assertEquals(0.7, ShieldTypeDef.Perk.paidMultiplier(0.7, 45, 45), 1e-9);
        assertEquals(0.85, ShieldTypeDef.Perk.paidMultiplier(0.7, 45, 22.5), 1e-9, "half paid, half the protection");
        assertEquals(1.0, ShieldTypeDef.Perk.paidMultiplier(0.7, 45, 0), 1e-9, "no Pulse: no protection, never worse");
        assertEquals(0.7, ShieldTypeDef.Perk.paidMultiplier(0.7, 45, 90), 1e-9, "overpaying buys nothing extra");
        assertEquals(1.1, ShieldTypeDef.Perk.paidMultiplier(1.1, 0, 0), 1e-9, "a weakness always applies");
    }

    @Test
    void zoneMultipliersAreCheckedWhenLoaded() {
        JsonObject ok = JsonParser.parseString("{\"shape\":{\"ground\":\"dome\"},\"perks\":[{\"id\":\"x:r\",\"cost\":2,"
                + "\"zone_multiplier\":{\"rim\":0.5,\"cap_end\":1.5}}]}").getAsJsonObject();
        ShieldTypeDef.Perk r = ShieldTypeDef.parse("x:t", ok).perk("x:r");
        assertEquals(0.5, r.zoneFor(ShapeSpec.Zone.RIM));
        assertEquals(1.5, r.zoneFor(ShapeSpec.Zone.CAP_END));
        assertEquals(2.0, r.cost());
        assertThrows(IllegalArgumentException.class, () -> ShieldTypeDef.parse("x:t", JsonParser.parseString(
                "{\"shape\":{\"ground\":\"dome\"},\"perks\":[{\"id\":\"x:r\",\"zone_multiplier\":{\"rim\":11}}]}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> ShieldTypeDef.parse("x:t", JsonParser.parseString(
                "{\"shape\":{\"ground\":\"dome\"},\"perks\":[{\"id\":\"x:r\",\"zone_multiplier\":{\"nose\":0.5}}]}").getAsJsonObject()));
    }
}
