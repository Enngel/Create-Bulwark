package com.en001.bulwark.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class LangFormatTest {
    private static final Path LANG = Path.of("src/main/resources/assets/create_bulwark/lang");
    private static final Pattern FORMATTED = Pattern.compile("\\.tooltip\\.(summary|condition|behaviour|control|action)|\\.ponder\\.");
    private static final Pattern VALUE = Pattern.compile("%(?:(\\d+)\\$)?s");
    private static final Object[] VALUES = {"a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l"};

    private static JsonObject lang(String name) throws Exception {
        return JsonParser.parseString(Files.readString(LANG.resolve(name + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void percentSignsCannotBreakAText() throws Exception {
        List<String> broken = new ArrayList<>();
        for (String name : List.of("en_us", "es_es")) {
            for (Map.Entry<String, JsonElement> e : lang(name).entrySet()) {
                String text = e.getValue().getAsString();
                if (!FORMATTED.matcher(e.getKey()).find() && !VALUE.matcher(text.replace("%%", "")).find()) {
                    continue;
                }
                try {
                    String.format(text, VALUES);
                } catch (IllegalFormatException x) {
                    broken.add(name + " " + e.getKey() + ": " + text);
                }
            }
        }
        assertTrue(broken.isEmpty(), "write %% for a percent sign in: " + broken);
    }

    @Test
    void bothLanguagesShowTheSameValues() throws Exception {
        JsonObject en = lang("en_us"), es = lang("es_es");
        assertEquals(new TreeSet<>(en.keySet()), new TreeSet<>(es.keySet()), "same keys in both languages");
        List<String> differ = new ArrayList<>();
        for (String key : en.keySet()) {
            if (!values(en.get(key).getAsString()).equals(values(es.get(key).getAsString()))) {
                differ.add(key);
            }
        }
        assertTrue(differ.isEmpty(), "different values in English and Spanish: " + differ);
    }

    private static TreeSet<Integer> values(String text) {
        TreeSet<Integer> out = new TreeSet<>();
        Matcher m = VALUE.matcher(text.replace("%%", ""));
        for (int next = 1; m.find(); ) {
            out.add(m.group(1) == null ? next++ : Integer.parseInt(m.group(1)));
        }
        return out;
    }
}
