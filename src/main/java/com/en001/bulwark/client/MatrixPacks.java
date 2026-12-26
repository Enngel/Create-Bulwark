package com.en001.bulwark.client;

import com.en001.bulwark.Bulwark;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

public final class MatrixPacks {
    public static final String[] PACKS = {"matrix_b", "matrix_c"};

    private MatrixPacks() {
    }

    public static String packId(String folder) {
        return "mod/" + ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "resourcepacks/" + folder);
    }

    static void init(IEventBus modBus) {
        modBus.addListener(MatrixPacks::addPacks);
    }

    private static void addPacks(AddPackFindersEvent e) {
        for (String folder : PACKS) {
            e.addPackFinders(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "resourcepacks/" + folder),
                    PackType.CLIENT_RESOURCES,
                    Component.translatable("create_bulwark.proto_pack." + folder),
                    PackSource.BUILT_IN, false, Pack.Position.TOP);
        }
    }
}
