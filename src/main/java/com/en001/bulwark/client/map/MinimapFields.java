package com.en001.bulwark.client.map;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.XaeroMinimapSession;
import xaero.common.minimap.highlight.AbstractHighlighter;
import xaero.common.minimap.highlight.DimensionHighlighterHandler;
import xaero.common.minimap.highlight.HighlighterRegistry;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;

public final class MinimapFields extends AbstractHighlighter {
    private final int[] colors = new int[256];

    private MinimapFields() {
        super(false);
    }

    public static void addTo(HighlighterRegistry registry) {
        if (registry.getHighlighters().stream().noneMatch(MinimapFields.class::isInstance)) {
            registry.register(new MinimapFields());
        }
        XaeroMaps.minimapHooked = true;
    }

    static void redraw(FieldMap.Change change) {
        XaeroMinimapSession session = XaeroMinimapSession.getCurrentSession();
        if (session == null || session.getMinimapProcessor() == null || session.getMinimapProcessor().getMinimapWriter() == null) {
            return;
        }
        DimensionHighlighterHandler handler = session.getMinimapProcessor().getMinimapWriter().getDimensionHighlightHandler();
        if (handler == null) {
            return;
        }
        if (change.all()) {
            handler.requestRefresh();
            return;
        }
        for (long region : change.regions()) {
            handler.requestRefresh(FieldMap.regionX(region), FieldMap.regionZ(region));
        }
    }

    @Override
    public boolean regionHasHighlights(ResourceKey<Level> dimension, int rx, int rz) {
        return XaeroMaps.minimapShown() && FieldMap.regionHasFields(dimension, rx, rz);
    }

    @Override
    public boolean chunkIsHighlit(ResourceKey<Level> dimension, int cx, int cz) {
        return XaeroMaps.minimapShown() && FieldMap.chunkHasFields(dimension, cx, cz);
    }

    @Override
    public int[] getChunkHighlitColor(ResourceKey<Level> dimension, int cx, int cz) {
        if (!XaeroMaps.minimapShown() || !FieldMap.paintChunk(dimension, cx, cz, colors)) {
            return null;
        }
        XaeroMaps.toXaero(colors, resultStore);
        return resultStore;
    }

    @Override
    public void addBlockHighlightTooltips(InfoDisplayCompiler compiler, ResourceKey<Level> dimension, int x, int z, int width) {
    }
}
