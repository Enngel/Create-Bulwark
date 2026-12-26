package com.en001.bulwark.visual;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Expr {
    public static final List<String> VARIABLES = List.of("strength", "damage", "integrity", "integrity_pct", "temperature",
            "speed", "mass", "distance", "time", "sector_pct", "resonance", "power",
            "perk", "perk_level");

    private interface Node {
        double eval(double[] v);
    }

    private final Node root;
    private final String source;
    private final double constant;
    private final boolean isConstant;

    private Expr(Node root, String source) {
        this.root = root;
        this.source = source;
        boolean constant = !source.chars().anyMatch(Character::isLetter);
        this.isConstant = constant;
        this.constant = constant ? root.eval(new double[VARIABLES.size()]) : 0.0;
    }

    public static Expr constant(double value) {
        return new Expr(v -> value, Double.toString(value));
    }

    public double eval(double[] vars) {
        return isConstant ? constant : root.eval(vars);
    }

    public boolean isConstant() {
        return isConstant;
    }

    @Override
    public String toString() {
        return source;
    }

    public static int var(String name) {
        return VARIABLES.indexOf(name);
    }

    public static Expr parse(String src) {
        Parser p = new Parser(src);
        Node n = p.expression();
        p.skip();
        if (p.pos < p.s.length()) {
            throw new IllegalArgumentException("unexpected '" + p.s.charAt(p.pos) + "' at " + p.pos + " in \"" + src + "\"");
        }
        return new Expr(n, src);
    }

    private static final class Parser {
        final String s;
        int pos;

        Parser(String s) {
            this.s = s;
        }

        void skip() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        boolean eat(String tok) {
            skip();
            if (s.startsWith(tok, pos)) {
                pos += tok.length();
                return true;
            }
            return false;
        }

        Node expression() {
            Node left = and();
            while (eat("||")) {
                Node l = left, r = and();
                left = v -> (l.eval(v) != 0 || r.eval(v) != 0) ? 1 : 0;
            }
            return left;
        }

        Node and() {
            Node left = comparison();
            while (eat("&&")) {
                Node l = left, r = comparison();
                left = v -> (l.eval(v) != 0 && r.eval(v) != 0) ? 1 : 0;
            }
            return left;
        }

        Node comparison() {
            Node left = sum();
            while (true) {
                Node l = left;
                if (eat("<=")) {
                    Node r = sum();
                    left = v -> l.eval(v) <= r.eval(v) ? 1 : 0;
                } else if (eat(">=")) {
                    Node r = sum();
                    left = v -> l.eval(v) >= r.eval(v) ? 1 : 0;
                } else if (eat("==")) {
                    Node r = sum();
                    left = v -> Math.abs(l.eval(v) - r.eval(v)) < 1e-9 ? 1 : 0;
                } else if (eat("!=")) {
                    Node r = sum();
                    left = v -> Math.abs(l.eval(v) - r.eval(v)) >= 1e-9 ? 1 : 0;
                } else if (eat("<")) {
                    Node r = sum();
                    left = v -> l.eval(v) < r.eval(v) ? 1 : 0;
                } else if (eat(">")) {
                    Node r = sum();
                    left = v -> l.eval(v) > r.eval(v) ? 1 : 0;
                } else {
                    return left;
                }
            }
        }

        Node sum() {
            Node left = product();
            while (true) {
                Node l = left;
                if (eat("+")) {
                    Node r = product();
                    left = v -> l.eval(v) + r.eval(v);
                } else if (eat("-")) {
                    Node r = product();
                    left = v -> l.eval(v) - r.eval(v);
                } else {
                    return left;
                }
            }
        }

        Node product() {
            Node left = power();
            while (true) {
                Node l = left;
                if (eat("*")) {
                    Node r = power();
                    left = v -> l.eval(v) * r.eval(v);
                } else if (eat("/")) {
                    Node r = power();
                    left = v -> {
                        double d = r.eval(v);
                        return d == 0 ? 0 : l.eval(v) / d;
                    };
                } else if (eat("%")) {
                    Node r = power();
                    left = v -> {
                        double d = r.eval(v);
                        return d == 0 ? 0 : l.eval(v) % d;
                    };
                } else {
                    return left;
                }
            }
        }

        Node power() {
            Node base = unary();
            if (eat("^")) {
                Node e = power();
                return v -> Math.pow(base.eval(v), e.eval(v));
            }
            return base;
        }

        Node unary() {
            if (eat("-")) {
                Node n = unary();
                return v -> -n.eval(v);
            }
            if (eat("!")) {
                Node n = unary();
                return v -> n.eval(v) == 0 ? 1 : 0;
            }
            return atom();
        }

        Node atom() {
            skip();
            if (eat("(")) {
                Node n = expression();
                if (!eat(")")) {
                    throw new IllegalArgumentException("missing ')' at " + pos + " in \"" + s + "\"");
                }
                return n;
            }
            int start = pos;
            if (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) {
                while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.' || s.charAt(pos) == 'e'
                        || (s.charAt(pos) == '-' && pos > start && s.charAt(pos - 1) == 'e'))) {
                    pos++;
                }
                double value = Double.parseDouble(s.substring(start, pos));
                return v -> value;
            }
            while (pos < s.length() && (Character.isLetterOrDigit(s.charAt(pos)) || s.charAt(pos) == '_')) {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException("expected a value at " + pos + " in \"" + s + "\"");
            }
            String name = s.substring(start, pos).toLowerCase(Locale.ROOT);
            skip();
            if (pos < s.length() && s.charAt(pos) == '(') {
                pos++;
                List<Node> args = new ArrayList<>();
                if (!eat(")")) {
                    do {
                        args.add(expression());
                    } while (eat(","));
                    if (!eat(")")) {
                        throw new IllegalArgumentException("missing ')' after " + name + "( in \"" + s + "\"");
                    }
                }
                return function(name, args);
            }
            if (name.equals("pi")) {
                return v -> Math.PI;
            }
            int idx = VARIABLES.indexOf(name);
            if (idx < 0) {
                throw new IllegalArgumentException("unknown variable '" + name + "' (known: " + VARIABLES + ")");
            }
            return v -> idx < v.length ? v[idx] : 0;
        }

        private static final Map<String, Integer> ARITY = Map.ofEntries(Map.entry("min", 2), Map.entry("max", 2),
                Map.entry("clamp", 3), Map.entry("lerp", 3), Map.entry("abs", 1), Map.entry("sin", 1), Map.entry("cos", 1),
                Map.entry("pow", 2), Map.entry("sqrt", 1), Map.entry("smoothstep", 3), Map.entry("floor", 1), Map.entry("fract", 1));

        Node function(String name, List<Node> a) {
            Integer arity = ARITY.get(name);
            if (arity == null) {
                throw new IllegalArgumentException("unknown function '" + name + "' (known: " + ARITY.keySet() + ")");
            }
            if (a.size() != arity) {
                throw new IllegalArgumentException(name + " takes " + arity + " argument(s), got " + a.size());
            }
            return switch (name) {
                case "min" -> v -> Math.min(a.get(0).eval(v), a.get(1).eval(v));
                case "max" -> v -> Math.max(a.get(0).eval(v), a.get(1).eval(v));
                case "clamp" -> v -> Math.max(a.get(1).eval(v), Math.min(a.get(2).eval(v), a.get(0).eval(v)));
                case "lerp" -> v -> {
                    double x = a.get(0).eval(v);
                    return x + (a.get(1).eval(v) - x) * a.get(2).eval(v);
                };
                case "abs" -> v -> Math.abs(a.get(0).eval(v));
                case "sin" -> v -> Math.sin(a.get(0).eval(v));
                case "cos" -> v -> Math.cos(a.get(0).eval(v));
                case "pow" -> v -> Math.pow(a.get(0).eval(v), a.get(1).eval(v));
                case "sqrt" -> v -> Math.sqrt(Math.max(0, a.get(0).eval(v)));
                case "floor" -> v -> Math.floor(a.get(0).eval(v));
                case "fract" -> v -> {
                    double x = a.get(0).eval(v);
                    return x - Math.floor(x);
                };
                default -> v -> {
                    double e0 = a.get(0).eval(v), e1 = a.get(1).eval(v), x = a.get(2).eval(v);
                    double t = e1 == e0 ? 0 : Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
                    return t * t * (3 - 2 * t);
                };
            };
        }
    }
}
