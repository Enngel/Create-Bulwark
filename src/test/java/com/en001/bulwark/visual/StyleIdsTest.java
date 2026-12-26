package com.en001.bulwark.visual;

import com.en001.bulwark.core.io.FieldIo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyleIdsTest {
    private static final Path LOOKS = Path.of("src/main/resources/assets/create_bulwark/create_bulwark");

    @Test
    void everyRemovedLookMapsToAKeptOne() {
        assertEquals(12, StyleIds.ALIASES.size());
        for (var e : StyleIds.ALIASES.entrySet()) {
            assertFalse(StyleIds.BUILT_IN.contains(e.getKey()), e.getKey() + " is still built in");
            assertTrue(StyleIds.BUILT_IN.contains(e.getValue()), e.getKey() + " -> " + e.getValue() + " is not a kept look");
            assertEquals(e.getValue(), StyleIds.canonical(e.getKey()));
            assertEquals(e.getValue(), StyleIds.canonical(e.getKey().substring(StyleIds.NS.length() + 1)), "bare id " + e.getKey());
        }
        assertTrue(StyleIds.BUILT_IN.contains(StyleIds.FALLBACK));
    }

    @Test
    void keptAndForeignIdsPassThrough() {
        for (String id : StyleIds.BUILT_IN) {
            assertEquals(id, StyleIds.canonical(id));
        }
        assertEquals("mypack:emerald_grid", StyleIds.canonical("mypack:emerald_grid"), "resource-pack looks are untouched");
        assertEquals("", StyleIds.canonical(""));
        assertNull(StyleIds.canonical(null));
    }

    @Test
    void bundledLookFilesMatchTheRoster() throws IOException {
        Set<String> expected = StyleIds.BUILT_IN.stream().map(id -> id.substring(StyleIds.NS.length() + 1))
                .collect(Collectors.toCollection(TreeSet::new));
        for (String kind : new String[]{"style", "pattern", "animation", "reaction"}) {
            assertEquals(expected, names(LOOKS.resolve(kind)), kind + " files");
        }
        Set<String> sets = names(LOOKS.resolve("sound_set"));
        sets.remove("default");
        assertEquals(expected, sets, "sound sets");
    }

    @Test
    void fieldLinkStylePresetsFollowTheRosterAndClampOldSignals() {
        assertNull(FieldIo.preset(StyleIds.BUILT_IN, 0), "0 = the projector's style");
        for (int i = 1; i <= StyleIds.BUILT_IN.size(); i++) {
            assertEquals(StyleIds.BUILT_IN.get(i - 1), FieldIo.preset(StyleIds.BUILT_IN, i));
        }
        assertEquals(StyleIds.BUILT_IN.getLast(), FieldIo.preset(StyleIds.BUILT_IN, 15));
    }

    private static Set<String> names(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).collect(Collectors.toCollection(TreeSet::new));
        }
    }
}
