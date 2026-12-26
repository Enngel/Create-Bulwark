package com.en001.bulwark.field;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ImpactHooksWarnTest {
    private static Throwable at(String cls, String method, int line, Throwable t) {
        t.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("java.util.HashMap", "get", "HashMap.java", 1),
                new StackTraceElement(cls, method, "X.java", line),
                new StackTraceElement("com.en001.bulwark.field.ImpactHooks", "onLevelTick", "ImpactHooks.java", 9)});
        return t;
    }

    @Test
    void theKeyIsTheFirstBulwarkFrameAndTheErrorType() {
        Throwable t = at("com.en001.bulwark.field.PassageHooks", "shieldsIn", 392, new IllegalAccessError("x"));
        assertEquals("PassageHooks.shieldsIn:392 IllegalAccessError", ImpactHooks.warnKey(t));
    }

    @Test
    void differentPlacesOrErrorsGiveDifferentKeys() {
        String a = ImpactHooks.warnKey(at("com.en001.bulwark.field.PassageHooks", "shieldsIn", 392, new IllegalAccessError()));
        String b = ImpactHooks.warnKey(at("com.en001.bulwark.core.CoreAssembly", "scan", 1309, new IllegalAccessError()));
        String c = ImpactHooks.warnKey(at("com.en001.bulwark.field.PassageHooks", "shieldsIn", 392, new NullPointerException()));
        assertNotEquals(a, b);
        assertNotEquals(a, c);
        Throwable none = new IllegalStateException();
        none.setStackTrace(new StackTraceElement[]{new StackTraceElement("java.util.HashMap", "get", "HashMap.java", 1)});
        assertEquals("? IllegalStateException", ImpactHooks.warnKey(none), "no Bulwark frame: still one key per error type");
    }
}
