package com.en001.bulwark.client.block;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.visual.VisualRegistry;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

public final class BlockLook {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final Map<String, Integer> CARD_COLOR = new HashMap<>();
    private static int generation = -1;
    private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();

    private BlockLook() {
    }

    static CoreStatusPayload status(BlockPos core) {
        return core == null ? null : ClientCoreCache.get(core);
    }

    static boolean projecting(CoreStatusPayload p) {
        return p != null && p.bulwark() && CoreState.byId(p.state()).projecting();
    }

    static int styleColor(String styleId) {
        VisualRegistry reg = VisualRegistry.INSTANCE;
        if (reg.generation() != generation) {
            CARD_COLOR.clear();
            generation = reg.generation();
        }
        String key = styleId == null ? "" : styleId;
        Integer c = CARD_COLOR.get(key);
        if (c == null) {
            c = reg.resolve(key).style().cardColor() & 0xFFFFFF;
            CARD_COLOR.put(key, c);
        }
        return c;
    }

    public static int fieldColor(CoreStatusPayload p) {
        return p.styleColor() >= 0 ? p.styleColor() & 0xFFFFFF : styleColor(p.style());
    }

    static int sideLight(Level level, BlockPos pos, int own) {
        int best = own;
        for (Direction d : SIDES) {
            int l = LevelRenderer.getLightColor(level, CURSOR.setWithOffset(pos, d));
            best = Math.max(best & 0xFFFF, l & 0xFFFF) | (Math.max(best >>> 16, l >>> 16) << 16);
        }
        return best;
    }

    static int lightAbove(Level level, BlockPos pos) {
        return LevelRenderer.getLightColor(level, CURSOR.setWithOffset(pos, Direction.UP));
    }

    static int lightToward(Level level, BlockPos pos, Direction dir) {
        return LevelRenderer.getLightColor(level, CURSOR.setWithOffset(pos, dir));
    }

    static int r(int rgb) {
        return (rgb >> 16) & 255;
    }

    static int g(int rgb) {
        return (rgb >> 8) & 255;
    }

    static int b(int rgb) {
        return rgb & 255;
    }
}
