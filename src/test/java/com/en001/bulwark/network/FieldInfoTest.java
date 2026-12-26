package com.en001.bulwark.network;

import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.SectorModel;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldInfoTest {
    private static final Path LANG = Path.of("tools/lang/ux.json");

    @Test
    void hitLinesAreNewestFirstAgedAndCapped() {
        List<CoreAssembly.LogEntry> log = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            log.add(new CoreAssembly.LogEntry(1000 - i * 20L, i % 2 == 0 ? "create_bulwark:kinetic" : "gate", i, i % 2 == 1));
        }
        List<FieldInfoPayloads.HitLine> lines = FieldInfoPayloads.lines(log, 1000);
        assertEquals(FieldInfoPayloads.MAX_HITS, lines.size(), "capped");
        assertEquals(0, lines.get(0).ageTicks(), "the newest hit is the first");
        assertEquals(20, lines.get(1).ageTicks());
        assertEquals("gate", lines.get(1).type());
        assertTrue(lines.get(1).leaked());
        assertEquals(0, FieldInfoPayloads.lines(List.of(new CoreAssembly.LogEntry(5000, "x", 1, false)), 10).get(0).ageTicks());
        assertTrue(FieldInfoPayloads.lines(List.of(), 0).isEmpty());
    }

    @Test
    void everyLoggedEventHasANameInBothLanguages() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/en001/bulwark/core/CoreAssembly.java"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("record\\((?:now|level\\.getGameTime\\(\\)), \"([a-z_]+)\"").matcher(src);
        JsonObject lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject en = lang.getAsJsonObject("en_us"), es = lang.getAsJsonObject("es_es");
        int found = 0;
        while (m.find()) {
            String key = "create_bulwark.hitlog." + m.group(1);
            assertTrue(en.has(key), "en_us lacks " + key);
            assertTrue(es.has(key) && !es.get(key).getAsString().isBlank(), "es_es lacks " + key);
            found++;
        }
        assertTrue(found >= 8, "the field's logged events were found in the code (" + found + ")");
    }

    @Test
    void noPlayerTextSendsThePlayerToCommandsOrFiles() throws Exception {
        List<Path> files = new ArrayList<>();
        files.add(Path.of("src/main/resources/assets/create_bulwark/lang/en_us.json"));
        files.add(Path.of("src/main/resources/assets/create_bulwark/lang/es_es.json"));
        for (String l : new String[]{"en_us", "es_es"}) {
            try (var s = Files.list(Path.of("src/main/resources/assets/create_bulwark/patchouli_books/field_manual", l, "entries"))) {
                s.forEach(files::add);
            }
        }
        Pattern bad = Pattern.compile("(?i)(/bulwark|\\bjson\\b|datapack|serverconfig|\\.toml|requireFe|<ns>)");
        for (Path f : files) {
            String text = Files.readString(f, StandardCharsets.UTF_8);
            Matcher m = bad.matcher(text);
            if (m.find()) {
                throw new AssertionError(f + " mentions '" + m.group() + "' to the player");
            }
        }
        assertTrue(files.size() > 20, "the manual pages were found");
    }

    @Test
    void everySideHasATooltipAndTheTextsSayNoCommands() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        for (String l : new String[]{"en_us", "es_es"}) {
            JsonObject o = lang.getAsJsonObject(l);
            for (String id : SectorModel.IDS) {
                assertTrue(o.has("create_bulwark.sides.side." + id + "_tip"), l + " lacks the " + id + " tooltip");
            }
            for (String k : o.keySet()) {
                String v = o.get(k).getAsString().toLowerCase(java.util.Locale.ROOT);
                assertFalse(v.contains("/bulwark") || v.contains("json") || v.contains("comando") || v.contains("command"),
                        l + " " + k + " sends the player to a command or a file: " + v);
            }
        }
    }
}
