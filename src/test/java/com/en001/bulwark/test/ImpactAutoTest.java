package com.en001.bulwark.test;

import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.field.ShellHit;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreRegistry;
import com.en001.bulwark.core.ProjectilePolicy;
import com.en001.bulwark.registry.ArchitectRegistry;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.ShapeRegistry;
import com.en001.bulwark.util.WorldPos;
import com.simibubi.create.content.contraptions.Contraption;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class ImpactAutoTest {
    private static final Vec3 ARROW_VELOCITY = new Vec3(3, 0, 0);
    private final ServerLevel level;
    private final BlockPos generator;
    private final CoreAssembly ground;
    private final ServerPlayer player;
    private final String prefix;
    private ServerSubLevel ship;
    private BlockEntity shipCore;
    private Arrow projectile;
    private ShellHit plannedHit;
    private long shotTick;
    private long priorGlances;
    private long priorGlanceEffects;
    private long priorRipples;
    private boolean gateShotPrepared;
    private int gateSide;
    private int laserRange = -1;
    private double laserBefore;
    private final float[] damage = new float[3];
    private final double[] surfaceVx = new double[3];
    private Vec3 savedPosition;
    private float savedYaw;
    private float savedPitch;
    private GameType savedGameMode;
    private long savedDayTime;

    ImpactAutoTest(ServerLevel level, BlockPos generator, CoreAssembly ground, ServerPlayer player, String prefix) {
        this.level = level;
        this.generator = generator;
        this.ground = ground;
        this.player = player;
        this.prefix = prefix;
    }

    boolean step(long in) throws ReflectiveOperationException {
        AutoTest.feedFixture(generator);
        if (ship != null && shipCore == null) {
            for (BlockEntity candidate : CoreRegistry.in(level)) {
                if (SableCompanion.INSTANCE.getContaining(candidate) == ship) {
                    shipCore = candidate;
                    break;
                }
            }
        }
        if (shipCore != null) {
            AutoTest.feedFixture(shipCore.getBlockPos());
        }
        if (in == 1) {
            laserBefore = ground.integrity();
            shotTick = level.getGameTime();
            laserRange = fireMountedLaser();
        } else if (in == 10) {
            var hits = ground.log().stream().filter(e -> e.tick() >= shotTick && "beam".equals(e.source())).toList();
            AutoTest.check("native Energy Cannons fireShot clips and damages a raised shield once",
                    laserRange > 0 && laserRange < 11 && hits.size() == 1 && hits.getFirst().damage() > 0 && !hits.getFirst().leaked(),
                    "nativeRange=" + laserRange + ", beamHits=" + hits + ", sampled integrity=" + laserBefore + " -> " + ground.integrity());
            BlockPos lensPos = generator.offset(2, 0, -1);
            level.setBlock(lensPos, ShapeRegistry.SHAPE_LENS.getDefaultState(), 3);
            if (level.getBlockEntity(lensPos) instanceof ShapeLensBlockEntity lens) {
                lens.swapCard(ShapeCardItem.of("create_bulwark:dome"));
            }
            level.setBlock(generator.offset(3, 0, 1), BulwarkRegistry.FIELD_BUS.getDefaultState(), 3);
            level.setBlock(generator.offset(3, 0, 2), ArchitectRegistry.FIELD_ANALYZER.getDefaultState(), 3);
            level.setBlock(generator.offset(3, 0, 0), BulwarkRegistry.FIELD_BUS.getDefaultState(), 3);
            ground.forceRescan();
        } else if (in == 33) {
            ground.setPower(1);
            plannedHit = pickContact(generator, false);
            gateShotPrepared = plannedHit != null;
            if (plannedHit != null) {
                gateSide = ground.sectorAt(plannedHit.local());
                ground.setGate(gateSide, true);
                priorRipples = com.en001.bulwark.core.FieldMetrics.get("projectile:pass_ripple");
                launch(plannedHit);
            }
        } else if (in == 39) {
            boolean logged = ground.log().stream().anyMatch(e -> e.tick() >= shotTick && e.leaked()
                    && "gate".equals(e.type()) && "minecraft:arrow".equals(e.source()));
            AutoTest.check("open gate at 1x logs projectile passage",
                    plannedHit != null && logged && ground.runningPower() < 3, "passage=" + logged + ", power=" + ground.runningPower());
            discardShot();
            ground.setGate(gateSide, false);
        } else if (in == 55) {
            priorGlances = com.en001.bulwark.core.FieldMetrics.get("projectile:glance");
            priorGlanceEffects = com.en001.bulwark.core.FieldMetrics.get("projectile:glance_fx");
            plannedHit = pickContact(generator, true);
            if (plannedHit != null) {
                launch(plannedHit);
            }
        } else if (in == 59) {
            long glances = com.en001.bulwark.core.FieldMetrics.get("projectile:glance") - priorGlances;
            AutoTest.check("glancing arrow leaves the Dome along its tangent",
                    plannedHit != null && projectile != null && glances == 1 && !projectile.isRemoved()
                            && projectile.getDeltaMovement().x > 0,
                    "contacts=" + glances + ", nextVelocity=" + (projectile == null ? "-" : projectile.getDeltaMovement()));
            discardShot();
            ship = buildShip();
        } else if (in == 99 && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            long ripples = com.en001.bulwark.core.FieldMetrics.get("projectile:pass_ripple") - priorRipples;
            AutoTest.check("gate passage reaches the client and plays the default ripple",
                    gateShotPrepared && ripples > 0, "client ripples=" + ripples);
            long effects = com.en001.bulwark.core.FieldMetrics.get("projectile:glance_fx") - priorGlanceEffects;
            AutoTest.check("applied glancing bounce delivers one directional field effect", effects == 1, "effects=" + effects);
        }
        if (in == 105) {
            CoreAssembly flight = shipCore instanceof BulwarkCoreHolder h ? h.bulwark$assembly() : null;
            AutoTest.check("Sable assembles and powers the shield in its own plot",
                    flight != null && flight.state().projecting(),
                    shipCore == null ? "missing generator in sublevel" : shipCore.getBlockPos().toShortString());
            if (flight != null) {
                flight.setIntegrityFraction(1);
            }
        }
        for (int i = 0; i < damage.length; i++) {
            long sample = 116 + i * 14L;
            if (in >= sample - 2 && in <= sample + 2 && shipCore != null) {
                RigidBodyHandle body = RigidBodyHandle.of(ship);
                body.addLinearAndAngularVelocity(new Vector3d((1 - i) * 15, 0, 0).sub(body.getLinearVelocity()),
                        new Vector3d(body.getAngularVelocity()).negate());
            }
            if (in == sample && shipCore != null) {
                plannedHit = pickContact(shipCore.getBlockPos(), false);
                if (plannedHit != null) {
                    surfaceVx[i] = WorldPos.shieldVelocity(shipCore, plannedHit.world()).x;
                    launch(plannedHit);
                } else {
                    shotTick = level.getGameTime();
                }
            } else if (in == sample + 5 && shipCore instanceof BulwarkCoreHolder h) {
                damage[i] = (float) h.bulwark$assembly().log().stream()
                        .filter(e -> e.tick() >= shotTick && "minecraft:arrow".equals(e.source()))
                        .mapToDouble(CoreAssembly.LogEntry::damage).sum();
                discardShot();
            }
        }
        if (in == 154) {
            AutoTest.check("live ship takes more projectile damage when moving into the shot",
                    surfaceVx[0] > 0.2 && Math.abs(surfaceVx[1]) < 0.1 && surfaceVx[2] < -0.2
                            && damage[0] > 0 && damage[0] < damage[1] && damage[1] < damage[2],
                    "surface vx=" + java.util.Arrays.toString(surfaceVx) + ", damage=" + java.util.Arrays.toString(damage));
            if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                return true;
            }
            ship = buildSkinDisplay();
            shipCore = null;
            savedPosition = player.position();
            savedYaw = player.getYRot();
            savedPitch = player.getXRot();
            savedGameMode = player.gameMode.getGameModeForPlayer();
            savedDayTime = level.getDayTime();
            player.setGameMode(GameType.SPECTATOR);
            AutoTestClient.begin();
        }
        if (in > 154) {
            return skinDisplay(in);
        }
        return false;
    }

    void checkBlasts() throws ReflectiveOperationException {
        BlastAutoTest.run(level, generator, ground, pickContact(generator, false));
    }

    private int fireMountedLaser() throws ReflectiveOperationException {
        BlockPos at = generator.offset(-11, 1, 0);
        Block laser = block("createenergycannons", "laser");
        Block battery = block("createenergycannons", "creative_battery");
        if (laser == Blocks.AIR || battery == Blocks.AIR) {
            return -1;
        }
        level.setBlock(at.below(2), battery.defaultBlockState(), 3);
        level.setBlock(at, laser.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), 3);
        Object cannon = laser.getClass().getMethod("getCannonContraption").invoke(laser);
        if (!(boolean) cannon.getClass().getMethod("assemble", Level.class, BlockPos.class).invoke(cannon, level, at)) {
            return -1;
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        Class<?> entityType = Class.forName("rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity");
        Entity mounted = (Entity) entityType.getMethod("create", Level.class, Contraption.class, Direction.class, boolean.class)
                .invoke(null, level, cannon, Direction.EAST, false);
        mounted.setPos(at.getX(), at.getY(), at.getZ());
        cannon.getClass().getMethod("fireShot", ServerLevel.class, entityType).invoke(cannon, level, mounted);
        Optional<?> laserBE = (Optional<?>) cannon.getClass().getMethod("getLaser").invoke(cannon);
        return laserBE.isPresent() ? (int) laserBE.get().getClass().getMethod("getRange").invoke(laserBE.get()) : -1;
    }

    private ServerSubLevel buildShip() {
        BlockPos origin = generator.above(85);
        level.setBlock(origin, com.en001.bulwark.registry.GeneratorRegistry.SMALL.get().defaultBlockState(), 3);
        level.setBlock(origin.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        level.setBlock(origin.east(), BulwarkRegistry.INTEGRITY_MATRIX.getDefaultState(), 3);
        List<BlockPos> hull = List.of(origin, origin.below(), origin.east());
        return SubLevelAssemblyHelper.assembleBlocks(level, origin, hull, BoundingBox3i.from(hull));
    }

    private ServerSubLevel buildSkinDisplay() {
        BlockPos origin = generator.offset(0, 70, 25);
        List<BlockPos> hull = new java.util.ArrayList<>();
        for (int x = -3; x <= 3; x++) {
            int halfWidth = Math.abs(x) <= 1 ? 1 : 0;
            for (int z = -halfWidth; z <= halfWidth; z++) {
                BlockPos block = origin.offset(x, -1, z);
                level.setBlock(block, Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
                hull.add(block);
            }
        }
        level.setBlock(origin.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        level.setBlock(origin, com.en001.bulwark.registry.GeneratorRegistry.SMALL.get().defaultBlockState(), 3);
        level.setBlock(origin.east(), BulwarkRegistry.INTEGRITY_MATRIX.getDefaultState(), 3);
        level.setBlock(origin.north(), ShapeRegistry.SHAPE_LENS.getDefaultState(), 3);
        if (level.getBlockEntity(origin.north()) instanceof ShapeLensBlockEntity lens) {
            lens.swapCard(ShapeCardItem.of("create_bulwark:hull_skin"));
        }
        hull.addAll(List.of(origin, origin.east(), origin.north()));
        return SubLevelAssemblyHelper.assembleBlocks(level, origin, hull, BoundingBox3i.from(hull));
    }

    private boolean skinDisplay(long tick) {
        if (shipCore instanceof BulwarkCoreHolder holder && tick >= 200 && tick <= 375) {
            CoreAssembly assembly = holder.bulwark$assembly();
            boolean translating = tick >= 250;
            RigidBodyHandle body = RigidBodyHandle.of(ship);
            body.addLinearAndAngularVelocity(new Vector3d(translating ? 8 : 0, 0, 0).sub(body.getLinearVelocity()),
                    new Vector3d(0, translating ? 0.16 : 0, 0).sub(body.getAngularVelocity()));
            Vec3 center = WorldPos.of(level, Vec3.atCenterOf(shipCore.getBlockPos()));
            if (tick == 227) {
                var skin = assembly.shape().gluedSkin();
                AutoTest.check("mounted Hull Skin uses the block-face coating", assembly.state().projecting() && skin != null,
                        skin == null ? assembly.summary() : "triangles=" + skin.triangles() + ", gap=" + skin.offset());
            }
            if (tick == 224 || tick == 260 || tick == 282) {
                Vec3 eye = center.add(tick == 282 ? -33 : -7, 4, 5);
                Vec3 aim = center.subtract(eye);
                float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
                float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
                player.teleportTo(level, eye.x, eye.y - player.getEyeHeight(), eye.z, Set.of(), yaw, pitch);
            }
            if (tick == 221 || tick == 251) {
                level.setDayTime(17000);
            } else if (tick == 237) {
                level.setDayTime(6000);
            }
            if (tick == 239 || tick == 270) {
                AutoTestClient.inspectHullSkin(shipCore.getBlockPos());
            }
            if (tick == 249) {
                assembly.preview("create_bulwark:kinetic_barrier", level.getGameTime() + 46);
            }
            if (tick == 271) {
                AutoTestClient.measure(prefix + " moving Hull Skin", 80, null);
            }
            if (tick == 289) {
                AutoTest.check("mounted Hull Skin mesh reached the client", com.en001.bulwark.core.FieldMetrics.get("fixture:hull_skin_mesh") > 0,
                        "observations=" + com.en001.bulwark.core.FieldMetrics.get("fixture:hull_skin_mesh"));
            }
            if (tick == 232 || tick == 244 || tick == 266 || tick == 290) {
                AutoTestClient.shotIn(0, prefix + switch ((int) tick) {
                    case 232 -> "_skin_stationary_close";
                    case 244 -> "_skin_stationary_day";
                    case 266 -> "_skin_translating_close";
                    default -> "_skin_translating_distant";
                });
            }
        } else if (tick == 227) {
            AutoTest.check("mounted Hull Skin uses the block-face coating", false, "no registered Sable shield core");
        }
        if (tick >= 380) {
            player.teleportTo(level, savedPosition.x, savedPosition.y, savedPosition.z, Set.of(), savedYaw, savedPitch);
            player.setGameMode(savedGameMode);
            level.setDayTime(savedDayTime);
            AutoTestClient.end();
            return true;
        }
        return false;
    }

    private ShellHit pickContact(BlockPos core, boolean shallow) {
        FieldShell shell = Fields.at(level, core);
        if (shell == null || shell.bounds() == null) {
            return null;
        }
        var bounds = shell.bounds();
        Vec3 center = bounds.getCenter();
        double y = shallow ? generator.getY() + 1.25 : center.y;
        int samples = shallow ? 96 : 1;
        for (int i = 0; i < samples; i++) {
            double z = shallow ? bounds.minZ + bounds.getZsize() * (i + 0.5) / samples : center.z;
            Vec3 from = new Vec3(bounds.minX - 1, y, z);
            Vec3 to = new Vec3(center.x, y, z);
            ShellHit h = shell.clip(from, to).orElse(null);
            if (h != null && (!shallow || ProjectilePolicy.glancingVelocity(
                    ARROW_VELOCITY, h.normal(), ground.shape().def() == null ? 0 : ground.shape().def().deflectCos()) != null)) {
                return h;
            }
        }
        return null;
    }

    private void launch(ShellHit hit) {
        Vec3 from = hit.world().add(-1.35, 0, 0);
        projectile = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        projectile.setNoGravity(true);
        projectile.pickup = AbstractArrow.Pickup.DISALLOWED;
        projectile.setDeltaMovement(ARROW_VELOCITY);
        shotTick = level.getGameTime();
        level.addFreshEntity(projectile);
    }

    private void discardShot() {
        if (projectile != null) {
            projectile.discard();
            projectile = null;
        }
    }

    private static Block block(String namespace, String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }
}
