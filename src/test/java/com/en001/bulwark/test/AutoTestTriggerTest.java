package com.en001.bulwark.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AutoTestTriggerTest {
    @Test
    void allExplicitModesAreAvailable() throws IOException {
        for (AutoTestTrigger.Mode mode : AutoTestTrigger.Mode.values()) {
            assertEquals(mode, AutoTestTrigger.parse("{\"mode\":\"" + mode.name().toLowerCase(Locale.ROOT) + "\"}").mode());
        }
    }

    @Test
    void theKnownDisposableLegacyTriggerStillArmsFullMode() throws IOException {
        var options = AutoTestTrigger.parse("{\"note\":\"test copy only: runs the Create Bulwark in-world acceptance test\"}");
        assertEquals(AutoTestTrigger.Mode.FULL, options.mode());
        assertEquals("bwk", options.prefix());
        assertEquals(Vec3i.ZERO, options.offset());
        assertNull(options.visualGen());
        assertEquals(List.of(), options.commands());
        assertEquals(List.of(), options.cleanup());
    }

    @Test
    void scriptOrderingIsStableWithinATickAndCoordinatesStaySigned() throws IOException {
        var options = AutoTestTrigger.parse("""
                {"mode":"script","prefix":"field_qa-1","offset":[-100,2,200],"visualGen":[4,5,6],
                 "cleanup":[[1,2,3],[-4,-5,-6]],"commands":[
                   {"at":240,"cmd":"#log later"},
                   {"at":0,"cmd":"fill {x} {y} {z} {gx} {gy} {gz} air"},
                   {"cmd":"#expect-counter field >= 1","at":0}]}
                """);
        assertEquals("field_qa-1", options.prefix());
        assertEquals(new Vec3i(-100, 2, 200), options.offset());
        assertEquals(new BlockPos(4, 5, 6), options.visualGen());
        assertEquals(List.of(new BlockPos(1, 2, 3), new BlockPos(-4, -5, -6)), options.cleanup());
        assertEquals(List.of("fill {x} {y} {z} {gx} {gy} {gz} air", "#expect-counter field >= 1", "#log later"),
                options.commands().stream().map(AutoTestTrigger.ScriptLine::cmd).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "{}", "[]", "{mode:'full'}", "{\"mode\":\"full\"}[]", "{\"mode\":\"broken\"}", "{\"mode\":true}",
            "{\"note\":\"legacy?\"}", "{\"note\":\"test copy only: runs the Create Bulwark in-world acceptance test\",\"offset\":[0,0,0]}",
            "{\"mode\":\"visual\",\"mode\":\"full\"}", "{\"mode\":\"full\",\"prefix\":\"../world\"}",
            "{\"mode\":\"full\",\"offset\":[1,2]}", "{\"mode\":\"full\",\"offset\":[1,2,3,4]}",
            "{\"mode\":\"full\",\"cleanupp\":[]}", "{\"mode\":\"script\",\"commands\":[{\"at\":1.5,\"cmd\":\"say foo\"}]}",
            "{\"mode\":\"script\",\"commands\":[{\"at\":\"2\",\"cmd\":\"say foo\"}]}",
            "{\"mode\":\"script\",\"commands\":[{\"at\":-1,\"cmd\":\"say foo\"}]}",
            "{\"mode\":\"script\",\"commands\":[{\"at\":1,\"at\":2,\"cmd\":\"say foo\"}]}",
            "{\"mode\":\"script\",\"commands\":[{\"at\":1,\"cmd\":\" \"}]}"
    })
    void invalidTriggersCannotArmAnyScenario(String text) {
        assertThrows(Exception.class, () -> AutoTestTrigger.parse(text));
    }
}
