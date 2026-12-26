package com.en001.bulwark;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefensiveBoundaryTest {
    @Test
    void runtimeClasspathExcludesTheExtractedArsenal() {
        String root = "/com/en001/bulwark/";
        for (String name : List.of("registry/WeaponRegistry", "content/weapon/MediumRoundEntity",
                "content/weapon/RotaryCannonBlockEntity", "client/weapon/WeaponClient",
                "client/block/AmmoBoxRenderer", "compat/radar/RotaryCannonRadar", "network/WeaponEffectPayload")) {
            assertNull(getClass().getResource(root + name + ".class"), name);
        }

        for (String path : List.of("/assets/create_bulwark/blockstates/rotary_autocannon.json",
                "/assets/create_bulwark/models/item/medium_ammo_box.json",
                "/assets/create_bulwark/models/item/missile_rack_he.json",
                "/assets/create_bulwark/ponder/rotary_mount.nbt",
                "/data/create_bulwark/recipe/rotary_autocannon.json",
                "/data/create_bulwark/bulwark/projectile_profile/create_bulwark.json",
                "/data/create_bulwark/damage_type/medium_round.json")) {
            assertNull(getClass().getResource(path), path);
        }
    }

    @Test
    void externalProjectileSupportRemainsOnTheDefensiveClasspath() throws Exception {
        String profiles = "/data/create_bulwark/bulwark/projectile_profile/";
        assertNotNull(getClass().getResource(profiles + "vanilla.json"));
        assertNotNull(getClass().getResource(profiles + "compat_more.json"));
        assertNotNull(getClass().getResource("/com/en001/bulwark/field/CannonShells.class"));

        try (var source = getClass().getResourceAsStream(profiles + "createbigcannons.json")) {
            assertNotNull(source);
            var json = JsonParser.parseReader(new InputStreamReader(source, StandardCharsets.UTF_8));
            assertTrue(json.getAsJsonObject().getAsJsonArray("profiles").size() > 0);
        }

        try (var source = getClass().getResourceAsStream("/create_bulwark.mixins.json")) {
            assertNotNull(source);
            var mixins = JsonParser.parseReader(new InputStreamReader(source, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("mixins");
            assertTrue(mixins.asList().stream().anyMatch(m -> m.getAsString().equals("cbc.MissileRackRecursionMixin")));
            assertFalse(mixins.asList().stream().anyMatch(m -> m.getAsString().startsWith("weapon.")));
        }
    }
}
