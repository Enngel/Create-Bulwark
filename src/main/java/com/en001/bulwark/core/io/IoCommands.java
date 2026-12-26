package com.en001.bulwark.core.io;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class IoCommands {
    public record Command(boolean standby, String style, long styleOrder, String type, long typeOrder, double size,
                          long sizeOrder, int gates) {
        static final Command EMPTY = new Command(false, null, 0, null, 0, Double.NaN, 0, 0);

        public boolean asks(Command other) {
            return standby == other.standby && gates == other.gates && java.util.Objects.equals(style, other.style)
                    && java.util.Objects.equals(type, other.type) && Double.compare(size, other.size) == 0;
        }

        boolean empty() {
            return !standby && style == null && type == null && Double.isNaN(size) && gates == 0;
        }
    }

    public record Merged(boolean standby, String style, String type, double size, int gates) {
        public static final Merged NONE = new Merged(false, null, null, Double.NaN, 0);
    }

    private final Map<Long, Map<Integer, Command>> byCore = new HashMap<>();
    private long clock;

    private Command get(long core, int computer) {
        Map<Integer, Command> m = byCore.get(core);
        Command c = m == null ? null : m.get(computer);
        return c == null ? Command.EMPTY : c;
    }

    private void set(long core, int computer, Command c) {
        if (c.empty()) {
            Map<Integer, Command> m = byCore.get(core);
            if (m != null) {
                m.remove(computer);
                if (m.isEmpty()) {
                    byCore.remove(core);
                }
            }
            return;
        }
        byCore.computeIfAbsent(core, k -> new HashMap<>()).put(computer, c);
    }

    public void standby(long core, int computer, boolean on) {
        Command c = get(core, computer);
        set(core, computer, new Command(on, c.style(), c.styleOrder(), c.type(), c.typeOrder(), c.size(), c.sizeOrder(), c.gates()));
    }

    public void style(long core, int computer, String style) {
        Command c = get(core, computer);
        set(core, computer, new Command(c.standby(), style, ++clock, c.type(), c.typeOrder(), c.size(), c.sizeOrder(), c.gates()));
    }

    public void type(long core, int computer, String type) {
        Command c = get(core, computer);
        set(core, computer, new Command(c.standby(), c.style(), c.styleOrder(), type, ++clock, c.size(), c.sizeOrder(), c.gates()));
    }

    public void size(long core, int computer, double size) {
        Command c = get(core, computer);
        set(core, computer, new Command(c.standby(), c.style(), c.styleOrder(), c.type(), c.typeOrder(), size, ++clock, c.gates()));
    }

    public void gate(long core, int computer, int side, boolean open) {
        Command c = get(core, computer);
        set(core, computer, new Command(c.standby(), c.style(), c.styleOrder(), c.type(), c.typeOrder(), c.size(), c.sizeOrder(),
                open ? c.gates() | 1 << side : c.gates() & ~(1 << side)));
    }

    public Command of(long core, int computer) {
        return get(core, computer);
    }

    public void clear(long core, int computer) {
        set(core, computer, Command.EMPTY);
    }

    public void clearComputer(int computer) {
        Iterator<Map.Entry<Long, Map<Integer, Command>>> it = byCore.entrySet().iterator();
        while (it.hasNext()) {
            Map<Integer, Command> m = it.next().getValue();
            m.remove(computer);
            if (m.isEmpty()) {
                it.remove();
            }
        }
    }

    public Merged merged(long core) {
        Map<Integer, Command> m = byCore.get(core);
        if (m == null || m.isEmpty()) {
            return Merged.NONE;
        }
        boolean standby = false;
        String style = null, type = null;
        double size = Double.NaN;
        long so = -1, to = -1, zo = -1;
        int gates = 0;
        for (Command c : m.values()) {
            standby |= c.standby();
            gates |= c.gates();
            if (c.style() != null && c.styleOrder() > so) {
                style = c.style();
                so = c.styleOrder();
            }
            if (c.type() != null && c.typeOrder() > to) {
                type = c.type();
                to = c.typeOrder();
            }
            if (!Double.isNaN(c.size()) && c.sizeOrder() > zo) {
                size = c.size();
                zo = c.sizeOrder();
            }
        }
        return new Merged(standby, style, type, size, gates);
    }

    public boolean isEmpty() {
        return byCore.isEmpty();
    }

    public void clearAll() {
        byCore.clear();
    }
}
