package com.en001.bulwark.shape;

import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.GeneratorClass;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShieldTypesEnabledTest {
    private static final Path DIR = Path.of("src/main/resources/data/create_bulwark/bulwark/shield_type");

    @BeforeEach
    void load() throws IOException {
        JsonObject all = new JsonObject();
        try (Stream<Path> s = Files.list(DIR)) {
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
    void onlyTheThreeKeptTypesAreOffered() {
        assertEquals(List.of("create_bulwark:dome", "create_bulwark:bubble", "create_bulwark:hull_skin"),
                ShieldTypes.all().stream().map(ShieldTypeDef::id).toList());
        assertEquals(13, ShieldTypes.everything().size(), "nothing deleted");
        assertEquals("create_bulwark:bubble", ShieldTypes.next("create_bulwark:dome", 1), "wrench cycling skips disabled");
        assertEquals("create_bulwark:dome", ShieldTypes.next("create_bulwark:hull_skin", 1));
    }

    @Test
    void theLocationDeterminesShapeAvailabilityForAllSixClasses() {
        for (GeneratorClass cls : GeneratorClass.values()) {
            CoreAssembly field = new CoreAssembly();
            field.bindClass(cls);
            ShapeServer shape = field.shape();
            shape.configure("", Direction.SOUTH);
            assertEquals("create_bulwark:dome", shape.effectiveTypeId());
            for (ShieldTypeDef type : ShieldTypes.all()) {
                shape.configure(type.id(), Direction.SOUTH);
                boolean skin = type.id().equals("create_bulwark:hull_skin");
                assertEquals(skin, shape.inactiveHere(), cls + " " + type.id());
                assertEquals(skin, shape.def() == null);
                assertNotNull(type.kind(true), type.id());
            }
        }
        assertEquals(ShapeKind.HULL, ShieldTypes.get(ShapeServer.DEFAULT_SHIP_TYPE).kind(true));
    }

    @Test
    void onlyPlayableTypesHaveACardRecipeOrATabCard() throws IOException {
        assertEquals(ShieldTypeDef.PLAYABLE, ShieldTypes.all().stream().map(ShieldTypeDef::id).toList(),
                "the creative tab list matches the switched-on data");
        List<String> carded = new java.util.ArrayList<>();
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/data/create_bulwark/recipe"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject result = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject()
                        .getAsJsonObject("result");
                if (result != null && result.has("components")
                        && result.getAsJsonObject("components").has("create_bulwark:shield_type")) {
                    carded.add(result.getAsJsonObject("components").get("create_bulwark:shield_type").getAsString());
                }
            }
        }
        assertEquals(ShieldTypeDef.PLAYABLE.stream().sorted().toList(), carded.stream().sorted().toList(),
                "one card recipe for each playable type and none for a switched-off one");
    }

    @Test
    void aDisabledTypeWorksAsItsFallbackAndKeepsItsData() {
        for (ShieldTypeDef d : ShieldTypes.everything()) {
            if (d.enabled()) {
                assertEquals(d, ShieldTypes.get(d.id()));
                continue;
            }
            assertTrue(ShieldTypes.disabled(d.id()));
            ShieldTypeDef works = ShieldTypes.get(d.id());
            assertNotNull(works);
            assertTrue(works.enabled(), d.id() + " falls back to an enabled type");
            assertEquals(d.fallback(), works.id());
            assertEquals(d, ShieldTypes.raw(d.id()), "the disabled type's own numbers are kept");
        }
        assertEquals("create_bulwark:dome", ShieldTypes.get("create_bulwark:lance").id());
        assertEquals("create_bulwark:bubble", ShieldTypes.get("create_bulwark:mirror_shell").id());
        assertFalse(ShieldTypes.disabled("create_bulwark:dome"));
        assertFalse(ShieldTypes.disabled(""), "no type is not a disabled type");
    }

    @Test
    void onlyAnEquippedCompatibleCardEnablesReboundAndItsWeaknesses() {
        ShapeServer shape = new ShapeServer();
        shape.configure("create_bulwark:bubble", Direction.SOUTH);
        assertFalse(shape.reflects());
        assertEquals(1.0, shape.resistFor("create_bulwark:thermal"));
        assertEquals(1.0, shape.resistFor("create_bulwark:energy"));

        shape.setPerk(ShieldTypeDef.REBOUND);
        assertTrue(shape.reflects());
        assertEquals(1.5, shape.resistFor("create_bulwark:thermal"));
        assertEquals(1.3, shape.resistFor("create_bulwark:energy"));
        assertEquals(1.0, shape.resistFor("create_bulwark:kinetic"));

        shape.configure("create_bulwark:dome", Direction.SOUTH, 1, ShieldTypeDef.REBOUND);
        assertFalse(shape.reflects());
        assertEquals(ShieldTypes.get("create_bulwark:dome").resistFor("create_bulwark:thermal"),
                shape.resistFor("create_bulwark:thermal"));

        shape.configure("create_bulwark:mirror_shell", Direction.SOUTH, 1, ShieldTypeDef.REBOUND);
        assertTrue(shape.reflects(), "an old Mirror Shell card still falls back to Bubble");
        shape.setPerk("");
        assertFalse(shape.reflects());
        assertEquals(1.0, shape.resistFor("create_bulwark:thermal"));
    }

    @Test
    void perkMultipliersApplyOnlyForTheSelectedCardAndTheOldKeyStillWorks() {
        JsonObject o = JsonParser.parseString("{\"shape\":{\"ground\":\"sphere\"},\"resist\":{\"x:a\":2.0},"
                + "\"perks\":[{\"id\":\"create_bulwark:rebound\",\"cost\":0.5,\"resist\":{\"x:a\":1.5,\"x:b\":0.5}},"
                + "{\"id\":\"addon:other\",\"resist\":{\"x:a\":4}}]}").getAsJsonObject();
        JsonObject types = new JsonObject();
        types.add("addon:t", o);
        types.add("addon:old", JsonParser.parseString("{\"shape\":{\"ground\":\"sphere\"},\"reflect\":{\"cost\":1.0}}"));
        ShieldTypes.acceptSync(types.toString());

        ShapeServer shape = new ShapeServer();
        shape.configure("addon:t", Direction.SOUTH, 1.0, ShieldTypeDef.REBOUND);
        assertEquals(3.0, shape.resistFor("x:a"));
        assertEquals(0.5, shape.resistFor("x:b"));
        assertTrue(shape.reflects());
        shape.setPerk("addon:other");
        assertEquals(8.0, shape.resistFor("x:a"));
        assertEquals(1.0, shape.resistFor("x:b"));
        assertFalse(shape.reflects());

        shape.configure("addon:old", Direction.SOUTH);
        assertFalse(shape.reflects());
        shape.setPerk(ShieldTypeDef.REBOUND);
        assertTrue(shape.reflects(), "the old reflect key makes Rebound available for a card");
    }

    @Test
    void typesWithoutTheFlagStayEnabled() {
        JsonObject o = JsonParser.parseString("{\"shape\":{\"ground\":\"dome\"}}").getAsJsonObject();
        ShieldTypeDef d = ShieldTypeDef.parse("addon:custom", o);
        assertTrue(d.enabled(), "an add-on type with no 'enabled' key is on");
        assertEquals("", d.fallback());
    }
}
