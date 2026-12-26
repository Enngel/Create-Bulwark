package com.en001.bulwark.damage;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FieldEffectProfileTest {
    private static ProfileManager.Profile parse(String json) {
        return ProfileManager.parseProfile(JsonParser.parseString(json).getAsJsonObject(), "test");
    }

    @Test
    void effectsAreReadAndDefaultToNone() {
        ProfileManager.Profile plain = parse("{\"match\":{\"entity\":\"minecraft:arrow\"},\"damage\":5}");
        assertEquals(1.0, plain.heatScale());
        assertEquals(1.0, plain.panelScale());
        assertEquals(0, plain.regenDelayTicks());
        ProfileManager.Profile f = parse("{\"match\":{\"entity\":\"minecraft:arrow\"},\"damage\":5,\"heat_scale\":8,"
                + "\"panel_scale\":4,\"regen_delay_ticks\":200}");
        assertEquals(8.0, f.heatScale());
        assertEquals(4.0, f.panelScale());
        assertEquals(200, f.regenDelayTicks());
        assertThrows(IllegalArgumentException.class,
                () -> parse("{\"match\":{\"entity\":\"minecraft:arrow\"},\"damage\":5,\"panel_scale\":-1}"));
    }
}
