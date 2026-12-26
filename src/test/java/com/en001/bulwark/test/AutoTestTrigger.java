package com.en001.bulwark.test;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

record AutoTestTrigger(Mode mode, String prefix, Vec3i offset, BlockPos visualGen,
                       List<ScriptLine> commands, List<BlockPos> cleanup) {
    enum Mode {
        FULL, COMBAT, IMPACT, VISUAL, SHADERS, CATALOG, SCRIPT
    }

    record ScriptLine(int at, String cmd) {}

    private static final String LEGACY_TEST_COPY_NOTE = "test copy only: runs the Create Bulwark in-world acceptance test";

    static AutoTestTrigger parse(String text) throws IOException {
        Mode mode = null;
        String note = null;
        String prefix = "bwk";
        Vec3i offset = Vec3i.ZERO;
        BlockPos visualGen = null;
        var commands = new ArrayList<ScriptLine>();
        var cleanup = new ArrayList<BlockPos>();
        var fields = new HashSet<String>();
        try (var reader = new JsonReader(new StringReader(text))) {
            reader.setLenient(false);
            reader.beginObject();
            while (reader.hasNext()) {
                switch (field(reader, fields)) {
                    case "mode" -> mode = mode(string(reader));
                    case "note" -> note = string(reader);
                    case "prefix" -> {
                        prefix = string(reader);
                        if (!prefix.matches("[A-Za-z0-9_-]+")) {
                            throw new IllegalArgumentException("prefix must contain only letters, digits, _ or -");
                        }
                    }
                    case "offset" -> offset = position(reader);
                    case "visualGen" -> visualGen = position(reader);
                    case "commands" -> {
                        reader.beginArray();
                        while (reader.hasNext()) {
                            commands.add(scriptLine(reader));
                        }
                        reader.endArray();
                    }
                    case "cleanup" -> {
                        reader.beginArray();
                        while (reader.hasNext()) {
                            cleanup.add(position(reader));
                        }
                        reader.endArray();
                    }
                    default -> throw new IllegalArgumentException("unsupported trigger option at " + reader.getPath());
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("trailing data in trigger");
            }
        }
        if (mode == null) {
            if (fields.size() != 1 || !LEGACY_TEST_COPY_NOTE.equals(note)) {
                throw new IllegalArgumentException("an explicit test mode is required");
            }
            mode = Mode.FULL;
        }
        commands.sort(Comparator.comparingInt(ScriptLine::at));
        return new AutoTestTrigger(mode, prefix, offset, visualGen, List.copyOf(commands), List.copyOf(cleanup));
    }

    private static Mode mode(String value) {
        return switch (value) {
            case "full" -> Mode.FULL;
            case "combat" -> Mode.COMBAT;
            case "impact" -> Mode.IMPACT;
            case "visual" -> Mode.VISUAL;
            case "shaders" -> Mode.SHADERS;
            case "catalog" -> Mode.CATALOG;
            case "script" -> Mode.SCRIPT;
            default -> throw new IllegalArgumentException("unsupported test mode");
        };
    }

    private static ScriptLine scriptLine(JsonReader reader) throws IOException {
        int at = -1;
        String cmd = null;
        var fields = new HashSet<String>();
        reader.beginObject();
        while (reader.hasNext()) {
            switch (field(reader, fields)) {
                case "at" -> at = integer(reader);
                case "cmd" -> cmd = string(reader);
                default -> throw new IllegalArgumentException("unsupported command option at " + reader.getPath());
            }
        }
        reader.endObject();
        if (at < 0 || cmd == null || cmd.isBlank()) {
            throw new IllegalArgumentException("each command requires a nonnegative tick and nonblank text");
        }
        return new ScriptLine(at, cmd);
    }

    private static String field(JsonReader reader, Set<String> fields) throws IOException {
        String name = reader.nextName();
        if (!fields.add(name)) {
            throw new IllegalArgumentException("duplicate trigger option at " + reader.getPath());
        }
        return name;
    }

    private static BlockPos position(JsonReader reader) throws IOException {
        reader.beginArray();
        BlockPos pos = new BlockPos(integer(reader), integer(reader), integer(reader));
        reader.endArray();
        return pos;
    }

    private static String string(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.STRING) {
            throw new IllegalArgumentException("expected string at " + reader.getPath());
        }
        return reader.nextString();
    }

    private static int integer(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.NUMBER) {
            throw new IllegalArgumentException("expected integer at " + reader.getPath());
        }
        return Integer.parseInt(reader.nextString());
    }
}
