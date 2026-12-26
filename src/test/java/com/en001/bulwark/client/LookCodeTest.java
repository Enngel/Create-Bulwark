package com.en001.bulwark.client;

import com.en001.bulwark.client.screen.LookCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookCodeTest {
    @Test
    void codesRoundTripAndKeepTheOldFormat() {
        LookCode.Look l = new LookCode.Look("create_bulwark:kinetic_barrier", 0x33CCFF, 1.25, 0.5, 2.0);
        String c = LookCode.encode(l);
        assertTrue(c.startsWith("BWK1:"), "same prefix as the projector's old editor, so shared codes still paste");
        LookCode.Look back = LookCode.decode(c);
        assertNotNull(back);
        assertEquals(l, back);
    }

    @Test
    void damagedCodesAreRejected() {
        String c = LookCode.encode(new LookCode.Look("create_bulwark:glass_bubble", -1, 1, 1, 1));
        assertNull(LookCode.decode(c.substring(0, c.length() - 1) + (c.endsWith("0") ? "1" : "0")), "bad checksum");
        assertNull(LookCode.decode("hello"));
        assertNull(LookCode.decode(null));
        assertNull(LookCode.decode("BWK1:not-base64.123"));
    }
}
