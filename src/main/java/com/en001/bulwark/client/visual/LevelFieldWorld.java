package com.en001.bulwark.client.visual;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.sound.FieldHum;
import com.en001.bulwark.client.sound.SoundSets;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.util.WorldPos;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

final class LevelFieldWorld implements FieldWorld {
    private final BulwarkGeneratorBlockEntity be;
    private final Level level;
    private final BlockPos pos;

    LevelFieldWorld(BulwarkGeneratorBlockEntity be) {
        this.be = be;
        this.level = be.getLevel();
        this.pos = be.getBlockPos();
    }

    LevelFieldWorld(Level level, BlockPos pos) {
        this.be = null;
        this.level = level;
        this.pos = pos;
    }

    boolean belongsTo(BulwarkGeneratorBlockEntity other) {
        return be == other;
    }

    private Vec3 world(double x, double y, double z) {
        Vec3 plot = Vec3.atLowerCornerOf(pos).add(x, y, z);
        return WorldPos.of(level, plot);
    }

    @Override
    public void particle(String id, double x, double y, double z, double vx, double vy, double vz) {
        if (level == null) {
            return;
        }
        var status = net.minecraft.client.Minecraft.getInstance().options.particles().get();
        if (status == net.minecraft.client.ParticleStatus.MINIMAL ? level.random.nextInt(6) != 0
                : status == net.minecraft.client.ParticleStatus.DECREASED && level.random.nextBoolean()) {
            return;
        }
        Vec3 w = world(x, y, z);
        if (onShip()) {
            var ship = SableCompanion.INSTANCE.getContaining(be);
            if (ship != null) {
                Vector3d velocity = ship.logicalPose().orientation().transform(new Vector3d(vx, vy, vz));
                vx = velocity.x;
                vy = velocity.y;
                vz = velocity.z;
            }
        }
        level.addParticle(particle(id), w.x, w.y, w.z, vx, vy, vz);
    }

    static ParticleOptions particle(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        var type = rl == null ? null : BuiltInRegistries.PARTICLE_TYPE.get(rl);
        return type instanceof SimpleParticleType s ? s : ParticleTypes.ELECTRIC_SPARK;
    }

    @Override
    public void sound(String sound, String styleId, double x, double y, double z, float volume, float pitch) {
        if (level == null || sound == null || sound.isEmpty() || sound.equals("@critical") && !FieldHum.alarming(pos)) {
            return;
        }
        ResourceLocation rl = sound.startsWith("@") ? SoundSets.resolve(styleId, sound.substring(1)) : ResourceLocation.tryParse(sound);
        if (rl == null) {
            return;
        }
        Vec3 w = world(x, y, z);
        level.playLocalSound(w.x, w.y, w.z, SoundEvent.createVariableRangeEvent(rl), SoundSource.BLOCKS, volume, pitch, false);
    }

    @Override
    public void cameraShake(double intensity, double duration) {
        if (!FieldState.VistaFeedGuard.inFeed()) {
            CameraShake.add(intensity, duration);
        }
    }

    @Override
    public double[] cameraLocal() {
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (cam == null || level == null) {
            return null;
        }
        Vec3 c = WorldPos.toPlot(be, cam.getPosition());
        return new double[]{c.x - pos.getX(), c.y - pos.getY(), c.z - pos.getZ()};
    }

    @Override
    public boolean solid(double x, double y, double z) {
        if (level == null || onShip()) {
            return false;
        }
        BlockPos p = pos.offset((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        if (!level.isLoaded(p)) {
            return false;
        }
        var s = level.getBlockState(p);
        return !s.isAir() && s.isSolidRender(level, p);
    }

    @Override
    public boolean onShip() {
        CoreStatusPayload st = ClientCoreCache.get(pos);
        return st != null && st.has(CoreStatusPayload.FLAG_ON_SHIP);
    }

    @Override
    public long seed() {
        return pos.asLong();
    }
}
