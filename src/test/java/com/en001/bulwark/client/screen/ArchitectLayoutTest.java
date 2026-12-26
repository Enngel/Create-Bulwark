package com.en001.bulwark.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchitectLayoutTest {
    @Test
    void compactGuiKeepsTheOverviewAndActionsVisible() {
        var layout = ArchitectScreen.Layout.fit(320, 240);

        assertEquals(12, layout.x());
        assertEquals(296, layout.width());
        assertTrue(layout.contentBottom() - layout.contentTop() >= 112,
                "room for the overview header, instruments and a warning");
        assertTrue(layout.contentBottom() < layout.footer());
        assertTrue(layout.footer() + 20 < layout.bottom());
        assertTrue(layout.bottom() < 240);
    }

    @Test
    void largeGuiKeepsTheConsoleCenteredAtItsDesignedSize() {
        var layout = ArchitectScreen.Layout.fit(960, 540);

        assertEquals(360, layout.width());
        assertEquals(960, 2 * layout.x() + layout.width());
        assertEquals(540, layout.top() + layout.bottom());
        assertEquals(310, layout.bottom() - layout.top());
    }
}
