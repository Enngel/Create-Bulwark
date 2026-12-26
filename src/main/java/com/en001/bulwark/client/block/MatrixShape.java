package com.en001.bulwark.client.block;

import com.en001.bulwark.client.MatrixPacks;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

enum MatrixShape {
    A(2, 14, 4, 1),
    B(5, 11, 4, 1),
    C(0, 16, 4, 1);

    final float barMin;
    final float barMax;
    final float firstY;
    final float barHeight;

    private static volatile MatrixShape current = A;

    MatrixShape(float barMin, float barMax, float firstY, float barHeight) {
        this.barMin = barMin;
        this.barMax = barMax;
        this.firstY = firstY;
        this.barHeight = barHeight;
    }

    float barY(int i) {
        return firstY + 2 * i;
    }

    static MatrixShape current() {
        return current;
    }

    static final class Listener implements ResourceManagerReloadListener {
        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            var selected = Minecraft.getInstance().getResourcePackRepository().getSelectedIds();
            MatrixShape shape = A;
            for (String id : selected) {
                if (id.equals(MatrixPacks.packId("matrix_b"))) {
                    shape = B;
                } else if (id.equals(MatrixPacks.packId("matrix_c"))) {
                    shape = C;
                }
            }
            current = shape;
        }
    }
}
