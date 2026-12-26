package com.en001.bulwark.registry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrateOrderTest {
    private static final Path MAIN = Path.of("src/main/java/com/en001/bulwark");

    @Test
    void theBusComesFirst() throws IOException {
        String mod = Files.readString(MAIN.resolve("Bulwark.java"));
        String constructor = mod.substring(mod.indexOf("public Bulwark("));
        int bus = constructor.indexOf("BulwarkRegistrate.INSTANCE.registerEventListeners(modBus)");
        assertTrue(bus >= 0, "the Registrate gets the bus");
        assertTrue(bus < constructor.indexOf("BulwarkRegistry."), "before the block list is loaded");
    }

    @Test
    void theHolderDoesNotLoadTheBlockList() throws IOException {
        String code = Files.readString(MAIN.resolve("registry/BulwarkRegistrate.java")).replaceAll("(?s)/\\*.*?\\*/", "");
        assertFalse(code.contains("BulwarkRegistry"), "a mention in code would load the blocks too early");
    }
}
