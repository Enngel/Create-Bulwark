package com.en001.bulwark.client.sound;

import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class HumLoop extends AbstractTickableSoundInstance {
    private static final float GLIDE = 0.08f;
    final BlockPos at;
    final SoundEvent event;
    private float wantVolume, wantPitch = 1f;
    private boolean leaving;
    private final long born;

    HumLoop(SoundEvent event, BlockPos at) {
        super(event, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.at = at;
        this.event = event;
        this.born = now();
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        this.attenuation = Attenuation.LINEAR;
        place();
    }

    void want(float volume, float pitch) {
        if (!leaving) {
            wantVolume = volume;
            wantPitch = pitch;
        }
    }

    void leave() {
        leaving = true;
        wantVolume = 0f;
    }

    void cut() {
        stop();
    }

    boolean alive() {
        return !isStopped() && (now() - born < 100 || Minecraft.getInstance().getSoundManager().isActive(this));
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    private void place() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Vec3 w = WorldPos.of(mc.level, Vec3.atCenterOf(at));
            x = w.x;
            y = w.y;
            z = w.z;
        }
    }

    @Override
    public void tick() {
        place();
        volume += (wantVolume - volume) * GLIDE;
        pitch += (wantPitch - pitch) * GLIDE;
        if (leaving && volume < 0.004f) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
