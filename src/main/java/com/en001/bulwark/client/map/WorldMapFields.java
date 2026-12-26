package com.en001.bulwark.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.WorldMapSession;
import xaero.map.highlight.AbstractHighlighter;
import xaero.map.highlight.DimensionHighlighterHandler;
import xaero.map.highlight.HighlighterRegistry;
import xaero.map.world.MapDimension;
import xaero.map.world.MapWorld;

import java.util.List;

public final class WorldMapFields extends AbstractHighlighter {
    private final int[] colors = new int[256];

    private WorldMapFields() {
        super(false);
    }

    public static void addTo(HighlighterRegistry registry) {
        List<AbstractHighlighter> list = registry.getHighlighters();
        if (list.stream().noneMatch(WorldMapFields.class::isInstance)) {
            registry.register(new WorldMapFields());
        }
        XaeroMaps.worldMapHooked = true;
    }

    static void redraw(FieldMap.Change change) {
        Minecraft mc = Minecraft.getInstance();
        WorldMapSession session = WorldMapSession.getCurrentSession();
        if (mc.level == null || session == null || session.getMapProcessor() == null) {
            return;
        }
        MapWorld world = session.getMapProcessor().getMapWorld();
        MapDimension dimension = world == null ? null : world.getDimension(mc.level.dimension());
        DimensionHighlighterHandler handler = dimension == null ? null : dimension.getHighlightHandler();
        if (handler == null) {
            return;
        }
        if (change.all()) {
            handler.clearCachedHashes();
            return;
        }
        for (long region : change.regions()) {
            handler.clearCachedHash(FieldMap.regionX(region), FieldMap.regionZ(region));
        }
    }

    @Override
    public int calculateRegionHash(ResourceKey<Level> dimension, int rx, int rz) {
        return XaeroMaps.worldMapShown() ? FieldMap.regionHash(dimension, rx, rz) : 0;
    }

    @Override
    public boolean regionHasHighlights(ResourceKey<Level> dimension, int rx, int rz) {
        return XaeroMaps.worldMapShown() && FieldMap.regionHasFields(dimension, rx, rz);
    }

    @Override
    public boolean chunkIsHighlit(ResourceKey<Level> dimension, int cx, int cz) {
        return XaeroMaps.worldMapShown() && FieldMap.chunkHasFields(dimension, cx, cz);
    }

    @Override
    public int[] getChunkHighlitColor(ResourceKey<Level> dimension, int cx, int cz) {
        if (!XaeroMaps.worldMapShown() || !FieldMap.paintChunk(dimension, cx, cz, colors)) {
            return null;
        }
        XaeroMaps.toXaero(colors, resultStore);
        return resultStore;
    }

    @Override
    public Component getBlockHighlightSubtleTooltip(ResourceKey<Level> dimension, int x, int z) {
        return null;
    }

    @Override
    public Component getBlockHighlightBluntTooltip(ResourceKey<Level> dimension, int x, int z) {
        return null;
    }

    @Override
    public void addMinimapBlockHighlightTooltips(List<Component> list, ResourceKey<Level> dimension, int x, int z, int width) {
    }
}
