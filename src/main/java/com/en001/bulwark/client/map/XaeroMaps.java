package com.en001.bulwark.client.map;

import com.en001.bulwark.client.BulwarkClientConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class XaeroMaps {
    private static final Logger LOG = LoggerFactory.getLogger("create_bulwark");

    static volatile boolean worldMapHooked, minimapHooked;
    private static volatile boolean worldMapOn = true, minimapOn = true;

    private XaeroMaps() {
    }

    public static void register(IEventBus bus) {
        ModList mods = ModList.get();
        if (mods != null && (mods.isLoaded("xaeroworldmap") || mods.isLoaded("xaerominimap"))) {
            bus.addListener((ClientTickEvent.Post e) -> tick());
        }
    }

    static boolean worldMapShown() {
        return worldMapOn;
    }

    static boolean minimapShown() {
        return minimapOn;
    }

    private static void tick() {
        if (!worldMapHooked && !minimapHooked) {
            return;
        }
        boolean world = BulwarkClientConfig.b(BulwarkClientConfig.MAP_WORLD_MAP, true);
        boolean mini = BulwarkClientConfig.b(BulwarkClientConfig.MAP_MINIMAP, true);
        boolean toggledWorld = world != worldMapOn, toggledMini = mini != minimapOn;
        worldMapOn = world;
        minimapOn = mini;
        FieldMap.Change change = FieldMap.refresh();
        if (worldMapHooked && !(change.isEmpty() && !toggledWorld)) {
            try {
                WorldMapFields.redraw(toggledWorld ? FieldMap.Change.ALL : change);
            } catch (LinkageError | RuntimeException e) {
                worldMapHooked = false;
                LOG.warn("[Bulwark] Xaero's World Map layer stopped: {}", e.toString());
            }
        }
        if (minimapHooked && !(change.isEmpty() && !toggledMini)) {
            try {
                MinimapFields.redraw(toggledMini ? FieldMap.Change.ALL : change);
            } catch (LinkageError | RuntimeException e) {
                minimapHooked = false;
                LOG.warn("[Bulwark] Xaero's Minimap layer stopped: {}", e.toString());
            }
        }
    }

    static void toXaero(int[] argb, int[] out) {
        for (int i = 0; i < 256; i++) {
            out[i] = toXaero(argb[i]);
        }
    }

    static int toXaero(int argb) {
        return (argb & 0xFF) << 24 | (argb >> 8 & 0xFF) << 16 | (argb >> 16 & 0xFF) << 8 | argb >>> 24;
    }
}
