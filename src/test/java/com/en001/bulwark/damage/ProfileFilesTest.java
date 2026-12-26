package com.en001.bulwark.damage;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileFilesTest {
    private static final Path DATA = Path.of("src/main/resources/data/create_bulwark/bulwark");

    @Test
    void everyProfileParsesAndUsesAKnownType() throws IOException {
        Set<String> types = new HashSet<>();
        try (Stream<Path> s = Files.list(DATA.resolve("damage_type"))) {
            s.forEach(p -> types.add("create_bulwark:" + p.getFileName().toString().replace(".json", "")));
        }
        assertTrue(types.contains("create_bulwark:thermal"), "damage types found: " + types);
        List<Path> files;
        try (Stream<Path> s = Files.list(DATA.resolve("projectile_profile"))) {
            files = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        assertTrue(files.stream().anyMatch(p -> p.getFileName().toString().equals("compat_more.json")), "C3 file present");
        Set<String> classes = new HashSet<>();
        int n = 0;
        for (Path f : files) {
            JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : root.getAsJsonArray("profiles")) {
                String at = f.getFileName() + "[" + n++ + "]";
                ProfileManager.Profile p = ProfileManager.parseProfile(e.getAsJsonObject(), at);
                assertTrue(types.contains(p.type()), at + ": unknown damage type " + p.type());
                assertTrue(p.damageAt(1.0) >= 0, at + ": negative damage");
                if (p.className() != null) {
                    assertFalse(!classes.add(p.className() + "#" + p.priority()), at + ": duplicate class " + p.className());
                }
            }
        }
        assertTrue(n >= 90, "profiles read: " + n);
    }

    @Test
    void ntglMissileCanBeReflectedByMirror() throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(
                DATA.resolve("projectile_profile/other_mods.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject missile = null;
        for (JsonElement e : root.getAsJsonArray("profiles")) {
            JsonObject profile = e.getAsJsonObject();
            if (profile.getAsJsonObject("match").get("class").getAsString()
                    .equals("com.nukateam.ntgl.common.foundation.entity.MissileEntity")) {
                missile = profile;
                break;
            }
        }
        assertTrue(missile != null, "NTGL missile profile exists");
        assertEquals(-1, ProfileManager.parseProfile(missile, "other_mods[NTGL missile]").maxReflections(),
                "missiles use the configured Mirror reflection limit unless their profile opts out");
    }

    @Test
    void builtInDamageTypesStatePanelStressAndNoPenetration() throws IOException {
        try (Stream<Path> s = Files.list(DATA.resolve("damage_type"))) {
            for (Path p : s.toList()) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(o.has("panel_stress"), p + ": panel_stress");
                double ps = o.get("panel_stress").getAsDouble();
                assertTrue(ps >= 0.0 && ps <= 2.0, p + ": panel_stress " + ps);
                assertEquals(0.0, o.get("penetration").getAsDouble(), 1e-9, p + ": penetration");
                String category = o.get("category").getAsString();
                assertEquals(category, com.en001.bulwark.content.sensor.ImpactClass.parse(category).id(), p + ": category");
            }
        }
        ProfileManager.DamageTypeDef legacy = new ProfileManager.DamageTypeDef("x:y", 1.0, 0.2, 0);
        assertEquals(1.0, legacy.panelStress(), 1e-9);
        assertEquals(0.0, legacy.penetration(), 1e-9);
    }
}
