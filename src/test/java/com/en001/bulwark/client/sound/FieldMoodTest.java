package com.en001.bulwark.client.sound;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldMoodTest {
    private final FieldMood mood = new FieldMood();

    @Test
    void aFieldThatFillsUpAfterItsStartRaisesNoAlarm() {
        for (int t = 0; t <= 300; t += 5) {
            mood.step(t / 20 * 5f, 1000, true, t);
        }
        assertTrue(mood.climbing(300));
        assertFalse(mood.alarming(300));
    }

    @Test
    void aHitBringsTheAlarmBackAtOnce() {
        mood.step(100, 1000, true, 0);
        mood.step(110, 1000, true, 20);
        mood.step(60, 1000, true, 25);
        mood.step(65, 1000, true, 40);
        assertTrue(mood.alarming(40), "it climbs, but it was hit a moment ago");
        assertFalse(mood.climbing(40));
    }

    @Test
    void aFieldStuckAtTheBottomStopsCalling() {
        mood.step(500, 1000, false, 0);
        mood.step(80, 1000, true, 10);
        assertTrue(mood.alarming(10 + FieldMood.ALARM_LASTS));
        assertFalse(mood.alarming(11 + FieldMood.ALARM_LASTS));
        mood.step(70, 1000, true, 1000);
        assertTrue(mood.alarming(1000), "until it loses more");
    }
}
