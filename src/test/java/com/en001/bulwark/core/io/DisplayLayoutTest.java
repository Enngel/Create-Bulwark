package com.en001.bulwark.core.io;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DisplayLayoutTest {
    private static String shape(List<int[]> rows) {
        StringBuilder sb = new StringBuilder();
        for (int[] r : rows) {
            sb.append(Arrays.toString(r));
        }
        return sb.toString();
    }

    @Test
    void onePerRowWhenTheTargetHasTheRows() {
        assertEquals("[0][1][2][3][4][5]", shape(DisplayLayout.rows(6, 6)));
        assertEquals("[0][1][2][3][4][5]", shape(DisplayLayout.rows(6, 16)));
    }

    @Test
    void spreadEvenlyOtherwiseEarlierRowsTakeTheExtra() {
        assertEquals("[0, 1, 2, 3, 4, 5]", shape(DisplayLayout.rows(6, 1)), "a sign or nixie row gets everything");
        assertEquals("[0, 1, 2][3, 4, 5]", shape(DisplayLayout.rows(6, 2)));
        assertEquals("[0, 1][2, 3][4, 5]", shape(DisplayLayout.rows(6, 3)));
        assertEquals("[0, 1][2, 3][4][5]", shape(DisplayLayout.rows(6, 4)));
        assertEquals("[0, 1][2]", shape(DisplayLayout.rows(3, 2)));
    }

    @Test
    void degenerateInputs() {
        assertEquals("", shape(DisplayLayout.rows(0, 4)));
        assertEquals("[0, 1]", shape(DisplayLayout.rows(2, 0)), "no rows reported: one row");
    }

    @Test
    void numbers() {
        assertEquals(80, DisplayLayout.percent(0.8));
        assertEquals(100, DisplayLayout.percent(1.7));
        assertEquals(0, DisplayLayout.percent(-1));
        assertEquals(0, DisplayLayout.percent(Double.NaN));
        assertEquals("0.35", DisplayLayout.speed(0.35));
        assertEquals("0.5", DisplayLayout.speed(0.5));
        assertEquals("2", DisplayLayout.speed(2.0));
        assertEquals("0.15", DisplayLayout.speed(0.149999));
    }
}
