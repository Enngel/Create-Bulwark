package com.en001.bulwark.content.bus;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BusConnectivityTagTest {
    @Test
    void generatedTagIncludesAllNonstandardModuleFamilies() throws Exception {
        Path tagPath = Path.of("src/main/resources/data/create_bulwark/tags/block/field_bus_connectable.json");
        var tag = JsonParser.parseString(Files.readString(tagPath)).getAsJsonObject();
        Set<String> values = tag.getAsJsonArray("values").asList().stream()
                .map(element -> element.getAsString())
                .collect(Collectors.toSet());

        assertFalse(tag.get("replace").getAsBoolean());
        assertTrue(values.contains("create_bulwark:field_link"));
        assertTrue(values.contains("create_bulwark:field_energy_port"));
        assertTrue(values.contains("create_bulwark:field_impact_sensor"));
        assertTrue(values.contains("create_bulwark:field_architect_table"));
    }
}
