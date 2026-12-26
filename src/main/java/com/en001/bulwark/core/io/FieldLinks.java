package com.en001.bulwark.core.io;

import com.en001.bulwark.content.module.PatternProjectorBlock;
import com.en001.bulwark.registry.ShapeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FieldLinks {
    private static final Map<ResourceKey<Level>, IoBoard> BOARDS = new HashMap<>();
    private static final Map<ResourceKey<Level>, IoCommands> COMMANDS = new HashMap<>();
    private static List<String> types;

    public record Overrides(String style, String type, double size) {
        public static final Overrides NONE = new Overrides(null, null, Double.NaN);

        public String type(String fallback) {
            return type != null ? type : fallback;
        }

        public double size(double fallback) {
            return Double.isNaN(size) ? fallback : size;
        }
    }

    private FieldLinks() {
    }

    private static IoBoard board(ServerLevel level, boolean create) {
        IoBoard b = BOARDS.get(level.dimension());
        if (b == null && create) {
            b = new IoBoard();
            BOARDS.put(level.dimension(), b);
        }
        return b;
    }

    public static IoCommands commands(ServerLevel level) {
        return COMMANDS.computeIfAbsent(level.dimension(), k -> new IoCommands());
    }

    public static boolean publish(ServerLevel level, BlockPos link, BlockPos core, IoChannel channel, int signal) {
        return board(level, true).put(link.asLong(), core.asLong(), channel, signal);
    }

    public static void withdraw(ServerLevel level, BlockPos link) {
        IoBoard b = board(level, false);
        if (b != null) {
            b.remove(link.asLong());
        }
    }

    public static int max(ServerLevel level, BlockPos core, IoChannel channel) {
        IoBoard b = board(level, false);
        return b == null ? -1 : b.max(core.asLong(), channel);
    }

    public static boolean standby(ServerLevel level, BlockPos core) {
        long c = core.asLong();
        IoBoard b = board(level, false);
        if (b != null && b.count(c) > 0 && FieldIo.standby(b.max(c, IoChannel.STANDBY), b.max(c, IoChannel.ENABLE))) {
            return true;
        }
        IoCommands cmd = COMMANDS.get(level.dimension());
        return cmd != null && cmd.merged(c).standby();
    }

    public static int gates(ServerLevel level, BlockPos core) {
        IoCommands cmd = COMMANDS.get(level.dimension());
        return FieldIo.gateMask(ch -> max(level, core, ch)) | (cmd == null ? 0 : cmd.merged(core.asLong()).gates());
    }

    public static Overrides overrides(ServerLevel level, BlockPos core) {
        long c = core.asLong();
        String style = null, type = null;
        double size = Double.NaN;
        IoBoard b = board(level, false);
        if (b != null && b.count(c) > 0) {
            style = FieldIo.preset(styles(), b.max(c, IoChannel.STYLE));
            type = FieldIo.preset(types(), b.max(c, IoChannel.TYPE));
            size = FieldIo.sizeFor(b.max(c, IoChannel.SIZE));
        }
        IoCommands cmd = COMMANDS.get(level.dimension());
        if (cmd != null) {
            IoCommands.Merged m = cmd.merged(c);
            if (m.style() != null) {
                style = m.style();
            }
            if (m.type() != null) {
                type = m.type();
            }
            if (!Double.isNaN(m.size())) {
                size = m.size();
            }
        }
        return style == null && type == null && Double.isNaN(size) ? Overrides.NONE : new Overrides(style, type, size);
    }

    public static List<String> styles() {
        return PatternProjectorBlock.BUILT_IN;
    }

    public static List<String> types() {
        if (types == null) {
            types = ShapeRegistry.BUILT_IN.stream().map(ShapeRegistry::id).toList();
        }
        return types;
    }

    public static void clearComputer(int computer) {
        for (IoCommands c : COMMANDS.values()) {
            c.clearComputer(computer);
        }
    }

    public static void clear() {
        BOARDS.clear();
        COMMANDS.clear();
    }
}
