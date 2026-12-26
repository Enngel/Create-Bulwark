package com.en001.bulwark.core;

import com.en001.bulwark.shape.ShieldTypes;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerkPaymentTest {
    private static final String EXPLOSIVE = "create_bulwark:explosive";
    private static final String KINETIC = "create_bulwark:kinetic";
    private static final long NOW = 100L;

    @BeforeEach
    void load() throws IOException {
        JsonObject all = new JsonObject();
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/data/create_bulwark/bulwark/shield_type"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String id = "create_bulwark:" + p.getFileName().toString().replace(".json", "");
                all.add(id, JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)));
            }
        }
        ShieldTypes.acceptSync(all.toString());
    }

    @AfterEach
    void unload() {
        ShieldTypes.acceptSync("{}");
    }

    private static CoreAssembly field(String type, String perk) throws Exception {
        CoreAssembly a = new CoreAssembly();
        Field capacitor = CoreAssembly.class.getDeclaredField("capacitorHealth");
        capacitor.setAccessible(true);
        capacitor.setDouble(a, 1.0);
        a.shape().configure(type, Direction.SOUTH, 1.0, perk);
        return a;
    }

    private static double call(CoreAssembly a, String name, String damageType, double amount) throws Exception {
        Method m = name.equals("baseDamage")
                ? CoreAssembly.class.getDeclaredMethod(name, String.class, double.class, Vec3.class)
                : CoreAssembly.class.getDeclaredMethod(name, String.class, double.class, Vec3.class, long.class);
        m.setAccessible(true);
        Object r = name.equals("baseDamage") ? m.invoke(a, damageType, amount, null) : m.invoke(a, damageType, amount, null, NOW);
        return r == null ? 0.0 : (double) r;
    }

    private static double pay(CoreAssembly a, String damageType, double amount) throws Exception {
        double before = a.fcStored();
        call(a, "payPerk", damageType, amount);
        return before - a.fcStored();
    }

    @Test
    void protectionWithPulseIsPaidPerHit() throws Exception {
        CoreAssembly a = field("create_bulwark:dome", "create_bulwark:blast_skirt");
        a.setPulseFraction(1.0);
        double base = call(a, "baseDamage", EXPLOSIVE, 10);
        assertTrue(base > 0);
        assertEquals(base * 0.7, call(a, "scaledDamage", EXPLOSIVE, 10), 1e-9);
        assertEquals(base * 0.3, pay(a, EXPLOSIVE, 10), 1e-6, "1 FC per point of damage saved");
    }

    @Test
    void weaknessesAlwaysApplyAndCostNothing() throws Exception {
        CoreAssembly a = field("create_bulwark:dome", "create_bulwark:blast_skirt");
        a.setPulseFraction(1.0);
        double base = call(a, "baseDamage", KINETIC, 10);
        assertEquals(base * 1.1, call(a, "scaledDamage", KINETIC, 10), 1e-9);
        assertEquals(0.0, pay(a, KINETIC, 10), 1e-9);
        a.setPulseFraction(0.0);
        assertEquals(base * 1.1, call(a, "scaledDamage", KINETIC, 10), 1e-9);

        CoreAssembly bubble = field("create_bulwark:bubble", "create_bulwark:rebound");
        bubble.setPulseFraction(1.0);
        double thermal = call(bubble, "baseDamage", "create_bulwark:thermal", 10);
        assertEquals(thermal * 1.5, call(bubble, "scaledDamage", "create_bulwark:thermal", 10), 1e-9);
        assertEquals(0.0, pay(bubble, "create_bulwark:thermal", 10), 1e-9, "Rebound's own price is per thrown shot");
    }

    @Test
    void withoutPulseTheProtectionStopsAndTheFieldStays() throws Exception {
        CoreAssembly a = field("create_bulwark:dome", "create_bulwark:blast_skirt");
        a.setPulseFraction(0.0);
        double base = call(a, "baseDamage", EXPLOSIVE, 10);
        assertEquals(base, call(a, "scaledDamage", EXPLOSIVE, 10), 1e-9);
        assertEquals(0.0, pay(a, EXPLOSIVE, 10), 1e-9);
    }

    @Test
    void aCardOfAnotherTypeDoesNothing() throws Exception {
        CoreAssembly a = field("create_bulwark:dome", "create_bulwark:thermal_lining");
        a.setPulseFraction(1.0);
        double base = call(a, "baseDamage", "create_bulwark:thermal", 10);
        assertEquals(base, call(a, "scaledDamage", "create_bulwark:thermal", 10), 1e-9);
        assertEquals(0.0, pay(a, "create_bulwark:thermal", 10), 1e-9);
    }
}
