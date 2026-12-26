package com.en001.bulwark.compat.cc;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class PeripheralAccessTest {
    private static final Pattern METHOD = Pattern.compile("@LuaFunction\\([^)]*\\)\\s+public final [^(]+? (\\w+)\\((.*?)\\)[^{]*\\{(.*?)\\n    \\}", Pattern.DOTALL);

    @Test
    void everythingThatChangesAFieldAsksFirst() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/en001/bulwark/compat/cc/FieldPeripheral.java")).replace("\r\n", "\n");
        assertTrue(src.contains("private void command(") && src.substring(src.indexOf("private void command(")).indexOf("needsControl(computer);") < 200);
        Set<String> guarded = new TreeSet<>(), open = new TreeSet<>();
        Matcher m = METHOD.matcher(src);
        while (m.find()) {
            boolean asks = m.group(3).contains("needsControl(computer)") || m.group(3).contains("command(computer,");
            (asks ? guarded : open).add(m.group(1));
        }
        assertEquals(Set.of("boostSide", "clearCommands", "getPassage", "setPassage", "setPower", "setProtocol", "setShieldType", "setSideOpen",
                "setSize", "setStandby", "setStyle"), guarded);
        assertTrue(open.size() > 25, "found " + open);
        for (String name : open) {
            assertTrue(name.startsWith("get") || name.startsWith("is") || name.equals("canControl") || name.equals("requestControl"), name + " changes something without asking");
        }
    }
}
