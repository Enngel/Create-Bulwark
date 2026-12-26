package com.en001.bulwark.core.io;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IoCommandsTest {
    private static final long CORE = 42L, OTHER = 43L;

    @Test
    void emptyByDefault() {
        IoCommands c = new IoCommands();
        assertSame(IoCommands.Merged.NONE, c.merged(CORE));
        assertTrue(c.isEmpty());
    }

    @Test
    void anyComputerHoldsStandby() {
        IoCommands c = new IoCommands();
        c.standby(CORE, 1, true);
        c.standby(CORE, 2, false);
        assertTrue(c.merged(CORE).standby());
        c.standby(CORE, 1, false);
        assertFalse(c.merged(CORE).standby());
        assertTrue(c.isEmpty(), "a computer with nothing set leaves no entry");
    }

    @Test
    void latestSettingWinsPerParameter() {
        IoCommands c = new IoCommands();
        c.size(CORE, 1, 1.5);
        c.size(CORE, 2, 2.0);
        c.style(CORE, 1, "create_bulwark:glass_bubble");
        IoCommands.Merged m = c.merged(CORE);
        assertEquals(2.0, m.size(), 1e-9, "size: computer 2 set it last");
        assertEquals("create_bulwark:glass_bubble", m.style());
        assertNull(m.type());

        c.size(CORE, 2, Double.NaN);
        assertEquals(1.5, c.merged(CORE).size(), 1e-9);
    }

    @Test
    void coresAreIndependent() {
        IoCommands c = new IoCommands();
        c.type(CORE, 1, "create_bulwark:lance");
        assertEquals("create_bulwark:lance", c.merged(CORE).type());
        assertNull(c.merged(OTHER).type());
    }

    @Test
    void clearAndDetach() {
        IoCommands c = new IoCommands();
        c.standby(CORE, 1, true);
        c.type(CORE, 1, "create_bulwark:dome");
        c.size(OTHER, 1, 2.5);
        c.style(CORE, 2, "create_bulwark:kinetic_barrier");

        c.clear(CORE, 1);
        assertFalse(c.merged(CORE).standby());
        assertNull(c.merged(CORE).type());
        assertEquals("create_bulwark:kinetic_barrier", c.merged(CORE).style(), "the other computer keeps its command");
        assertEquals(2.5, c.merged(OTHER).size(), 1e-9, "the same computer keeps its command on another core");

        c.clearComputer(1);
        assertTrue(Double.isNaN(c.merged(OTHER).size()));
        c.clearComputer(2);
        assertTrue(c.isEmpty());
    }

    @Test
    void openSidesOfAllComputersAddUp() {
        IoCommands c = new IoCommands();
        c.gate(CORE, 1, 0, true);
        c.gate(CORE, 2, 5, true);
        c.gate(OTHER, 2, 3, true);
        assertEquals(0b100001, c.merged(CORE).gates());
        c.gate(CORE, 1, 5, false);
        c.gate(CORE, 1, 0, false);
        assertEquals(0b100000, c.merged(CORE).gates());
        c.clearComputer(2);
        assertTrue(c.isEmpty());
    }

    @Test
    void theSameWishIsNoChange() {
        IoCommands c = new IoCommands();
        c.size(CORE, 1, 1.5);
        IoCommands.Command before = c.of(CORE, 1);
        c.size(CORE, 1, 1.5);
        assertTrue(c.of(CORE, 1).asks(before));
        c.gate(CORE, 1, 2, true);
        assertFalse(c.of(CORE, 1).asks(before));
    }
}
