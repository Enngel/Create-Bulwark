package com.en001.bulwark.compat.cc;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.core.asm.PeripheralMethodSupplier;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldPeripheralMethodsTest {
    @Test
    void ccBindsEveryLuaFunction() throws Exception {
        Constructor<FieldPeripheral> ctor = FieldPeripheral.class.getDeclaredConstructor(BlockEntity.class);
        ctor.setAccessible(true);
        FieldPeripheral p = ctor.newInstance((Object) null);

        Set<String> declared = Arrays.stream(FieldPeripheral.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(LuaFunction.class))
                .peek(m -> assertTrue(Modifier.isPublic(m.getModifiers()) && Modifier.isFinal(m.getModifiers()),
                        m.getName() + " must be public final"))
                .map(Method::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        Map<String, ?> bound = PeripheralMethodSupplier.create(List.of()).getSelfMethods(p);
        assertEquals(declared, new TreeSet<>(bound.keySet()));

        for (String name : List.of("getState", "getIntegrity", "getSectors", "getDamageLog", "setStandby", "setSize",
                "setStyle", "setShieldType", "clearCommands", "getEnergy", "isHostileDetected")) {
            assertTrue(bound.containsKey(name), name);
        }
    }
}
