package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.ClientAnalyzer;
import com.en001.bulwark.client.ClientFieldInfo;
import com.en001.bulwark.client.ClientPassageCache;
import com.en001.bulwark.content.architect.ArchitectTableBlockEntity;
import com.en001.bulwark.network.FieldTrustPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class ClientScreens {
    private ClientScreens() {
    }

    private static BlockPos pendingTable;
    private static long pendingUntil;

    public static void clear() {
        pendingTable = null;
        pendingUntil = 0;
        ClientAnalyzer.clear();
        ClientFieldInfo.clear();
        ClientPassageCache.clear();
        FieldTrustPayloads.CLIENT.clear();
    }

    public static void openArchitectOrAsk(BlockPos pos) {
        if (openArchitect(pos)) {
            pendingTable = null;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        pendingTable = pos.immutable();
        pendingUntil = mc.level == null ? 0 : mc.level.getGameTime() + 30;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.en001.bulwark.network.CoreStatusRequestPayload(pos));
    }

    public static void openArchitectOverview(BlockPos pos, int layout) {
        if (layout >= 0) {
            OverviewPanel.setLayout(layout);
        }
        openArchitectOrAsk(pos);
    }

    public static void overviewLayout(int layout) {
        OverviewPanel.setLayout(layout);
        if (Minecraft.getInstance().screen instanceof ArchitectScreen s) {
            s.tab(4);
        }
    }

    public static void onStatus() {
        if (pendingTable != null && openArchitect(pendingTable)) {
            pendingTable = null;
        }
    }

    public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (pendingTable == null || mc.level == null || mc.player == null) {
            return;
        }
        if (mc.level.getGameTime() >= pendingUntil) {
            pendingTable = null;
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("create_bulwark.architect.not_connected")
                    .withStyle(net.minecraft.ChatFormatting.GOLD), false);
        }
    }

    public static void openGenerator(BlockPos pos) {
        Minecraft.getInstance().setScreen(new GeneratorScreen(pos));
    }

    public static void openAnchor(BlockPos pos) {
        Minecraft.getInstance().setScreen(new AnchorScreen(pos));
    }

    public static void openAnalyzer(BlockPos pos) {
        Minecraft.getInstance().setScreen(new AnalyzerScreen(pos));
    }

    public static boolean openArchitect(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockEntity(pos) instanceof ArchitectTableBlockEntity be)) {
            return false;
        }
        BlockPos core = be.bulwark$field();
        com.en001.bulwark.network.CoreStatusPayload p = core == null ? null : com.en001.bulwark.client.ClientCoreCache.get(core);
        if (p == null || !p.bulwark()) {
            return false;
        }
        mc.setScreen(new ArchitectScreen(pos, core, p));
        return true;
    }

    public static void openDistributor(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(pos) instanceof com.en001.bulwark.content.module.SectorDistributorBlockEntity be) {
            mc.setScreen(new SectorDistributorScreen(pos, be.shares(), be.styles()));
        }
    }
}
