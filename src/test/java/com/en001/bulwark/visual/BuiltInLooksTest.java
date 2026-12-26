package com.en001.bulwark.visual;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuiltInLooksTest {
    private static final Path ROOT = Path.of("src/main/resources/assets/create_bulwark/create_bulwark/animation");
    private static final String COLLAPSE_0_3_0 = "{\"duration\":24,\"tracks\":{\"opacity\":[[0,1.6],[24,0.0,\"ease_in_expo\"]],"
            + "\"noise_amplitude\":[[0,0.0],[10,0.6]],\"scale\":[[0,1.0],[24,1.08,\"ease_out_quad\"]]}}";

    @Test
    void collapseTimelineIsUnchangedInEveryBuiltInLook() throws IOException {
        int files = 0;
        try (Stream<Path> paths = Files.list(ROOT)) {
            for (Path f : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                String json = Files.readString(f, StandardCharsets.UTF_8);
                assertEquals(COLLAPSE_0_3_0, block(json, "\"collapse\""), f.getFileName().toString());
                files++;
            }
        }
        assertEquals(StyleIds.BUILT_IN.size(), files, "one animation per built-in look (the owner's four since 2026-11-30)");
    }

    static String block(String json, String key) {
        int at = json.indexOf(key);
        int start = json.indexOf('{', at + key.length());
        StringBuilder out = new StringBuilder();
        int depth = 0;
        boolean inString = false;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                out.append(c);
                if (c == '\\') {
                    out.append(json.charAt(++i));
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (Character.isWhitespace(c)) {
                continue;
            }
            out.append(c);
            if (c == '"') {
                inString = true;
            } else if (c == '{' || c == '[') {
                depth++;
            } else if (c == '}' || c == ']') {
                depth--;
                if (depth == 0) {
                    break;
                }
            }
        }
        return out.toString();
    }
}
