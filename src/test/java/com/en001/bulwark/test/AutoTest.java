package com.en001.bulwark.test;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.compat.SelfCheck;
import com.en001.bulwark.content.module.FlywheelCapacitorBlock;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.BulwarkMath;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.EnergyModel;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AutoTest {
    private static final String TAG = "[Bulwark AUTOTEST] ";
    private static final int DYNAMO_RPM = 64;
    private static final int TEST_FE_PER_TICK = 50_000;
    private static int phase = -1;
    private static ServerPlayer player;
    private static ServerLevel level;
    private static long phaseStart;
    private static BlockPos site;
    private static BlockPos gen;
    private static BlockPos unlinked;
    private static BlockPos friendlyGen;
    private static Object volley;
    private static int hitsAtStart;
    private static long mark;
    private static long firstCollapseAt = -1;
    private static double before;
    private static double openFinFaces;
    private static int shotsBefore, brownoutIntegrityTick;
    private static double brownoutFraction;
    private static int pass;
    private static int fail;
    private static final List<String> RESULTS = new ArrayList<>();
    private static boolean visualOnly;
    private static boolean catalogOnly;
    private static boolean combatOnly;
    private static boolean impactOnly;
    private static ImpactAutoTest impact;
    private static String prefix = "bwk";
    private static VisualAutoTest visual;
    private static boolean shadersOnly;
    private static ShaderAutoTest shaders;
    private static net.minecraft.core.Vec3i buildOffset = net.minecraft.core.Vec3i.ZERO;
    private static BlockPos visualGen;
    private static List<BlockPos> cleanupTargets = List.of();
    private static List<AutoTestTrigger.ScriptLine> scriptLines = List.of();
    private static int scriptNext;
    private static final List<String> LAST_OUT = new ArrayList<>();
    private static int savedMaxInput = -1;
    private static boolean scriptOnly;
    private static boolean feedScriptRig;

    private AutoTest() {
    }

    private static void configure(AutoTestTrigger options) {
        shadersOnly = options.mode() == AutoTestTrigger.Mode.SHADERS;
        visualOnly = shadersOnly || options.mode() == AutoTestTrigger.Mode.VISUAL;
        catalogOnly = options.mode() == AutoTestTrigger.Mode.CATALOG;
        combatOnly = options.mode() == AutoTestTrigger.Mode.COMBAT;
        impactOnly = options.mode() == AutoTestTrigger.Mode.IMPACT;
        scriptOnly = options.mode() == AutoTestTrigger.Mode.SCRIPT;
        prefix = options.prefix();
        buildOffset = options.offset();
        visualGen = options.visualGen();
        scriptLines = options.commands();
        cleanupTargets = options.cleanup();
        log("mode " + options.mode().name().toLowerCase(Locale.ROOT) + ", prefix " + prefix);
    }

    private static void cleanup() {
        for (BlockPos g : cleanupTargets) {
            if (!level.getBlockState(g).is(com.en001.bulwark.registry.GeneratorRegistry.SMALL.get())) {
                log("cleanup: no generator at " + g.toShortString());
                continue;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = g.relative(d);
                var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(n).getBlock());
                if (Bulwark.MOD_ID.equals(key.getNamespace())) {
                    level.setBlock(n, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            level.setBlock(g, Blocks.AIR.defaultBlockState(), 3);
            if (level.getBlockState(g.below()).is(Blocks.REDSTONE_BLOCK)) {
                level.setBlock(g.below(), Blocks.DIRT.defaultBlockState(), 3);
            }
            log("cleanup: removed the test generator at " + g.toShortString());
        }
    }

    private static Path trigger() {
        return FMLPaths.CONFIGDIR.get().resolve("create_bulwark-autotest.json");
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent e) {
        if (phase >= 0 || !Files.exists(trigger())) {
            return;
        }
        if (e.getEntity() instanceof ServerPlayer sp) {
            AutoTestTrigger options;
            try {
                options = AutoTestTrigger.parse(Files.readString(trigger(), StandardCharsets.UTF_8));
            } catch (IOException | IllegalArgumentException | IllegalStateException invalidTrigger) {
                Bulwark.LOG.warn(TAG + "test trigger ignored: {}", invalidTrigger.getMessage());
                return;
            }
            configure(options);
            player = sp;
            level = sp.serverLevel();
            go(catalogOnly ? 13 : 0);
            log("armed, self-check " + SelfCheck.verdict());
        }
    }

    public static void onServerTick(ServerTickEvent.Post e) {
        if (phase < 0 || phase >= 100 || level == null) {
            return;
        }
        try {
            step();
        } catch (Throwable t) {
            check("no exception in phase " + phase, false, t.toString());
            Bulwark.LOG.error(TAG + "exception", t);
            finish();
        }
    }

    private static void step() throws ReflectiveOperationException {
        long now = level.getGameTime();
        long in = now - phaseStart;
        if ((!scriptOnly && ((phase >= 1 && phase <= 12 && phase != 11) || phase == 14))
                || (phase == 20 && feedScriptRig)) {
            feedFixture(gen);
            if (phase == 9) {
                feedFixture(unlinked);
            } else if (phase == 10) {
                feedFixture(friendlyGen);
            }
        }
        switch (phase) {
            case 0 -> {
                if (in == 1) {
                    cleanup();
                    if (scriptOnly && !buildOffset.equals(net.minecraft.core.Vec3i.ZERO)) {
                        player.setGameMode(GameType.CREATIVE);
                        player.getAbilities().flying = true;
                        player.onUpdateAbilities();
                        Vec3 to = player.position().add(buildOffset.getX(), buildOffset.getY(), buildOffset.getZ());
                        player.teleportTo(level, to.x, Math.max(to.y, 100), to.z, Set.of(), player.getYRot(), player.getXRot());
                        buildOffset = net.minecraft.core.Vec3i.ZERO;
                        log("script: player moved to " + player.blockPosition().toShortString() + " before building");
                    }
                }
                if (in >= 200) {
                    build();
                    go(scriptOnly ? 11 : 1);
                }
            }
            case 1 -> {
                CoreAssembly a = assembly(gen);
                BlockEntity be = level.getBlockEntity(gen);
                boolean on = be instanceof BulwarkGeneratorBlockEntity sg && sg.bulwark$isActive();
                if (a != null && on && a.maxIntegrity() > 0 && a.state().projecting() && in > 40) {
                    check("rig modules and both Integrity Matrices discovered",
                            a.moduleCount() == 7 && a.matrices() == 2, a.summary());
                    BlockEntity motor = level.getBlockEntity(site.offset(4, 0, 0));
                    double busLoss = Math.min(BulwarkConfig.get(BulwarkConfig.BUS_MAX_LOSS),
                            2 * BulwarkConfig.get(BulwarkConfig.BUS_LOSS_PER_SEGMENT));
                    double expectedIncome = DYNAMO_RPM * BulwarkConfig.get(BulwarkConfig.DYNAMO_FC_PER_RPM) * (1 - busLoss);
                    check("64 RPM dynamo sends Pulse through two bus segments",
                            motor instanceof CreativeMotorBlockEntity kinetic && Math.abs(kinetic.getSpeed()) == DYNAMO_RPM
                                    && expectedIncome > 0 && Math.abs(a.lastIncome() - expectedIncome) < 0.01,
                            "income=" + a.lastIncome() + " Pulse/t, expected=" + expectedIncome);
                    if (a.energyRule()) {
                        check("FE supplied through the generator pays field upkeep",
                                a.upkeep() > 0 && a.energyActualPaid() >= 0.999 && a.energyReport().intake() > 0,
                                a.summary());
                    }
                    a.setIntegrityFraction(1.0);
                    if (impactOnly) {
                        setConfig("adaptiveHarmonics 0");
                        impact = new ImpactAutoTest(level, gen, a, player, prefix);
                        go(17);
                    } else {
                        go(combatOnly ? 15 : visualOnly ? 12 : 14);
                    }
                } else if (in > 400) {
                    check("powered shield came online", false, a == null ? "no assembly" : a.summary());
                    go(11);
                }
            }
            case 2 -> {
                CoreAssembly a = assembly(gen);
                if (a.resonance() >= 0.999) {
                    double expected = 2 * BulwarkConfig.get(BulwarkConfig.INTEGRITY_PER_MATRIX)
                            * BulwarkConfig.get(BulwarkConfig.RESONANT_INTEGRITY)
                            * (a.energyRule() ? EnergyModel.integrityFactor(a.runningPower()) : 1.0);
                    check("dual-feed resonance grants the configured Integrity bonus",
                            Math.abs(a.maxIntegrity() - expected) < expected * 0.02,
                            String.format(Locale.ROOT, "max=%.0f expected=%.0f", a.maxIntegrity(), expected));
                    check("Pulse reserve and generator burn qualify for resonance",
                            a.feedFieldCharge() && a.feedFuel(), a.summary());
                    a.setIntegrityFraction(1.0);
                    go(3);
                } else if (in > BulwarkConfig.get(BulwarkConfig.RESONANCE_RAMP_TICKS) + 400L) {
                    check("resonance reached", false, a.summary());
                    go(3);
                }
            }
            case 3 -> {
                java.util.List<String> styles = com.en001.bulwark.content.module.PatternProjectorBlock.BUILT_IN;
                BlockPos projector = site.offset(1, -1, 0);
                if (in == 1) {
                    level.setBlock(projector, BulwarkRegistry.PATTERN_PROJECTOR.getDefaultState(), 3);
                    assembly(gen).forceRescan();
                    view();
                }
                if (in == 40) {
                    view();
                    shot("online");
                }
                for (int i = 0; i < styles.size(); i++) {
                    if (in == 60 + i * 90 && level.getBlockEntity(projector) instanceof com.en001.bulwark.content.module.PatternProjectorBlockEntity pp) {
                        pp.apply(styles.get(i), -1, 1f, 1f, 1f);
                        assembly(gen).setIntegrityFraction(1.0);
                    }
                    if (in == 60 + i * 90 + 35) {
                        shot("style_" + styles.get(i).substring(styles.get(i).indexOf(':') + 1));
                    }
                }
                if (in == 60 + styles.size() * 90) {
                    if (level.getBlockEntity(projector) instanceof com.en001.bulwark.content.module.PatternProjectorBlockEntity pp) {
                        pp.apply(styles.get(0), -1, 1f, 1f, 1f);
                    }
                    check("pattern projector joins the assembly (8 modules)", assembly(gen).moduleCount() == 8, assembly(gen).summary());
                }
                if (in >= 80 + styles.size() * 90) {
                    assembly(gen).setIntegrityFraction(1.0);
                    go(4);
                }
            }
            case 4 -> barrage(now, in);
            case 5 -> {
                CoreAssembly a = assembly(gen);
                int expected = expectedLockout(1);
                if (in == 1 && expected > 1) {
                    check("collapse takes the field down on its next tick",
                            !((BulwarkGeneratorBlockEntity) level.getBlockEntity(gen)).bulwark$isActive(), "");
                }
                if (a.state() == CoreState.COLD_START
                        || (expectedColdStart(a) == 1 && a.state().projecting())) {
                    long ticks = now - mark;
                    check("cold start begins after the configured lockout",
                            Math.abs(ticks - expected) <= 3, "ticks=" + ticks + " expected=" + expected);
                    shot("cold_start");
                    mark = now;
                    go(6);
                } else if (in > expected + 400L) {
                    check("cold start began after lockout", false, a.summary());
                    go(7);
                }
            }
            case 6 -> {
                CoreAssembly a = assembly(gen);
                int expected = expectedColdStart(a);
                if (a.state() != CoreState.COLD_START && a.state().projecting()) {
                    long ticks = now - mark + 1;
                    check("cold start uses the configured duration",
                            Math.abs(ticks - expected) <= 2, "ticks=" + ticks + " expected=" + expected);
                    double fraction = BulwarkConfig.get(BulwarkConfig.COLD_START_FRACTION);
                    check("cold start ends at the configured Integrity share",
                            Math.abs(a.integrityFraction() - fraction) < 0.03,
                            String.format(Locale.ROOT, "fraction=%.3f expected=%.3f", a.integrityFraction(), fraction));
                    go(7);
                } else if (in > expected + 400L) {
                    check("cold start finished", false, a.summary());
                    go(7);
                }
            }
            case 7 -> {
                CoreAssembly a = assembly(gen);
                if (in == 1) {
                    a.setIntegrityFraction(1.0);
                }
                if (in == 5) {
                    before = a.integrity();
                    PrimedTnt tnt = new PrimedTnt(level, site.getX() - 7.5, site.getY() + 0.1, site.getZ() + 0.5, null);
                    tnt.setFuse(30);
                    level.addFreshEntity(tnt);
                }
                if (in == 80) {
                    double drop = before - a.integrity();
                    check("explosion outside drains integrity", drop > 0, String.format(Locale.ROOT, "drop=%.1f", drop));
                    check("core and modules survive the blast", level.getBlockState(gen).is(com.en001.bulwark.registry.GeneratorRegistry.SMALL.get())
                            && level.getBlockState(gen.east()).is(BulwarkRegistry.FIELD_BUS.get()), "");
                    go(8);
                }
            }
            case 8 -> {
                CoreAssembly a = assembly(gen);
                if (in == 1) {
                    before = a.temperature() + 50;
                    a.setTemperature(before);
                }
                if (in == 41) {
                    check("exposed radiator fins cool the warmed assembly",
                            a.effectiveFinFaces() > 0 && a.temperature() < before,
                            String.format(Locale.ROOT, "temperature=%.1f to %.1f, fin faces=%.1f",
                                    before, a.temperature(), a.effectiveFinFaces()));
                    openFinFaces = a.effectiveFinFaces();
                    level.setBlock(site.offset(2, 1, -1), Blocks.STONE.defaultBlockState(), 3);
                }
                if (in == 71) {
                    check("blocking airflow reduces radiator fin effectiveness", a.effectiveFinFaces() < openFinFaces,
                            a.effectiveFinFaces() + " covered, " + openFinFaces + " exposed");
                    level.setBlock(site.offset(2, 1, -1), Blocks.AIR.defaultBlockState(), 3);
                }
                if (in == 101) {
                    check("clearing airflow restores radiator fin effectiveness",
                            Math.abs(a.effectiveFinFaces() - openFinFaces) < 0.01, "faces=" + a.effectiveFinFaces());
                    a.setTemperature(Math.max(a.temperature(), BulwarkConfig.get(BulwarkConfig.BAND_MELTDOWN)) + 40);
                    mark = now;
                }
                if (in > 101 && a.state() == CoreState.LOCKOUT) {
                    check("meltdown temperature drains integrity until the field collapses",
                            now - mark <= 120 && logged(a, "overheat", mark), "ticks=" + (now - mark) + " " + a.summary());
                    boolean recent = firstCollapseAt >= 0
                            && now - firstCollapseAt <= BulwarkConfig.get(BulwarkConfig.FATIGUE_WINDOW_TICKS);
                    int expected = expectedLockout(recent ? 2 : 1);
                    check("collapse fatigue uses the configured lockout",
                            Math.abs(a.lockoutRemaining() - expected) <= 2,
                            "lockout=" + a.lockoutRemaining() + " expected=" + expected);
                    shot("overheat_collapse");
                    go(9);
                } else if (in > 200) {
                    check("meltdown collapse", false, a.summary());
                    go(9);
                }
            }
            case 9 -> {
                if (in == 1) {
                    BlockPos u = site.offset(0, 0, 14);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, u.getX(), u.getZ());
                    unlinked = new BlockPos(u.getX(), y, u.getZ());
                    level.setBlock(unlinked, com.en001.bulwark.registry.GeneratorRegistry.SMALL.get().defaultBlockState(), 3);
                    level.setBlock(unlinked.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    ((BulwarkGeneratorBlockEntity) level.getBlockEntity(unlinked)).fuelSlot().setStackInSlot(0, new ItemStack(Items.COAL, 16));
                }
                if (in == 120) {
                    BlockEntity be = level.getBlockEntity(unlinked);
                    boolean on = be instanceof BulwarkGeneratorBlockEntity sg && sg.bulwark$isActive();
                    CoreAssembly a = assembly(unlinked);
                    check("coal-fed Small generator projects without Bulwark modules", on && a != null && a.moduleCount() == 0,
                            a == null ? "no assembly" : a.summary());
                    go(10);
                }
            }
            case 10 -> friendly(now, in);
            case 11 -> {
                if (scriptLines.isEmpty() || site == null) {
                    finish();
                } else {
                    log("script: " + scriptLines.size() + " commands");
                    go(20);
                }
            }
            case 14 -> {
                fieldLink(in);
                signalInterface(in);
            }
            case 15 -> combatAndPower(now, in);
            case 16 -> sustainedBeams(in);
            case 17 -> {
                if (impact.step(in)) {
                    go(15);
                }
            }
            case 20 -> script(in);
            case 13 -> {
                if (in == 1) {
                    player.setGameMode(GameType.CREATIVE);
                }
                if (in == 200 && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    AutoTestClient.catalogCheck(prefix + "_catalog_creative_jei");
                }
                if (in == 300 && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    AutoTestClient.closeCatalog();
                }
                if (in >= 320) {
                    go(11);
                }
            }
            case 12 -> {
                if (shadersOnly) {
                    if (shaders == null) {
                        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                            go(11);
                            return;
                        }
                        shaders = new ShaderAutoTest(level, player, visualGen != null ? visualGen : gen, prefix);
                    }
                    if (shaders.step(in)) {
                        go(11);
                    }
                    return;
                }
                if (visual == null) {
                    if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                        go(11);
                        return;
                    }
                    visual = visualGen != null ? new VisualAutoTest(level, player, visualGen, visualGen, prefix)
                            : new VisualAutoTest(level, player, gen, site, prefix);
                }
                if (visual.step(in)) {
                    go(11);
                }
            }
            default -> {
            }
        }
    }

    static void feedFixture(BlockPos pos) {
        if (pos != null) {
            var fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
            if (fe != null) {
                fe.receiveEnergy(TEST_FE_PER_TICK, false);
            }
        }
    }

    private static int expectedLockout(int recentCollapses) {
        return BulwarkMath.lockoutTicks(BulwarkConfig.get(BulwarkConfig.LOCKOUT_TICKS),
                BulwarkConfig.get(BulwarkConfig.LOCKOUT_PER_COLLAPSE_TICKS),
                BulwarkConfig.get(BulwarkConfig.LOCKOUT_MAX_TICKS), recentCollapses);
    }

    private static int expectedColdStart(CoreAssembly a) {
        var shape = a.shape().def();
        return Math.max(1, (int) Math.round(BulwarkConfig.get(BulwarkConfig.COLD_START_TICKS)
                * (shape == null ? 1.0 : shape.spool())));
    }

    private static boolean logged(CoreAssembly a, String type, long since) {
        return a.log().stream().anyMatch(entry -> entry.tick() >= since && type.equals(entry.type()));
    }

    private static void barrage(long now, long in) {
        CoreAssembly a = assembly(gen);
        if (in == 1) {
            a.setIntegrityFraction(0.35);
        } else if (in == 6) {
            check("field visibly strains at 35% Integrity", a.state() == CoreState.STRAINED, a.summary());
            shot("strained");
        } else if (in == 66) {
            a.setIntegrityFraction(0.15);
        } else if (in == 71) {
            check("field becomes critical at 15% Integrity", a.state() == CoreState.CRITICAL, a.summary());
            shot("critical");
        } else if (in == 131) {
            a.setIntegrityFraction(Math.min(0.05, 20.0 / a.maxIntegrity()));
            hitsAtStart = a.hits();
            mark = now;
            Vec3 origin = new Vec3(site.getX() - 11.5, site.getY() + 1.5, site.getZ() + 0.5);
            volley = TestBarrage.arrows(level, () -> origin, Vec3.atCenterOf(gen), 3.0, 2, 24);
        } else if (in > 131 && a.state() == CoreState.LOCKOUT) {
            TestBarrage.stop(volley);
            int hits = a.hits() - hitsAtStart;
            check("arrows hit the shield and deplete its remaining Integrity",
                    hits > 0 && a.integrity() <= 0 && logged(a, "depleted", mark), "hits=" + hits + " " + a.summary());
            shot("collapse");
            mark = now;
            firstCollapseAt = now;
            go(5);
        } else if (in > 200) {
            TestBarrage.stop(volley);
            check("field collapsed under the finite arrow volley", false, a.summary());
            go(7);
        }
    }

    private static void friendly(long now, long in) {
        CoreAssembly a = assembly(gen);
        BlockPos u2 = site.offset(-12, 0, 0);
        if (in == 1) {
            mark = 0;
            friendlyGen = u2;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(u2.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                }
            }
            level.setBlock(u2.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            level.setBlock(u2, com.en001.bulwark.registry.GeneratorRegistry.SMALL.get().defaultBlockState(), 3);
            level.setBlock(u2.south(), BulwarkRegistry.CREATIVE_FIELD_CELL.getDefaultState(), 3);
            level.setBlock(u2.north(), BulwarkRegistry.INTEGRITY_MATRIX.getDefaultState(), 3);
            level.setBlock(u2.west(), BulwarkRegistry.FREQUENCY_MODULATOR.getDefaultState(), 3);
            BlockPos mod = site.offset(2, -1, 0);
            level.setBlock(mod, BulwarkRegistry.FREQUENCY_MODULATOR.getDefaultState(), 3);
            for (BlockPos p : new BlockPos[]{u2.west(), mod}) {
                if (level.getBlockEntity(p) instanceof com.en001.bulwark.content.module.FrequencyModulatorBlockEntity f) {
                    f.setSlot(true, new ItemStack(Items.IRON_INGOT));
                    f.setSlot(false, new ItemStack(Items.REDSTONE));
                }
            }
            PassageStore.claimOwner(level.getBlockEntity(gen), player.getUUID());
            PassageStore.claimOwner(level.getBlockEntity(u2), player.getUUID());
            assembly(gen).forceRescan();
        }
        CoreAssembly b = assembly(u2);
        if (mark == 0 && in >= 100 && readyForShots(a) && readyForShots(b)) {
            check("same frequency and side on both powered cores",
                    !a.frequencyKey().isEmpty() && a.frequencyKey().equals(b.frequencyKey())
                            && player.getUUID().equals(PassageStore.owner(level.getBlockEntity(gen)))
                            && player.getUUID().equals(PassageStore.owner(level.getBlockEntity(u2))),
                    a.frequencyKey() + " / " + b.frequencyKey());
            a.setIntegrityFraction(1.0);
            before = a.integrity();
            hitsAtStart = a.friendlyPasses();
            Vec3 from = new Vec3(u2.getX() + 0.5, u2.getY() + 1.5, u2.getZ() + 0.5);
            volley = TestBarrage.arrows(level, player, () -> from, Vec3.atCenterOf(gen), 3.0, 1, 20);
            mark = now;
        }
        if (mark > 0 && now - mark == 100) {
            int passed = a.friendlyPasses() - hitsAtStart;
            check("friendly fire from a same-frequency field passes without damage",
                    passed >= 15 && a.integrity() >= before - 1.0,
                    String.format(Locale.ROOT, "passed=%d integrity %.0f -> %.0f", passed, before, a.integrity()));
            go(15);
        } else if (in > 1200) {
            check("both fields came online for the frequency test", false,
                    "main=" + (a == null ? "missing" : a.summary()) + " second=" + (b == null ? "missing" : b.summary()));
            go(11);
        }
    }

    private static boolean readyForShots(CoreAssembly a) {
        return a != null && a.state().projecting() && a.state() != CoreState.COLD_START && a.coldStartRemaining() == 0;
    }

    private static void combatAndPower(long now, long in) throws ReflectiveOperationException {
        CoreAssembly a = assembly(gen);
        if (in <= 72 || mark < 0) {
            feedFixture(gen);
        }
        if (in == 1) {
            if (friendlyGen != null) {
                level.setBlock(friendlyGen, Blocks.AIR.defaultBlockState(), 3);
            }
            PassageStore.claimOwner(level.getBlockEntity(gen), player.getUUID());
            level.setBlock(site.offset(4, 0, 0), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(site.offset(2, 0, -1), Blocks.AIR.defaultBlockState(), 3);
            a.setIntegrityFraction(1);
            level.setBlock(site.offset(2, 0, -1), com.en001.bulwark.registry.ArchitectRegistry.FIELD_ANALYZER.getDefaultState(), 3);
            mark = now;
            brownoutIntegrityTick = 0;
        }
        if (in == 12) {
            before = a.integrity();
            var ray = laserRay();
            BlockHitResult normal = level.clip(ray);
            BlockHitResult stopped = com.en001.bulwark.field.CecLaser.stopAtShields(level, ray, normal, 1501);
            check("Energy Cannons compatibility clips the beam at the raised shell",
                    stopped != normal && stopped.getLocation().distanceTo(ray.getFrom()) < normal.getLocation().distanceTo(ray.getFrom()),
                    stopped.getLocation().toString());
            com.en001.bulwark.field.CecLaser.stopAtShields(level, ray, normal, 1501);
        }
        if (in == 20) {
            var hits = a.log().stream().filter(e -> e.tick() >= mark && "beam".equals(e.source())
                    && "create_bulwark:energy".equals(e.type())).toList();
            check("first beam batch damages integrity once, even after the beam stops firing",
                    hits.size() == 1 && hits.getFirst().damage() > 0 && a.integrity() < before,
                    "beam events=" + hits + ", integrity=" + before + " -> " + a.integrity());
            a.setPulseFraction(1.0);
            shotsBefore = a.payableOutboundShots(now);
            check("missile rack accepts the HE round and fires", fireRackMissile(), "affordable before=" + shotsBefore);
        }
        if (in == 44) {
            long paid = a.log().stream().filter(e -> e.tick() >= mark && "outward_paid".equals(e.type())
                    && e.source().startsWith("cbc_enhanced_shells:")).count();
            check("owned missile rack shot pays once and lowers the affordable readout with its dynamo stopped",
                    paid == 1 && a.outboundPaid() == 1 && a.outboundSpent() > 0 && a.payableOutboundShots(now) == shotsBefore - 1,
                    "paid=" + paid + ", Pulse spent=" + a.outboundSpent() + ", reserve=" + shotsBefore + " -> " + a.payableOutboundShots(now));
            a.setPulseFraction(0);
            mark = now;
            check("missile rack fires with the field's Pulse empty", fireRackMissile(), "");
        }
        if (in == 72) {
            check("unfunded launch is rejected while the shield stays up",
                    readyForShots(a) && logged(a, "outward_unpaid", mark) && a.outboundDenied() == 1, a.summary());
            a.setIntegrityFraction(1.0);
        }
        if (in > 72 && mark > 0 && a.energyActualPaid() < 0.999) {
            if (brownoutIntegrityTick == 0) {
                check("running shield survives the first unfunded FE tick",
                        readyForShots(a), a.summary());
                brownoutIntegrityTick = (int) in;
                brownoutFraction = a.integrityFraction();
            }
            if (in - brownoutIntegrityTick >= BulwarkConfig.get(BulwarkConfig.ENERGY_STARVE_GRACE_TICKS) + 20) {
                check("sustained FE shortage wears integrity down gradually",
                        readyForShots(a) && a.integrityFraction() < brownoutFraction && a.integrityFraction() > 0,
                        "fraction=" + brownoutFraction + " -> " + a.integrityFraction() + " " + a.summary());
                mark = -now;
            }
        }
        if (mark < 0 && now + mark >= 20) {
            check("restored FE stabilizes the same live field", readyForShots(a) && a.energyActualPaid() >= 0.999, a.summary());
            go(16);
        } else if (in > 1600) {
            check("test reaches and recovers from FE starvation", false, a.summary());
            go(11);
        }
    }

    private static net.minecraft.world.level.ClipContext laserRay() {
        Vec3 target = Vec3.atCenterOf(gen).add(0, 1, 0);
        return new net.minecraft.world.level.ClipContext(target.add(-11.5, 0, 0), target,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player);
    }

    private static void sustainedBeams(long in) throws ReflectiveOperationException {
        CoreAssembly a = assembly(gen);
        feedFixture(gen);
        if (in == 1) {
            for (int i = 2; i <= 5; i++) {
                if (i > 2) {
                    level.setBlock(site.offset(i, 0, 0), BulwarkRegistry.FIELD_BUS.getDefaultState(), 3);
                }
                if (i > 2) {
                    level.setBlock(site.offset(i, 0, -1), BulwarkRegistry.RADIATOR_FINS.getDefaultState(), 3);
                }
                level.setBlock(site.offset(i, 1, 1), BulwarkRegistry.RADIATOR_FINS.getDefaultState(), 3);
                level.setBlock(site.offset(i, 0, 0), BulwarkRegistry.FIELD_BUS.get().getStateForPlacementAt(level, site.offset(i, 0, 0)), 3);
            }
            a.forceRescan();
        }
        if (in == 40) {
            a.setIntegrityFraction(1);
            before = a.integrity();
            openFinFaces = a.temperature();
        }
        if (in >= 41 && in < 441) {
            var ray = laserRay();
            BlockHitResult block = level.clip(ray);
            com.en001.bulwark.field.CecLaser.stopAtShields(level, ray, block, 1501);
            if (in >= 241) {
                com.en001.bulwark.field.CecLaser.stopAtShields(level, ray, block, 1502);
            }
        }
        if (in == 240) {
            check("powered radiator bank holds one beam for 10 seconds while the coils heat up",
                    readyForShots(a) && a.integrity() >= before * 0.985 && a.temperature() > openFinFaces + 10,
                    "integrity=" + before + " -> " + a.integrity() + ", heat=" + openFinFaces + " -> " + a.temperature()
                            + ", effective fins=" + a.effectiveFinFaces());
        }
        if (in == 445) {
            check("two beams wear down that same powered radiator build",
                    a.integrity() < before * 0.8 || !readyForShots(a),
                    "integrity=" + before + " -> " + a.integrity() + ", temperature=" + a.temperature());
            if (impactOnly && impact != null) {
                impact.checkBlasts();
            }
            go(11);
        }
    }

    private static boolean fireRackMissile() throws ReflectiveOperationException {
        var missile = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_enhanced_shells", "small_missile_he_mk1"));
        if (missile == Items.AIR) {
            return false;
        }
        var inventory = new net.neoforged.neoforge.items.ItemStackHandler(16);
        inventory.setStackInSlot(0, new ItemStack(missile));
        Class<?> rack = Class.forName("com.example.cbcenhancedshells.rack.MissileRackBlockEntity");
        var fire = rack.getMethod("fireNext", ServerLevel.class, net.neoforged.neoforge.items.ItemStackHandler.class,
                Direction.class, java.util.function.UnaryOperator.class, java.util.UUID.class);
        Vec3 origin = Vec3.atCenterOf(gen).add(0, 2.75, 0);
        java.util.function.UnaryOperator<Vec3> placement = origin::add;
        return (boolean) fire.invoke(null, level, inventory, Direction.WEST, placement, player.getUUID());
    }

    private static void script(long in) {
        while (scriptNext < scriptLines.size() && scriptLines.get(scriptNext).at() <= in) {
            String cmd = scriptLines.get(scriptNext++).cmd()
                    .replace("{x}", "" + site.getX()).replace("{y}", "" + site.getY()).replace("{z}", "" + site.getZ())
                    .replace("{gx}", "" + gen.getX()).replace("{gy}", "" + gen.getY()).replace("{gz}", "" + gen.getZ());
            if (cmd.startsWith("#shot ")) {
                shot(cmd.substring(6).trim());
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    AutoTestClient.shotIn(0, prefix + "_" + cmd.substring(6).trim());
                }
                continue;
            }
            if (cmd.startsWith("#log ")) {
                log("script note: " + cmd.substring(5).trim());
                continue;
            }
            if (cmd.startsWith("#open-analyzer ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                String[] o = cmd.substring(15).trim().split("\\s+");
                BlockPos at = site.offset(Integer.parseInt(o[0]), Integer.parseInt(o[1]), Integer.parseInt(o[2]));
                boolean advanced = o.length > 3 && "advanced".equals(o[3]);
                AutoTestClient.post(() -> {
                    com.en001.bulwark.client.screen.ClientScreens.openAnalyzer(at);
                    if (advanced) {
                        var screen = net.minecraft.client.Minecraft.getInstance().screen;
                        if (screen != null) {
                            int top = (screen.height - Math.min(252, screen.height - 12)) / 2;
                            screen.mouseClicked(screen.width / 2.0 + 20, top + 34, 0);
                        }
                    }
                });
                log("script: opened the Field Analyzer at " + at.toShortString());
                continue;
            }
            if (cmd.startsWith("#open-architect ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                String[] o = cmd.substring(16).trim().split("\\s+");
                BlockPos at = site.offset(Integer.parseInt(o[0]), Integer.parseInt(o[1]), Integer.parseInt(o[2]));
                int layout = o.length > 3 ? Integer.parseInt(o[3]) : -1;
                AutoTestClient.post(() -> com.en001.bulwark.client.screen.ClientScreens.openArchitectOverview(at, layout));
                log("script: opened the Architect's Table at " + at.toShortString());
                continue;
            }
            if (cmd.startsWith("#overview-layout ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                int layout = Integer.parseInt(cmd.substring(17).trim());
                AutoTestClient.post(() -> com.en001.bulwark.client.screen.ClientScreens.overviewLayout(layout));
                continue;
            }
            if (cmd.startsWith("#packs ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                AutoTestClient.packs(cmd.substring(7).trim());
                log("script: prototype packs " + cmd.substring(7).trim());
                continue;
            }
            if (cmd.startsWith("#window ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                String[] o = cmd.substring(8).trim().split("\\s+");
                int w = Integer.parseInt(o[0]), h = Integer.parseInt(o[1]);
                AutoTestClient.post(() -> net.minecraft.client.Minecraft.getInstance().getWindow().setWindowed(w, h));
                continue;
            }
            if (cmd.startsWith("#shield-render ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                AutoTestClient.shieldRender(cmd.substring("#shield-render ".length()).trim());
                continue;
            }
            if (cmd.startsWith("#shader-pack ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                AutoTestClient.shaderPack(cmd.substring("#shader-pack ".length()).trim());
                continue;
            }
            if (cmd.startsWith("#measure ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                String[] measurement = cmd.substring("#measure ".length()).trim().split("\\s+", 2);
                AutoTestClient.measure(measurement[1], Integer.parseInt(measurement[0]), null);
                continue;
            }
            if (cmd.startsWith("#client-event ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                String name = cmd.substring(14).trim();
                byte ev = switch (name) {
                    case "collapse" -> com.en001.bulwark.network.FieldEventPayload.COLLAPSE;
                    case "online" -> com.en001.bulwark.network.FieldEventPayload.ONLINE;
                    case "friendly" -> com.en001.bulwark.network.FieldEventPayload.FRIENDLY;
                    default -> com.en001.bulwark.network.FieldEventPayload.HIT;
                };
                BlockPos core = gen;
                AutoTestClient.post(() -> com.en001.bulwark.client.visual.ClientFieldEvents.on(new com.en001.bulwark.network.FieldEventPayload(
                        core, ev, "create_bulwark:kinetic", 10f, 0f, 4f, 4f, 0f, 0f, 1f, (byte) 0)));
                log("script: client event " + name);
                continue;
            }
            if (cmd.startsWith("#hud ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                boolean hide = cmd.substring(5).trim().equals("off");
                AutoTestClient.post(() -> net.minecraft.client.Minecraft.getInstance().options.hideGui = hide);
                continue;
            }
            if (cmd.startsWith("#gui-scale ") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                AutoTestClient.guiScale(Integer.parseInt(cmd.substring(11).trim()));
                continue;
            }
            if (cmd.equals("#close-screen") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                AutoTestClient.post(() -> net.minecraft.client.Minecraft.getInstance().setScreen(null));
                continue;
            }
            if (cmd.startsWith("#")) {
                scriptDirective(cmd.substring(1).trim(), in);
                continue;
            }
            log("script t=" + in + " > /" + cmd);
            LAST_OUT.clear();
            var out = new net.minecraft.commands.CommandSource() {
                @Override
                public void sendSystemMessage(net.minecraft.network.chat.Component c) {
                    LAST_OUT.add(c.getString());
                    log("script   < " + c.getString());
                }

                @Override
                public boolean acceptsSuccess() {
                    return true;
                }

                @Override
                public boolean acceptsFailure() {
                    return true;
                }

                @Override
                public boolean shouldInformAdmins() {
                    return false;
                }
            };
            var src = player.createCommandSourceStack().withPermission(4).withSource(out);
            level.getServer().getCommands().performPrefixedCommand(src, cmd);
        }
        if (scriptNext >= scriptLines.size() && in > scriptLines.getLast().at() + 40L) {
            finish();
        }
    }

    private static void scriptDirective(String d, long in) {
        String[] w = d.split("\\s+", 2);
        String arg = w.length > 1 ? w[1].trim() : "";
        switch (w[0]) {
            case "feed-rig" -> feedScriptRig = arg.equals("on");
            case "reset-counters" -> com.en001.bulwark.core.FieldMetrics.reset();
            case "counters" -> log("script counters t=" + in + " " + com.en001.bulwark.core.FieldMetrics.snapshot());
            case "expect", "expect-not" -> {
                java.util.regex.Pattern re = java.util.regex.Pattern.compile(arg);
                boolean any = LAST_OUT.stream().anyMatch(l -> re.matcher(l).find());
                boolean ok = w[0].equals("expect") == any;
                check((w[0].equals("expect") ? "output matches " : "output does not match ") + arg, ok,
                        LAST_OUT.isEmpty() ? "(no output)" : String.join(" / ", LAST_OUT));
            }
            case "expect-counter" -> {
                String[] a = arg.split("\\s+");
                long v = com.en001.bulwark.core.FieldMetrics.get(a[0]), n = Long.parseLong(a[2]);
                boolean ok = switch (a[1]) {
                    case ">=" -> v >= n;
                    case "<=" -> v <= n;
                    case ">" -> v > n;
                    case "<" -> v < n;
                    default -> v == n;
                };
                check("counter " + arg, ok, a[0] + "=" + v);
            }
            case "set-max-input" -> {
                if (savedMaxInput < 0) {
                    savedMaxInput = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.ENERGY_MAX_INPUT);
                }
                com.en001.bulwark.BulwarkConfig.ENERGY_MAX_INPUT.set(Integer.parseInt(arg));
                log("script: FE intake limited to " + arg + " FE/t (was " + savedMaxInput + ")");
            }
            case "set-config" -> setConfig(arg);
            case "expect-value" -> expectValue(arg);
            case "api-cancel" -> {
                apiListen();
                apiCancel = "on".equalsIgnoreCase(arg.trim());
                log("script: API test listener cancels damage: " + apiCancel);
            }
            case "api-listen" -> apiListen();
            case "remember" -> remember(arg);
            case "delta" -> {
                String[] a = arg.trim().split("\\s+");
                Double x = a.length < 3 ? null : REMEMBERED.get(a[1]), y = a.length < 3 ? null : REMEMBERED.get(a[2]);
                if (x != null && y != null) {
                    REMEMBERED.put(a[0], x - y);
                }
                log("script: delta " + (a.length > 0 ? a[0] : "?") + " = " + (x != null && y != null ? x - y : null));
            }
            case "expect-more" -> {
                String[] a = arg.trim().split("\\s+");
                Double x = a.length < 2 ? null : REMEMBERED.get(a[0]), y = a.length < 2 ? null : REMEMBERED.get(a[1]);
                check("remembered " + arg.trim() + " (a > b)", x != null && y != null && x > y, "a=" + x + " b=" + y);
            }
            case "ship-spin" -> shipSpin(arg);
            case "set-motor" -> {
                if (level.getBlockEntity(site.offset(4, 0, 0)) instanceof CreativeMotorBlockEntity m) {
                    m.generatedSpeed.setValue(Integer.parseInt(arg));
                    log("script: rig motor set to " + arg + " RPM");
                } else {
                    log("script: no creative motor at the rig");
                }
            }
            default -> log("script: unknown directive #" + d);
        }
    }

    private static void shipSpin(String arg) {
        try {
            String[] a = arg.trim().split("\s+");
            net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atCenterOf(site.offset(Integer.parseInt(a[0]),
                    Integer.parseInt(a[1]), Integer.parseInt(a[2])));
            net.minecraft.world.level.block.entity.BlockEntity best = null;
            double bestD = 64 * 64;
            for (net.minecraft.world.level.block.entity.BlockEntity be : com.en001.bulwark.core.CoreRegistry.in(level)) {
                double d = com.en001.bulwark.util.WorldPos.of(level, net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos())).distanceToSqr(at);
                if (d < bestD) {
                    bestD = d;
                    best = be;
                }
            }
            Object ship = best == null ? null : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getContaining(best);
            if (!(ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel sub)) {
                log("script: #ship-spin found no ship core near " + at);
                return;
            }
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(sub);
            body.addLinearAndAngularVelocity(new org.joml.Vector3d(),
                    new org.joml.Vector3d(Double.parseDouble(a[3]), Double.parseDouble(a[4]), Double.parseDouble(a[5])));
            log("script: ship of core " + best.getBlockPos().toShortString() + " spun by (" + a[3] + ", " + a[4] + ", " + a[5] + "); now "
                    + body.getAngularVelocity());
        } catch (Throwable t) {
            log("script: #ship-spin failed: " + t);
        }
    }

    private static boolean apiListening, apiCancel;

    private static void apiListen() {
        if (apiListening) {
            return;
        }
        apiListening = true;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((com.en001.bulwark.api.ShieldDamageEvent e) -> {
            com.en001.bulwark.core.FieldMetrics.inc("api:damage");
            if (phase == 20 && apiCancel) {
                e.setCanceled(true);
                com.en001.bulwark.core.FieldMetrics.inc("api:cancelled");
            }
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((com.en001.bulwark.api.ShieldStateChangeEvent e) -> com.en001.bulwark.core.FieldMetrics.inc("api:state"));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((com.en001.bulwark.api.ShieldPassEvent e) -> com.en001.bulwark.core.FieldMetrics.inc("api:pass"));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((com.en001.bulwark.api.BreachEvent e) -> com.en001.bulwark.core.FieldMetrics.inc("api:breach"));
        log("script: API test listener registered");
    }

    private static final java.util.Map<String, Double> REMEMBERED = new java.util.HashMap<>();

    private static Double firstNumber(String regex) {
        java.util.regex.Pattern re = java.util.regex.Pattern.compile(regex);
        for (String l : LAST_OUT) {
            java.util.regex.Matcher m = re.matcher(l);
            if (m.find() && m.groupCount() >= 1) {
                try {
                    return Double.parseDouble(m.group(1).replace(",", ""));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static void remember(String arg) {
        String[] a = arg.trim().split("\s+", 2);
        Double v = a.length < 2 ? null : firstNumber(a[1]);
        if (v != null) {
            REMEMBERED.put(a[0], v);
        }
        log("script: remember " + a[0] + " = " + v);
    }

    private static void expectValue(String arg) {
        String[] a = arg.trim().split("\s+", 3);
        if (a.length < 3) {
            log("script: #expect-value needs <op> <number> <regex>");
            return;
        }
        Double v = firstNumber(a[2]);
        Double n = a[1].startsWith("$") ? REMEMBERED.get(a[1].substring(1)) : Double.valueOf(a[1]);
        boolean ok = v != null && n != null && switch (a[0]) {
            case ">=" -> v >= n;
            case "<=" -> v <= n;
            case ">" -> v > n;
            case "<" -> v < n;
            default -> Math.abs(v - n) < 1.0e-6;
        };
        check("value " + a[2] + " " + a[0] + " " + a[1], ok, "value=" + v + " against " + n);
    }

    private static final java.util.Map<net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>, Object> SAVED_CONFIG = new java.util.LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    private static void setConfig(String arg) {
        String[] a = arg.split("\\s+", 2);
        if (a.length < 2) {
            log("script: #set-config needs a name and a value");
            return;
        }
        try {
            for (java.lang.reflect.Field f : com.en001.bulwark.BulwarkConfig.class.getFields()) {
                if (!(f.get(null) instanceof net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?> cv)) {
                    continue;
                }
                java.util.List<String> path = cv.getPath();
                if (path.isEmpty() || !path.get(path.size() - 1).equals(a[0])) {
                    continue;
                }
                SAVED_CONFIG.putIfAbsent(cv, cv.get());
                Object v;
                if (cv instanceof net.neoforged.neoforge.common.ModConfigSpec.DoubleValue dv) {
                    dv.set(Double.parseDouble(a[1]));
                    v = dv.get();
                } else if (cv instanceof net.neoforged.neoforge.common.ModConfigSpec.IntValue iv) {
                    iv.set(Integer.parseInt(a[1]));
                    v = iv.get();
                } else if (cv instanceof net.neoforged.neoforge.common.ModConfigSpec.BooleanValue bv) {
                    bv.set(Boolean.parseBoolean(a[1]));
                    v = bv.get();
                } else {
                    ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<String>) cv).set(a[1]);
                    v = cv.get();
                }
                log("script: config " + String.join(".", path) + " = " + v + " (in memory, restored at the end)");
                return;
            }
            log("script: unknown config value " + a[0]);
        } catch (Throwable t) {
            log("script: #set-config failed: " + t);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void restoreConfig() {
        for (var e : SAVED_CONFIG.entrySet()) {
            ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue) e.getKey()).set(e.getValue());
            log("script: config " + String.join(".", e.getKey().getPath()) + " restored to " + e.getValue());
        }
        SAVED_CONFIG.clear();
        if (savedMaxInput >= 0) {
            com.en001.bulwark.BulwarkConfig.ENERGY_MAX_INPUT.set(savedMaxInput);
            log("script: FE intake limit restored to " + savedMaxInput);
            savedMaxInput = -1;
        }
    }

    private static void signalInterface(long in) {
        BlockPos signal = site.offset(2, 1, 0);
        BlockPos button = signal.above();
        CoreAssembly core = assembly(gen);
        switch ((int) in) {
            case 1 -> level.setBlock(button, Blocks.STONE_BUTTON.defaultBlockState()
                    .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR), 3);
            case 2, 55, 88 -> pressFixtureButton(button);
            case 10 -> check("Signal Interface level mode holds standby while powered",
                    core.state() == CoreState.STANDBY, core.summary());
            case 42 -> check("Signal Interface level mode releases standby with the button",
                    core.state().projecting(), core.summary());
            case 44 -> level.setBlock(gen.below(), Blocks.STONE.defaultBlockState(), 3);
            case 50 -> useSignalInterface(signal, true);
            case 81 -> check("button enables projection without a constant signal",
                    !level.hasNeighborSignal(gen) && !level.getBlockState(button).getValue(BlockStateProperties.POWERED)
                            && core.state().projecting(), core.summary());
            case 115 -> {
                check("next button press holds standby after release",
                        !level.hasNeighborSignal(gen) && !level.getBlockState(button).getValue(BlockStateProperties.POWERED)
                                && core.state() == CoreState.STANDBY, core.summary());
                useSignalInterface(signal, false);
            }
            case 130 -> {
                check("direct use re-enables the field without constant redstone",
                        !level.hasNeighborSignal(gen) && core.state().projecting(), core.summary());
                level.setBlock(gen.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                useSignalInterface(signal, true);
                level.setBlock(button, Blocks.AIR.defaultBlockState(), 3);
                go(2);
            }
            default -> {
            }
        }
    }

    private static void fieldLink(long in) {
        BlockPos linkPos = site.offset(-4, 0, -4);
        BlockPos txPos = site.offset(-4, 1, -2);
        var link = com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(level, linkPos,
                com.simibubi.create.content.redstone.link.LinkBehaviour.TYPE);
        var fieldLink = level.getBlockEntity(linkPos) instanceof com.en001.bulwark.content.link.FieldLinkBlockEntity f ? f : null;
        ItemStack itemA = new ItemStack(Items.REDSTONE);
        ItemStack itemB = new ItemStack(Items.GLOWSTONE_DUST);
        switch ((int) in) {
            case 1 -> {
                level.setBlock(linkPos, com.en001.bulwark.registry.IoRegistry.FIELD_LINK.getDefaultState()
                        .setValue(com.en001.bulwark.content.link.FieldLinkBlock.FACING, Direction.SOUTH), 3);
                level.setBlock(txPos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                level.setBlock(txPos, AllBlocks.REDSTONE_LINK.getDefaultState()
                        .setValue(com.simibubi.create.content.redstone.link.RedstoneLinkBlock.FACING, Direction.UP), 3);
            }
            case 3 -> {
                check("freshly placed Field Link has its frequency slots on the server", link != null,
                        fieldLink == null ? "no block entity" : "hasLink=" + fieldLink.hasLink());
                if (link == null) {
                    return;
                }
                Vec3 first = Vec3.atLowerCornerOf(linkPos).add(5.5 / 16, 10.5 / 16, 1.0);
                Vec3 second = Vec3.atLowerCornerOf(linkPos).add(10.5 / 16, 10.5 / 16, 1.0);
                check("Field Link front-face clicks reach the slot under them",
                        link.testHit(true, first) && !link.testHit(false, first) && link.testHit(false, second)
                                && !link.testHit(true, second), "first=" + first + " second=" + second);
                link.setFrequency(true, itemA);
                link.setFrequency(false, itemB);
                var tx = com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(level, txPos,
                        com.simibubi.create.content.redstone.link.LinkBehaviour.TYPE);
                if (tx != null) {
                    tx.setFrequency(true, itemA);
                    tx.setFrequency(false, itemB);
                }
                level.scheduleTick(txPos, level.getBlockState(txPos).getBlock(), 1);
            }
            case 8 -> check("Field Link receives a Redstone Link on the same two items",
                    fieldLink != null && fieldLink.strength() == 15, fieldLink == null ? "no block entity" : "strength=" + fieldLink.strength());
            case 9 -> {
                if (link != null) {
                    link.setFrequency(false, new ItemStack(Items.SUGAR));
                }
            }
            case 12 -> check("Field Link on a different frequency hears nothing",
                    fieldLink != null && fieldLink.strength() == 0, fieldLink == null ? "no block entity" : "strength=" + fieldLink.strength());
            case 13 -> {
                if (link != null) {
                    link.setFrequency(false, itemB);
                }
            }
            case 16 -> check("Field Link hears again after its frequency is set back",
                    fieldLink != null && fieldLink.strength() == 15, fieldLink == null ? "no block entity" : "strength=" + fieldLink.strength());
            case 17 -> level.setBlock(linkPos, Blocks.AIR.defaultBlockState(), 3);
            case 18 -> {
                var key = com.simibubi.create.Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level).entrySet().stream()
                        .filter(e -> e.getKey().getFirst().getStack().is(Items.REDSTONE)
                                && e.getKey().getSecond().getStack().is(Items.GLOWSTONE_DUST))
                        .findFirst();
                boolean stale = key.isPresent() && key.get().getValue().stream()
                        .anyMatch(l -> linkPos.equals(l.getLocation()));
                check("removed Field Link leaves the Redstone Link network", !stale,
                        key.map(e -> e.getValue().size() + " members").orElse("network empty"));
                level.setBlock(txPos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(txPos.below(), Blocks.STONE.defaultBlockState(), 3);
            }
            default -> {
            }
        }
    }

    private static void pressFixtureButton(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof net.minecraft.world.level.block.ButtonBlock button) {
            button.press(state, level, pos, player);
        }
    }

    private static void useSignalInterface(BlockPos pos, boolean sneak) {
        boolean old = player.isShiftKeyDown();
        player.setShiftKeyDown(sneak);
        try {
            level.getBlockState(pos).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        } finally {
            player.setShiftKeyDown(old);
        }
    }

    private static void build() {
        BlockPos p = player.blockPosition().offset(18, 0, 0).offset(buildOffset);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        site = new BlockPos(p.getX(), y, p.getZ());
        for (int dx = -16; dx <= 6; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                for (int dy = 0; dy <= 8; dy++) {
                    level.setBlock(site.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
                level.setBlock(site.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        gen = site;
        level.setBlock(site.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        level.setBlock(gen, com.en001.bulwark.registry.GeneratorRegistry.SMALL.get().defaultBlockState(), 3);
        level.setBlock(site.offset(1, 0, 0), BulwarkRegistry.FIELD_BUS.getDefaultState(), 3);
        level.setBlock(site.offset(2, 0, 0), BulwarkRegistry.FIELD_BUS.getDefaultState(), 3);
        level.setBlock(site.offset(1, 0, 1), BulwarkRegistry.INTEGRITY_MATRIX.getDefaultState(), 3);
        level.setBlock(site.offset(1, 0, -1), BulwarkRegistry.INTEGRITY_MATRIX.getDefaultState(), 3);
        level.setBlock(site.offset(2, 0, 1), BulwarkRegistry.REGENERATOR_COIL.getDefaultState(), 3);
        level.setBlock(site.offset(2, 0, -1), BulwarkRegistry.RADIATOR_FINS.getDefaultState(), 3);
        level.setBlock(site.offset(1, 1, 0), BulwarkRegistry.FLYWHEEL_CAPACITOR.getDefaultState().setValue(FlywheelCapacitorBlock.CHARGE, 0), 3);
        level.setBlock(site.offset(2, 1, 0), BulwarkRegistry.SIGNAL_INTERFACE.getDefaultState(), 3);
        level.setBlock(site.offset(3, 0, 0), BulwarkRegistry.FIELD_DYNAMO.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X), 3);
        BlockState motor = AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.WEST);
        level.setBlock(site.offset(4, 0, 0), motor, 3);
        if (level.getBlockEntity(site.offset(4, 0, 0)) instanceof CreativeMotorBlockEntity m) {
            m.generatedSpeed.setValue(DYNAMO_RPM);
        }
        for (int dx = 1; dx <= 2; dx++) {
            BlockPos b = site.offset(dx, 0, 0);
            level.setBlock(b, BulwarkRegistry.FIELD_BUS.get().getStateForPlacementAt(level, b), 3);
        }
        log("rig built at " + site.toShortString());
    }

    private static void view() {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        level.setDayTime(6000);
        level.setWeatherParameters(12000, 0, false, false);
        Vec3 eye = new Vec3(site.getX() - 7.5, site.getY() + 3.0, site.getZ() + 4.5);
        Vec3 t = Vec3.atCenterOf(gen);
        double dx = t.x - eye.x;
        double dy = t.y - (eye.y + player.getEyeHeight());
        double dz = t.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        player.teleportTo(level, eye.x, eye.y, eye.z, Set.of(), yaw, pitch);
    }

    private static CoreAssembly assembly(BlockPos p) {
        return p != null && level.getBlockEntity(p) instanceof BulwarkCoreHolder h ? h.bulwark$assembly() : null;
    }

    private static void go(int next) {
        phase = next;
        phaseStart = level.getGameTime();
    }

    private static void shot(String name) {
        Bulwark.LOG.info(TAG + "SHOT " + name);
    }

    private static void log(String msg) {
        Bulwark.LOG.info(TAG + msg);
    }

    static void check(String name, boolean ok, String detail) {
        String line = (ok ? "PASS " : "FAIL ") + name + (detail == null || detail.isEmpty() ? "" : " | " + detail);
        if (ok) {
            pass++;
        } else {
            fail++;
        }
        RESULTS.add(line);
        Bulwark.LOG.info(TAG + line);
    }

    private static void finish() {
        phase = 100;
        feedScriptRig = false;
        apiCancel = false;
        TestBarrage.stop(volley);
        volley = null;
        restoreConfig();
        String summary = "AUTOTEST DONE pass=" + pass + " fail=" + fail;
        RESULTS.add(summary);
        Bulwark.LOG.info(TAG + summary);
        try {
            Path out = FMLPaths.GAMEDIR.get().resolve("logs").resolve("create_bulwark_autotest.txt");
            Files.write(out, RESULTS, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Bulwark.LOG.warn(TAG + "could not write results file", e);
        }
    }
}
