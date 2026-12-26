package com.en001.bulwark.visual;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VisualMathTest {
    private static double[] vars() {
        double[] v = new double[Expr.VARIABLES.size()];
        v[Expr.var("strength")] = 80;
        v[Expr.var("integrity_pct")] = 0.2;
        v[Expr.var("temperature")] = 95;
        return v;
    }

    @Test
    void additiveExposurePreservesTheChannelRatioAtTheCeiling() {
        assertEquals(0xFF7F3F, Colors.scaleEmission(0x804020, 3));
        assertEquals(0x402010, Colors.scaleEmission(0x804020, 0.5));
        assertEquals(0, Colors.scaleEmission(0, 3));
    }

    @Test
    void exprArithmeticAndFunctions() {
        assertEquals(7.0, Expr.parse("1 + 2 * 3").eval(vars()), 1e-9);
        assertEquals(9.0, Expr.parse("(1 + 2) * 3").eval(vars()), 1e-9);
        assertEquals(8.0, Expr.parse("2 ^ 3").eval(vars()), 1e-9);
        assertEquals(6.4, Expr.parse("clamp(strength * 0.08, 2, 12)").eval(vars()), 1e-9);
        assertEquals(0.2, Expr.parse("min(strength / 400, 1)").eval(vars()), 1e-9);
        assertEquals(-3.0, Expr.parse("-3").eval(vars()), 1e-9);
        assertEquals(0.5, Expr.parse("smoothstep(0, 1, 0.5)").eval(vars()), 1e-9);
        assertTrue(Expr.parse("4").isConstant());
    }

    @Test
    void exprComparisonsAndLogic() {
        assertEquals(1.0, Expr.parse("integrity_pct < 0.25").eval(vars()), 1e-9);
        assertEquals(0.0, Expr.parse("integrity_pct > 0.25").eval(vars()), 1e-9);
        assertEquals(1.0, Expr.parse("integrity_pct < 0.3 && temperature > 90").eval(vars()), 1e-9);
        assertEquals(1.0, Expr.parse("integrity_pct > 0.9 || temperature >= 95").eval(vars()), 1e-9);
        assertEquals(0.0, Expr.parse("!(1)").eval(vars()), 1e-9);
    }

    @Test
    void exprRejectsUnknownNamesWithReadableErrors() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Expr.parse("foo + 1"));
        assertTrue(e.getMessage().contains("unknown variable 'foo'"));
        e = assertThrows(IllegalArgumentException.class, () -> Expr.parse("exec(1)"));
        assertTrue(e.getMessage().contains("unknown function 'exec'"));
        assertThrows(IllegalArgumentException.class, () -> Expr.parse("(1 + 2"));
        assertThrows(IllegalArgumentException.class, () -> Expr.parse("min(1)"));
    }

    @Test
    void easingEndpointsAndShapes() {
        for (String n : List.of("linear", "ease_in_sine", "ease_out_cubic", "ease_in_out_quad", "ease_out_expo",
                "ease_out_back", "ease_out_elastic", "ease_out_bounce")) {
            assertEquals(0.0, Easing.apply(n, 0), 1e-6, n);
            assertEquals(1.0, Easing.apply(n, 1), 1e-6, n);
        }
        assertEquals(0.0, Easing.apply("step", 0.99), 1e-9);
        assertTrue(Easing.apply("ease_in_quad", 0.5) < 0.5);
        assertTrue(Easing.apply("ease_out_quad", 0.5) > 0.5);
        assertTrue(Easing.apply("ease_out_back", 0.6) > 1.0, "back overshoots");
        assertFalse(Easing.isKnown("ease_out_wobble"));
    }

    @Test
    void keyframesInterpolateAndClamp() {
        Keyframes k = Keyframes.of(List.of(new float[]{0, 0}, new float[]{20, 1}, new float[]{30, 0.5f}),
                List.of("linear", "linear", "linear"));
        assertEquals(0.0, k.sample(-5), 1e-9);
        assertEquals(0.5, k.sample(10), 1e-9);
        assertEquals(0.75, k.sample(25), 1e-6);
        assertEquals(0.5, k.sample(100), 1e-9);
        assertEquals(30f, k.duration());
    }
}
