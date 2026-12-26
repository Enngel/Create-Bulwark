package com.en001.bulwark.client.sound;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundSetsDataTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/create_bulwark");
    private static final Path SETS = ASSETS.resolve("create_bulwark/sound_set");
    private static final Path STYLES = ASSETS.resolve("create_bulwark/style");
    private static final String NS = SoundSetKeys.NAMESPACE + ":";

    @Test
    void everySoundSetUsesKnownKeysAndExistingEvents() throws IOException {
        Set<String> events = soundsJson().keySet();
        int files = 0;
        for (Path f : jsonFiles(SETS)) {
            Map<?, ?> root = assertInstanceOf(Map.class, Json.parse(Files.readString(f, StandardCharsets.UTF_8)), f.toString());
            Map<?, ?> sounds = assertInstanceOf(Map.class, root.get("sounds"), f + ": \"sounds\" object");
            for (Map.Entry<?, ?> e : sounds.entrySet()) {
                String key = (String) e.getKey();
                assertTrue(SoundSetKeys.index(key) >= 0, f.getFileName() + ": unknown key " + key);
                String id = assertInstanceOf(String.class, e.getValue(), f.getFileName() + "." + key);
                assertTrue(SoundSetKeys.validId(id), f.getFileName() + "." + key + ": not namespace:path: " + id);
                if (id.startsWith(NS)) {
                    assertTrue(events.contains(id.substring(NS.length())), f.getFileName() + "." + key + ": no sound event " + id);
                }
            }
            files++;
        }
        assertTrue(files >= 1 + com.en001.bulwark.visual.StyleIds.BUILT_IN.size(), "expected default + one set per built-in style, found " + files);
    }

    @Test
    void defaultSetIsCompleteAndEveryBuiltInStyleHasASet() throws IOException {
        Map<?, ?> def = (Map<?, ?>) ((Map<?, ?>) Json.parse(Files.readString(SETS.resolve("default.json")))).get("sounds");
        assertEquals(new TreeSet<>(SoundSetKeys.KEYS), new TreeSet<>(def.keySet()), "default.json must name every key");
        for (Path style : jsonFiles(STYLES)) {
            assertTrue(Files.exists(SETS.resolve(style.getFileName())), "no sound set for built-in style " + style.getFileName());
        }
    }

    @Test
    void everyKeyHasItsBuiltInFallbackEvent() throws IOException {
        Set<String> events = soundsJson().keySet();
        for (String key : SoundSetKeys.KEYS) {
            assertTrue(events.contains(SoundSetKeys.builtIn(key).substring(NS.length())), "no built-in event for key " + key);
        }
    }

    @Test
    void everySoundFileExists() throws IOException {
        int n = 0;
        for (Map.Entry<String, Object> e : soundsJson().entrySet()) {
            Map<?, ?> ev = (Map<?, ?>) e.getValue();
            assertEquals(!e.getKey().startsWith("field.body_"), ev.get("subtitle") instanceof String, e.getKey() + ": subtitle");
            for (Object s : (List<?>) ev.get("sounds")) {
                String name = s instanceof Map<?, ?> m ? (String) m.get("name") : (String) s;
                assertTrue(name.startsWith(NS), e.getKey() + ": " + name);
                Path ogg = ASSETS.resolve("sounds").resolve(name.substring(NS.length()) + ".ogg");
                assertTrue(Files.isRegularFile(ogg) && Files.size(ogg) > 0, "missing " + ogg);
                n++;
            }
        }
        assertTrue(n > 80, "expected the full sound list, found " + n + " files");
    }

    @Test
    void javaRegistryAndPythonTableAgreeWithSoundsJson() throws IOException {
        Set<String> events = new TreeSet<>(soundsJson().keySet());
        String java = Files.readString(Path.of("src/main/java/com/en001/bulwark/registry/BulwarkSounds.java"));
        Set<String> registered = new TreeSet<>();
        Matcher m = Pattern.compile("\"((?:field|module|perk|emergency|mooring|machine)\\.[a-z0-9_]+)\"").matcher(java);
        while (m.find()) {
            registered.add(m.group(1));
        }
        assertEquals(events, registered, "BulwarkSounds.java must register exactly the events of sounds.json");

        String py = Files.readString(Path.of("tools/sound_table.py"));
        int at = py.indexOf("\nKEYS = [");
        String block = py.substring(at, py.indexOf(']', at));
        List<String> pyKeys = new ArrayList<>();
        Matcher q = Pattern.compile("\"([a-z_]+)\"").matcher(block);
        while (q.find()) {
            pyKeys.add(q.group(1));
        }
        assertEquals(SoundSetKeys.KEYS, pyKeys, "SoundSetKeys.KEYS must mirror KEYS in tools/sound_table.py");
    }

    @Test
    void everySubtitleIsWrittenInBothLanguages() throws IOException {
        for (String lang : List.of("en_us", "es_es")) {
            Map<?, ?> texts = (Map<?, ?>) Json.parse(Files.readString(ASSETS.resolve("lang/" + lang + ".json"), StandardCharsets.UTF_8));
            for (Map.Entry<String, Object> e : soundsJson().entrySet()) {
                Object key = ((Map<?, ?>) e.getValue()).get("subtitle");
                assertTrue(key == null || texts.get(key) instanceof String t && !t.isBlank(), lang + ": no text for " + key);
            }
        }
    }

    @Test
    void everyPerkAndShapeHasItsSound() throws IOException {
        Set<String> events = soundsJson().keySet();
        for (com.en001.bulwark.shape.PerkAbility a : com.en001.bulwark.shape.PerkAbility.values()) {
            if (a != com.en001.bulwark.shape.PerkAbility.NONE && a != com.en001.bulwark.shape.PerkAbility.REBOUND) {
                assertTrue(events.contains("perk." + a.id()), "no sound for perk ability " + a.id());
            }
        }
        for (ShapeVoice v : ShapeVoice.values()) {
            assertTrue(events.contains(v.hum().substring(NS.length())), v + " hum");
            assertTrue(events.contains(v.body().substring(NS.length())), v + " body");
        }
        assertEquals(ShapeVoice.HULL, ShapeVoice.of(com.en001.bulwark.shape.ShapeKind.HULL.ordinal()));
        assertEquals(ShapeVoice.BUBBLE, ShapeVoice.of(com.en001.bulwark.shape.ShapeKind.SPHERE.ordinal()));
        assertEquals(ShapeVoice.HULL, ShapeVoice.of(com.en001.bulwark.network.CoreStatusPayload.NO_SHAPE), "how a hull arrives on the client");
        assertEquals(ShapeVoice.DOME, ShapeVoice.of(com.en001.bulwark.shape.ShapeKind.DOME.ordinal()));
        assertEquals(0f, ShapeVoice.bodyVolume("create_bulwark:energy", 0.1, 100));
        assertEquals(0f, ShapeVoice.bodyVolume("create_bulwark:kinetic", 0.1, 3), "a burst answers once");
        assertTrue(ShapeVoice.bodyVolume("create_bulwark:explosive", 0.05, 100) > ShapeVoice.bodyVolume("create_bulwark:kinetic", 0.01, 100));
    }

    @Test
    void fallbackChain() {
        Map<String, String> style = Map.of("impact_light", "create_bulwark:field.impact_light_glass", "rain", "mypack:missing");
        Map<String, String> def = Map.of("impact_light", "create_bulwark:field.impact_light", "rain", "create_bulwark:field.rain",
                "impact_heavy", "create_bulwark:field.hit_heavy");
        java.util.function.Predicate<String> known = id -> !id.startsWith("mypack:");
        assertEquals("create_bulwark:field.impact_light_glass", SoundSetKeys.resolve(style, def, "impact_light", known));
        assertEquals("create_bulwark:field.rain", SoundSetKeys.resolve(style, def, "rain", known), "unusable id falls back to default");
        assertEquals("create_bulwark:field.hit_heavy", SoundSetKeys.resolve(style, def, "impact_heavy", known));
        assertEquals("create_bulwark:field.overheat", SoundSetKeys.resolve(style, def, "overheat", known), "then the built-in");
        assertEquals("create_bulwark:field.leak", SoundSetKeys.resolve(null, null, "leak", known));
        assertEquals(-1, SoundSetKeys.index("@impact_light"));
        assertEquals(-1, SoundSetKeys.index(null));
        assertTrue(SoundSetKeys.validId("minecraft:intentionally_empty"));
        assertFalse(SoundSetKeys.validId("Create_Bulwark:field.x"));
        assertFalse(SoundSetKeys.validId("field.x"));
        assertFalse(SoundSetKeys.validId("a/b:c"));
    }

    private static Map<String, Object> soundsJson() throws IOException {
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) Json.parse(Files.readString(ASSETS.resolve("sounds.json"), StandardCharsets.UTF_8));
        return m;
    }

    private static List<Path> jsonFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
    }

    static final class Json {
        private final String s;
        private int i;

        private Json(String s) {
            this.s = s;
        }

        static Object parse(String text) {
            Json j = new Json(text);
            Object v = j.value();
            j.ws();
            if (j.i != j.s.length()) {
                throw new IllegalArgumentException("trailing data at " + j.i);
            }
            return v;
        }

        private void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        private Object value() {
            ws();
            char c = s.charAt(i);
            if (c == '{') {
                Map<String, Object> m = new LinkedHashMap<>();
                i++;
                ws();
                if (s.charAt(i) == '}') {
                    i++;
                    return m;
                }
                while (true) {
                    ws();
                    String k = string();
                    ws();
                    expect(':');
                    if (m.put(k, value()) != null) {
                        throw new IllegalArgumentException("duplicate key " + k);
                    }
                    ws();
                    if (s.charAt(i) == ',') {
                        i++;
                    } else {
                        expect('}');
                        return m;
                    }
                }
            }
            if (c == '[') {
                List<Object> l = new ArrayList<>();
                i++;
                ws();
                if (s.charAt(i) == ']') {
                    i++;
                    return l;
                }
                while (true) {
                    l.add(value());
                    ws();
                    if (s.charAt(i) == ',') {
                        i++;
                    } else {
                        expect(']');
                        return l;
                    }
                }
            }
            if (c == '"') {
                return string();
            }
            for (String lit : new String[]{"true", "false", "null"}) {
                if (s.startsWith(lit, i)) {
                    i += lit.length();
                    return lit.equals("null") ? null : Boolean.valueOf(lit);
                }
            }
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) {
                i++;
            }
            if (start == i) {
                throw new IllegalArgumentException("unexpected '" + c + "' at " + i);
            }
            return Double.parseDouble(s.substring(start, i));
        }

        private String string() {
            expect('"');
            StringBuilder b = new StringBuilder();
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return b.toString();
                }
                if (c == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 't' -> b.append('\t');
                        case 'r' -> b.append('\r');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> {
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                        }
                        default -> b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
        }

        private void expect(char c) {
            if (s.charAt(i) != c) {
                throw new IllegalArgumentException("expected '" + c + "' at " + i + ", found '" + s.charAt(i) + "'");
            }
            i++;
        }
    }
}
