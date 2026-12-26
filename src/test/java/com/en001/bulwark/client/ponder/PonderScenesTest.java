package com.en001.bulwark.client.ponder;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PonderScenesTest {
    private static final Path SCENES = Path.of("src/main/java/com/en001/bulwark/client/ponder/BulwarkScenes.java");
    private static final Path LANG = Path.of("tools/lang/ponder.json");
    private static final Path STRUCTURES = Path.of("src/main/resources/assets/create_bulwark/ponder");

    private static Map<String, List<String>> sceneTexts() throws Exception {
        String src = Files.readString(SCENES, StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("start\\(scene, \"([a-z_]+)\", \"([^\"]+)\"\\)").matcher(src);
        List<int[]> spans = new ArrayList<>();
        List<String[]> heads = new ArrayList<>();
        while (m.find()) {
            spans.add(new int[]{m.end()});
            heads.add(new String[]{m.group(1), m.group(2)});
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (int i = 0; i < heads.size(); i++) {
            int end = i + 1 < spans.size() ? src.lastIndexOf("start(scene", spans.get(i + 1)[0]) : src.length();
            String body = src.substring(spans.get(i)[0], end);
            List<String> lines = new ArrayList<>();
            lines.add(heads.get(i)[1]);
            Matcher t = Pattern.compile("say\\(scene, [0-9]+, \"([^\"]*)\"").matcher(body);
            while (t.find()) {
                lines.add(t.group(1));
            }
            out.put(heads.get(i)[0], lines);
        }
        return out;
    }

    @Test
    void everyTextHasEnglishAndSpanish() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject en = lang.getAsJsonObject("en_us"), es = lang.getAsJsonObject("es_es");
        Map<String, List<String>> scenes = sceneTexts();
        assertEquals(26, scenes.size(), "scenes found in the code");
        int keys = 2;
        for (Map.Entry<String, List<String>> s : scenes.entrySet()) {
            List<String> lines = s.getValue();
            for (int i = 0; i < lines.size(); i++) {
                String key = "create_bulwark.ponder." + s.getKey() + (i == 0 ? ".header" : ".text_" + i);
                assertTrue(en.has(key), "en_us lacks " + key);
                assertEquals(lines.get(i), en.get(key).getAsString(), "en_us differs from the code: " + key);
                assertTrue(es.has(key) && !es.get(key).getAsString().isBlank(), "es_es lacks " + key);
                keys++;
            }
        }
        assertTrue(en.has("create_bulwark.ponder.tag.shields") && es.has("create_bulwark.ponder.tag.shields.description"));
        assertEquals(keys, en.size(), "no stray English keys");
        assertEquals(en.keySet(), es.keySet(), "same keys in both languages");
    }

    private static final Map<String, Map<String, String>> EXPECT = Map.ofEntries(Map.entry(
            "assembly", Map.of("1,1,2", "create_bulwark:small_shield_generator", "2,1,2", "create_bulwark:field_bus",
                    "3,1,1", "create_bulwark:integrity_matrix", "3,1,3", "create_bulwark:regenerator_coil")),
            Map.entry("field_dynamo", Map.of("1,1,1", "create_bulwark:small_shield_generator", "2,1,2", "create_bulwark:field_dynamo",
                    "4,1,2", "create:shaft")),
            Map.entry("shape_lens", Map.of("3,1,2", "create_bulwark:shape_lens")),
            Map.entry("architect_table", Map.of("3,1,2", "create_bulwark:field_architect_table")),
            Map.entry("impact_sensor", Map.of("3,1,2", "create_bulwark:field_impact_sensor", "4,1,2", "minecraft:redstone_lamp")),
            Map.entry("field_link", Map.of("3,1,2", "create_bulwark:field_link")),
            Map.entry("signal_interface", Map.of("3,1,2", "create_bulwark:signal_interface", "3,2,2", "minecraft:lever")),
            Map.entry("threat_relay", Map.of("3,1,2", "create_bulwark:threat_relay")),
            Map.entry("emergency_rack", Map.of("1,1,2", "create_bulwark:small_shield_generator", "3,1,2", "create_bulwark:emergency_rack")),
            Map.entry("mooring_coupler", Map.of("1,1,2", "create_bulwark:mooring_coupler", "3,1,2", "create_bulwark:mooring_coupler",
                    "4,1,1", "create_bulwark:hull_shield_generator", "4,1,2", "create_bulwark:field_bus")),
            Map.entry("ward_plate", Map.of("3,1,1", "create_bulwark:ward_plate", "3,1,2", "create_bulwark:field_bus")),
            Map.entry("service_meter", Map.of("1,1,2", "create_bulwark:small_shield_generator", "2,1,2", "create_bulwark:service_meter",
                    "2,2,2", "minecraft:stone_button", "3,1,2", "minecraft:redstone_lamp")),
            Map.entry("energy_port", Map.of("3,1,2", "create_bulwark:field_energy_port")),
            Map.entry("lightning_collector", Map.of("3,1,2", "create_bulwark:lightning_collector", "3,2,2", "minecraft:lightning_rod",
                    "3,1,1", "create_bulwark:flywheel_capacitor")),
            Map.entry("overcharge_coil", Map.of("3,1,2", "create_bulwark:overcharge_coil")),
            Map.entry("sector_distributor", Map.of("3,1,2", "create_bulwark:sector_distributor", "4,1,2", "minecraft:lever")),
            Map.entry("field_analyzer", Map.of("3,1,2", "create_bulwark:field_analyzer")),
            Map.entry("modules", Map.of("2,1,1", "create_bulwark:flywheel_capacitor", "2,1,3", "create_bulwark:radiator_fins",
                    "3,1,1", "create_bulwark:pattern_projector", "3,1,3", "create_bulwark:frequency_modulator")),
            Map.entry("small_shield_generator", Map.of("2,1,2", "create_bulwark:small_shield_generator",
                    "3,1,2", "minecraft:lever")),
            Map.entry("medium_shield_generator", Map.of("2,1,2", "create_bulwark:medium_shield_generator",
                    "2,2,2", "create_bulwark:shield_generator_part", "3,2,2", "minecraft:lever")),
            Map.entry("big_shield_generator", Map.of("2,1,2", "create_bulwark:big_shield_generator",
                    "1,1,1", "create_bulwark:shield_generator_part", "3,2,3", "create_bulwark:shield_generator_part",
                    "4,1,2", "minecraft:lever")),
            Map.entry("large_shield_generator", Map.of("2,2,2", "create_bulwark:large_shield_generator",
                    "1,1,1", "create_bulwark:shield_generator_part", "3,3,3", "create_bulwark:shield_generator_part",
                    "4,1,2", "minecraft:lever")),
            Map.entry("gigantic_shield_generator", Map.of("2,2,2", "create_bulwark:gigantic_shield_generator",
                    "0,1,0", "create_bulwark:shield_generator_part", "4,3,4", "create_bulwark:shield_generator_part",
                    "2,4,4", "minecraft:lever")),
            Map.entry("hull_shield_generator", Map.of("3,1,2", "create_bulwark:hull_shield_generator",
                    "3,2,1", "create_bulwark:integrity_matrix")),
            Map.entry("field_anchor", Map.of("1,1,3", "create_bulwark:small_shield_generator", "3,1,1", "create_bulwark:field_anchor")),
            Map.entry("field_reactor", Map.of("2,2,1", "create_bulwark:field_reactor_console", "2,3,2", "create_bulwark:reactor_rod_drive",
                    "1,3,0", "create_bulwark:reactor_fuel_injector", "3,1,0", "create_bulwark:reactor_field_coupling",
                    "0,2,2", "create_bulwark:reactor_circulator", "0,2,0", "create:shaft")));

    @Test
    void structuresLoadAndHoldTheSceneBlocks() throws Exception {
        for (String id : sceneTexts().keySet()) {
            Path file = STRUCTURES.resolve(id + ".nbt");
            assertTrue(Files.exists(file), "missing structure " + file);
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            ListTag size = root.getList("size", Tag.TAG_INT);
            assertEquals(5, size.getInt(0), id);
            assertEquals(5, size.getInt(2), id);
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
            assertFalse(blocks.isEmpty(), id);
            Map<String, String> at = new LinkedHashMap<>();
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag b = blocks.getCompound(i);
                ListTag pos = b.getList("pos", Tag.TAG_INT);
                int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2);
                assertTrue(x >= 0 && x < 5 && y >= 0 && y < size.getInt(1) && z >= 0 && z < 5, id + " block outside the structure");
                String name = palette.getCompound(b.getInt("state")).getString("Name");
                at.put(x + "," + y + "," + z, name);
                if (name.startsWith("create_bulwark:")) {
                    assertTrue(Files.exists(Path.of("src/main/resources/assets/create_bulwark/blockstates/"
                            + name.substring("create_bulwark:".length()) + ".json")), id + ": unknown block " + name);
                }
            }
            for (int x = 0; x < 5; x++) {
                for (int z = 0; z < 5; z++) {
                    assertTrue(at.containsKey(x + ",0," + z), id + ": floor hole at " + x + "," + z);
                }
            }
            for (Map.Entry<String, String> e : EXPECT.get(id).entrySet()) {
                assertEquals(e.getValue(), at.get(e.getKey()), id + " at " + e.getKey());
            }
        }
    }

    @Test
    void multiBlockScenesMatchTheGamesPlacement() throws Exception {
        Map<String, com.en001.bulwark.core.GeneratorClass> classes = Map.of(
                "medium_shield_generator", com.en001.bulwark.core.GeneratorClass.MEDIUM,
                "big_shield_generator", com.en001.bulwark.core.GeneratorClass.BIG,
                "large_shield_generator", com.en001.bulwark.core.GeneratorClass.LARGE,
                "gigantic_shield_generator", com.en001.bulwark.core.GeneratorClass.GIGANTIC);
        for (Map.Entry<String, com.en001.bulwark.core.GeneratorClass> e : classes.entrySet()) {
            CompoundTag root = NbtIo.readCompressed(STRUCTURES.resolve(e.getKey() + ".nbt"), NbtAccounter.unlimitedHeap());
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
            Map<String, CompoundTag> at = new LinkedHashMap<>();
            int[] main = null;
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag b = blocks.getCompound(i);
                ListTag pos = b.getList("pos", Tag.TAG_INT);
                CompoundTag state = palette.getCompound(b.getInt("state"));
                at.put(pos.getInt(0) + "," + pos.getInt(1) + "," + pos.getInt(2), state);
                if (state.getString("Name").equals("create_bulwark:" + e.getKey())) {
                    main = new int[]{pos.getInt(0), pos.getInt(1), pos.getInt(2)};
                }
            }
            assertTrue(main != null, e.getKey() + ": no main block");
            int wings = 0;
            for (net.minecraft.core.BlockPos off : e.getValue().footprint().parts()) {
                String key = (main[0] + off.getX()) + "," + (main[1] + off.getY()) + "," + (main[2] + off.getZ());
                CompoundTag state = at.get(key);
                assertTrue(state != null && state.getString("Name").equals("create_bulwark:shield_generator_part"),
                        e.getKey() + ": no part at " + key);
                CompoundTag props = state.getCompound("Properties");
                assertEquals(com.en001.bulwark.core.GeneratorClass.Footprint.stepToMain(off.getX(), off.getY(), off.getZ())
                        .getSerializedName(), props.getString("facing"), e.getKey() + " step at " + key);
                if (!props.getString("wing").equals("0")) {
                    wings++;
                }
            }
            assertEquals(e.getValue() == com.en001.bulwark.core.GeneratorClass.GIGANTIC ? 4 : 0, wings, e.getKey() + " wings");
        }
    }

    @Test
    void busConnectsToItsNeighboursButNotTheFieldLink() throws Exception {
        CompoundTag root = NbtIo.readCompressed(STRUCTURES.resolve("field_link.nbt"), NbtAccounter.unlimitedHeap());
        ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag p = palette.getCompound(i);
            if (p.getString("Name").equals("create_bulwark:field_bus")) {
                CompoundTag props = p.getCompound("Properties");
                assertEquals("true", props.getString("west"), "bus → Shield Generator");
                assertEquals("false", props.getString("east"), "bus ↛ Field Link (not a module block)");
                assertEquals("false", props.getString("up"));
                return;
            }
        }
        throw new AssertionError("no field_bus in field_link.nbt");
    }
}
