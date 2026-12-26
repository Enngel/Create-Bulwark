package com.en001.bulwark.client.visual;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.network.FieldMotionPayload;
import net.minecraft.client.Minecraft;

public final class ClientFieldEvents {
    private ClientFieldEvents() {
    }

    public static void on(FieldEventPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        com.en001.bulwark.client.block.ModuleReactions.onEvent(p,
                mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false));
        fieldEvent(mc, p);
    }

    public static void onMotion(FieldMotionPayload payload) {
        FieldEventPayload event = payload.event();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && event.event() == FieldEventPayload.DEFLECT) {
            fieldEvent(mc, event);
        }
    }

    private static void fieldEvent(Minecraft mc, FieldEventPayload p) {
        if (mc.level.getBlockEntity(p.core()) instanceof BulwarkGeneratorBlockEntity be) {
            FieldState st = FieldRenderer.state(be);
            if (!(st.world instanceof LevelFieldWorld w && w.belongsTo(be))) {
                st.world = new LevelFieldWorld(be);
            }
            st.onEvent(st.world, com.en001.bulwark.client.ClientCoreCache.get(be.getBlockPos()), p,
                    mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false));
        } else {
            DistantFields.event(mc.level, p, mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false));
        }
    }
}
