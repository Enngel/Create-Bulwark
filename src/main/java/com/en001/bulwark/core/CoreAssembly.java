package com.en001.bulwark.core;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.FlywheelCapacitorBlock;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.content.dynamo.FieldDynamoBlockEntity;
import com.en001.bulwark.damage.DamagePipeline;
import com.en001.bulwark.field.ShieldSizing;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeServer;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class CoreAssembly {
    public enum HitOutcome {PASS, LEAK, TURN_BACK}

    public record LogEntry(long tick, String type, float damage, boolean leaked, int sector, String source) {
        public LogEntry(long tick, String type, float damage, boolean leaked) {
            this(tick, type, damage, leaked, -1, "");
        }

    }

    private double prevStateFactor = Double.NaN;

    private record IntegrityBreakdown(double matrices, double resonance, double crystals, double heat, double type,
                                      double power) {
        double total() {
            return matrices * resonance * crystals * heat * type * power;
        }
    }

    private double integrity;
    private double fcStored;
    private double temperature = Double.NaN;
    private int lockoutTicks;
    private static final double MAX_HIT = 1.0e9;
    private static final int MAX_SAVED_WAIT = 72_000;
    private long rescuedAt = Long.MIN_VALUE / 2;
    private int coldStartTicks;
    private int transitTicks;
    private byte lastCollapseReason;
    private long[] collapseTimes = new long[0];
    private long lastHitTick = Long.MIN_VALUE / 2;
    private final PerkState perkState = new PerkState();
    private final PerkCues perkCues = new PerkCues();
    private boolean regenerating;
    private boolean fizzle;
    private String harmonicType = "";
    private long harmonicTick = Long.MIN_VALUE / 2;

    public boolean fizzling() {
        return fizzle;
    }

    private boolean softCollapse(ServerLevel level, BlockEntity be, long now, double dmg) {
        if (!BulwarkConfig.get(BulwarkConfig.SOFT_COLLAPSE) || fizzle || maxIntegrity <= 0) {
            return false;
        }
        fizzle = true;
        integrity = maxIntegrity * BulwarkConfig.get(BulwarkConfig.SOFT_COLLAPSE_SHARE);
        regenerating = false;
        com.en001.bulwark.core.FieldMetrics.inc("fizzle:start");
        record(now, "fizzle_start", (float) dmg, true);
        sync(level, be.getBlockPos(), now, true);
        return true;
    }
    private static final double RECHARGE_ANNOUNCE_BELOW = 0.85;
    private boolean rechargeAnnounced;
    private ServerLevel regenLevel;
    private BlockPos regenPos;
    private int regenDelayOverride;
    private double resonance;
    private String previewStyle = "";
    private long previewUntil = Long.MIN_VALUE;

    private final ShapeServer shape = new ShapeServer();

    private final List<BlockPos> dynamos = new ArrayList<>();
    private final List<BlockPos> capacitors = new ArrayList<>();
    private final List<BlockPos> interfaces = new ArrayList<>();
    private final List<BlockPos> relays = new ArrayList<>();
    private final List<BlockPos> sensors = new ArrayList<>();
    private final SectorModel sectors = new SectorModel();
    private double[] pendingSectorFill;
    private int pendingSectorDown;
    private net.minecraft.core.Direction lensAim;
    private int focusSector = -1;
    private int lastSector = -1;
    private int gateMask;
    private BlockPos sharedWith;
    private double power = 1.0;
    private FieldConfig config = new FieldConfig();
    private ConfigMerge.TypeLock typeLock;
    private BlockPos lensPos, projectorPos, tablePos;
    private int loadedSchema;
    public static final int SCHEMA = 2;
    private Tuning tuning = Tuning.BALANCED;
    private double pendingRepelFc;
    private int lockMask;
    private double repelPower = 1.0;
    private double linkPower = Double.NaN;
    private double energyFunded = 1.0;
    private double energyActualPaid = 1.0;
    private int energyShortTicks;
    private double lastUpkeep;
    private double extrasUpkeep = 1.0;
    private int passageExtras;
    private double lastSupply = -1;
    private int linkGates;
    private String frequencyKey = "";
    private String styleId = "";
    private int styleColor = -1;
    private float styleOpacity = 1f, styleSpeed = 1f, styleScale = 1f;
    private Vec3 hitLocal = Vec3.ZERO, hitNormal = new Vec3(0, 1, 0);
    private long eventTick = Long.MIN_VALUE;
    private int eventsThisTick;
    private int friendlyPasses;
    private int matrices;
    private int coils;
    private int radiatorFaces;
    private double matrixHealth, coilHealth, capacitorHealth;
    private int creativeCells;
    private int moduleCount;
    private int slotsUsed, slotLimit;
    private List<AssemblyScanner.IgnoredModule> ignoredModules = List.of();
    private boolean overCapacity;
    private long nextScanTick;
    private long lastScanTick = Long.MIN_VALUE;

    private boolean tracked;
    private final BaseRefreshGate baseRefresh = new BaseRefreshGate();
    private long lastPostTick = Long.MIN_VALUE;
    private double fcIncome;
    private double fcSpent;
    private double fcSpentTotal;
    private double fcDischarged;
    private long fcAccountingTick = Long.MIN_VALUE;
    private boolean fcIncomeOpen;
    private double fcNetPerSecond;
    private long outboundPaid, outboundDenied;
    private double outboundSpent;
    private boolean outboundTracePending;
    private long lastOutboundTrace = Long.MIN_VALUE / 2;
    private long lastPassageTrace = Long.MIN_VALUE / 2;
    private boolean feedFieldCharge;
    private boolean feedFuel;
    private boolean resonancePulseQualified;
    private int baseHeat;
    private double maxIntegrity;
    private CoreState state = CoreState.OFFLINE;
    private HeatBand band = HeatBand.NORMAL;
    private int overheatTicks;
    private boolean standby;
    private boolean pulseControl;
    private boolean lastActive;
    private final ExplosionLedger explosionLedger = new ExplosionLedger();
    private double beamPending;
    private long beamDueTick, lastBeamSample;
    private int beamSamples;
    private String beamType = "";
    private com.en001.bulwark.damage.DamagePipeline.BeamScale beamScale = com.en001.bulwark.damage.DamagePipeline.BeamScale.NONE;
    private long lastBeamTrace = Long.MIN_VALUE;
    private double beamTraceDamage;
    private int beamTraceLeaks;
    private Vec3 beamLocal, beamNormal;

    private int hits;
    private float lastDamage;
    private String lastType = "-";
    private int totalCollapses;
    private final ArrayDeque<LogEntry> log = new ArrayDeque<>();
    private int lastSyncHash;
    private long lastSyncTick = Long.MIN_VALUE;
    private int lastComparator = -1;
    private int lastCapacitorLevel = -1;

    public boolean linked() {
        return generatorClass != null || moduleCount > 0 || fleetLeader != null;
    }

    private GeneratorClass generatorClass;
    private double classRadius = Double.NaN;

    private double classFullBurn(double p, double area) {
        if (!(area > 0)) {
            return 0.0;
        }
        return GeneratorClass.upkeepFe(area, generatorClass.costAt(p, matrices) * tm(ShieldTypeDef::sustain))
                * BulwarkConfig.get(BulwarkConfig.ENERGY_UPKEEP_SCALE);
    }

    private double recoveryFePerPoint() {
        double area = Double.isFinite(lastArea) && lastArea > 0 ? lastArea : classNominalArea();
        return GeneratorClass.recoveryFePerPoint(classFullBurn(runningPower(), area), maxIntegrity);
    }

    private double classNominalArea() {
        double r = generatorClass.clampRadius(classRadius() * shape.sizeScale());
        return 2.0 * Math.PI * r * r;
    }

    public void bindClass(GeneratorClass c) {
        if (c == generatorClass) {
            return;
        }
        generatorClass = c;
        power = c == null ? EnergyModel.clampPower(power) : c.clampStrength(power);
        nextScanTick = Long.MIN_VALUE;
        lastSyncTick = Long.MIN_VALUE / 2;
    }

    public GeneratorClass generatorClass() {
        return generatorClass;
    }

    public double classRadius() {
        if (generatorClass == null) {
            return Double.NaN;
        }
        return generatorClass.clampRadius(Double.isFinite(classRadius) ? classRadius : generatorClass.defaultRadius());
    }

    public void setClassRadius(double r) {
        if (generatorClass == null || !Double.isFinite(r)) {
            return;
        }
        double v = Math.clamp(Math.round(r * 2.0) / 2.0, generatorClass.minRadius(), generatorClass.maxRadius());
        if (v != classRadius) {
            classRadius = v;
            configChanged();
        }
    }


    public boolean runsImpacts() {
        return linked() && lockoutTicks == 0 && state != CoreState.LOCKOUT;
    }

    public double shipClearance() {
        if (generatorClass == null) {
            return 2.0;
        }
        if (generatorClass.vehicle()) {
            double r = Double.isFinite(classRadius) ? classRadius : generatorClass.defaultRadius();
            return Math.max(0.0, Math.min(generatorClass.maxRadius(), r));
        }
        return 2.0;
    }

    public ShieldSizing.Settings sizingSettings(boolean onShip) {
        if (generatorClass == null) {
            return new ShieldSizing.Settings(onShip, 0, 0);
        }
        boolean glued = shape.spec() != null && shape.spec().kind() == com.en001.bulwark.shape.ShapeKind.HULL;
        boolean adjustable = !onShip || generatorClass.vehicle() && !glued;
        return new ShieldSizing.Settings(onShip, (float) (onShip ? shipClearance() : classRadius()),
                adjustable ? (float) generatorClass.maxRadius() : 0);
    }

    public ShapeServer shape() {
        return shape;
    }

    private double tm(java.util.function.ToDoubleFunction<ShieldTypeDef> f) {
        ShieldTypeDef t = shape.def();
        return t == null ? 1.0 : f.applyAsDouble(t);
    }

    private int coldStartTotal() {
        int base = generatorClass != null ? generatorClass.coldStartTicks() : BulwarkConfig.get(BulwarkConfig.COLD_START_TICKS);
        ShieldTypeDef.Perk perk = shape.perk();
        double dawn = perk != null && perkState.dawning() ? perk.param("share", 0.5) : 1.0;
        return Math.max(1, (int) Math.round(base * tm(ShieldTypeDef::spool) * dawn));
    }

    public boolean hasPool() {
        return generatorClass != null || matrices > 0 || fleetLeader != null && fleetPool;
    }

    public boolean hasFieldCharge() {
        return linked() && (fcStored > 1.0e-3 || (fcIncomeOpen && fcIncome > 1.0e-3));
    }

    public double fcCapacity() {
        return BulwarkConfig.get(BulwarkConfig.CORE_BUFFER_FC)
                + capacitorHealth * BulwarkConfig.get(BulwarkConfig.CAPACITOR_FC);
    }

    public double integrity() {
        return integrity;
    }

    public double maxIntegrity() {
        return maxIntegrity;
    }

    public double integrityFraction() {
        return maxIntegrity > 0 ? integrity / maxIntegrity : 0.0;
    }

    public CoreState state() {
        return state;
    }

    public double temperature() {
        return Double.isNaN(temperature) ? BulwarkConfig.get(BulwarkConfig.AMBIENT_C) : temperature;
    }

    public HeatBand band() {
        return band;
    }

    public double resonance() {
        return resonance;
    }

    public com.en001.bulwark.api.ShieldAssemblyView view(ServerLevel level, BlockPos core) {
        CoreAssembly a = this;
        return new com.en001.bulwark.api.ShieldAssemblyView() {
            public ServerLevel level() {
                return level;
            }

            public BlockPos corePos() {
                return core;
            }

            public String state() {
                return a.state.name();
            }

            public boolean linked() {
                return a.linked();
            }

            public double integrity() {
                return a.integrity;
            }

            public double maxIntegrity() {
                return a.maxIntegrity;
            }

            public double pulse() {
                return a.fcStored;
            }

            public double pulseCapacity() {
                return a.fcCapacity();
            }

            public double temperature() {
                return a.temperature();
            }

            public double feStored() {
                return a.feStored;
            }

            public double feCapacity() {
                return a.feCapacity();
            }

            public double drawPerTick() {
                return a.drawPerTick();
            }

            public double intakePerTick() {
                return a.intakeAvg();
            }

            public String shapeType() {
                return a.shape.typeId();
            }

            public double runningPower() {
                return a.runningPower();
            }
        };
    }

    public enum MultiCore {
        INDEPENDENT, SHARED;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private MultiCore multiCore = MultiCore.INDEPENDENT;
    private List<BlockPos> otherCores = List.of();
    private BlockPos fleetLeader;
    private boolean fleetPool;
    private double ownShare = Double.NaN;
    private int ownLockout;

    public MultiCore multiCore() {
        return multiCore;
    }

    public void setMultiCore(MultiCore m) {
        MultiCore v = m == null ? MultiCore.INDEPENDENT : m;
        if (v != multiCore) {
            multiCore = v;
            fleetLeader = null;
            nextScanTick = Long.MIN_VALUE;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public BlockPos fleetLeader() {
        return fleetLeader;
    }

    public List<BlockPos> otherCores() {
        return otherCores;
    }

    private int claimMode(ServerLevel level, BlockPos core) {
        if (multiCore != MultiCore.SHARED || otherCores.isEmpty()) {
            return AssemblyScanner.CLAIM_NEAREST;
        }
        return sharedLeaderFor(level, core) == null ? AssemblyScanner.CLAIM_ALL : AssemblyScanner.CLAIM_NONE;
    }

    private BlockPos sharedLeaderFor(ServerLevel level, BlockPos core) {
        BlockPos best = null;
        for (BlockPos o : otherCores) {
            CoreAssembly a = of(level, o);
            if (a != null && a.multiCore == MultiCore.SHARED && o.asLong() < core.asLong() && (best == null || o.asLong() < best.asLong())) {
                best = o;
            }
        }
        return best;
    }

    private record Fleet(CoreAssembly a, BlockEntity be, BulwarkCoreHolder holder, Vec3 shift) {
    }

    private Fleet fleet(ServerLevel level, BlockPos self) {
        if (fleetLeader == null || level == null) {
            return null;
        }
        BlockEntity lb = level.getBlockEntity(fleetLeader);
        if (!(lb instanceof BulwarkCoreHolder lh) || lh.bulwark$assembly().fleetLeader != null || lh.bulwark$assembly().moduleCount <= 0) {
            return null;
        }
        Vec3 shift = new Vec3(self.getX() - fleetLeader.getX(), self.getY() - fleetLeader.getY(), self.getZ() - fleetLeader.getZ());
        return new Fleet(lh.bulwark$assembly(), lb, lh, shift);
    }

    private static Vec3 shifted(Vec3 local, Vec3 shift) {
        return local == null ? null : local.add(shift);
    }

    private boolean mirrorFleet(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, long now) {
        Fleet f = fleet(level, be.getBlockPos());
        if (f == null) {
            fleetLeader = null;
            nextScanTick = Long.MIN_VALUE;
            return false;
        }
        CoreAssembly l = f.a();
        if (Double.isNaN(ownShare)) {
            ownShare = BulwarkMath.clamp(integrityFraction(), 0, 1);
            ownLockout = lockoutTicks;
        } else if (ownLockout > 0) {
            ownLockout--;
        }
        maxIntegrity = l.maxIntegrity;
        integrity = l.integrity;
        lockoutTicks = l.lockoutTicks;
        coldStartTicks = l.coldStartTicks;
        fleetPool = l.hasPool();
        styleId = l.styleId;
        styleColor = l.styleColor;
        styleOpacity = l.styleOpacity;
        styleSpeed = l.styleSpeed;
        styleScale = l.styleScale;
        if (l.state == CoreState.LOCKOUT && holder.bulwark$isActive()) {
            holder.bulwark$deactivate(level);
        }
        transitionState(l.state, "fleet", level, be, holder);
        sync(level, be.getBlockPos(), now, false);
        return true;
    }

    private double netSpin;
    private double lastGyroImpulse;
    private long lastGyroTrace = Long.MIN_VALUE / 2;

    public double netSpin() {
        return netSpin;
    }

    public void gyroscope(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel sub) {
        if (sub == null || !linked() || capacitors.isEmpty()) {
            netSpin = 0;
            return;
        }
        double spin = 0;
        for (BlockPos p : capacitors) {
            BlockState s = level.getBlockState(p);
            boolean rev = s.hasProperty(FlywheelCapacitorBlock.REVERSED) && s.getValue(FlywheelCapacitorBlock.REVERSED);
            double h = level.getBlockEntity(p) instanceof com.en001.bulwark.content.module.BulwarkModule m ? m.bulwark$health() : 1.0;
            spin += rev ? -h : h;
        }
        double fill = fcCapacity() > 0 ? Math.max(0, Math.min(1, fcStored / fcCapacity())) : 0;
        netSpin = spin * fill;
        if (!BulwarkConfig.get(BulwarkConfig.GYRO_TORQUE) || Math.abs(netSpin) < 1.0e-3) {
            lastGyroImpulse = 0;
            return;
        }
        try {
            org.joml.Vector3d w = new org.joml.Vector3d(sub.latestAngularVelocity);
            if (!Double.isFinite(w.x) || w.lengthSquared() < 1.0e-8) {
                lastGyroImpulse = 0;
                return;
            }
            org.joml.Vector3d l = sub.logicalPose().orientation().transform(new org.joml.Vector3d(0, netSpin * BulwarkConfig.get(BulwarkConfig.GYRO_MOMENTUM), 0));
            org.joml.Vector3d torque = w.cross(l, new org.joml.Vector3d()).negate();
            org.joml.Vector3d impulse = torque.mul(1.0 / 20.0);
            double max = BulwarkConfig.get(BulwarkConfig.GYRO_MAX_IMPULSE);
            double mag = impulse.length();
            if (mag > max && mag > 0) {
                impulse.mul(max / mag);
                mag = max;
            }
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(sub);
            if (body == null || !body.isValid() || !Double.isFinite(mag)) {
                return;
            }
            body.applyTorqueImpulse(impulse);
            lastGyroImpulse = mag;
            com.en001.bulwark.core.FieldMetrics.inc("gyro:applied");
            long now = level.getGameTime();
            if (BulwarkConfig.get(BulwarkConfig.DEBUG_FIELD_STATE_TRACE) && now - lastGyroTrace >= 20) {
                lastGyroTrace = now;
                Bulwark.LOG.info("[Bulwark state-trace] gyro tick={} spin={} omega=({}, {}, {}) L=({}, {}, {}) impulse={}", now, fmtLog(netSpin),
                        fmtLog(w.x), fmtLog(w.y), fmtLog(w.z), fmtLog(l.x), fmtLog(l.y), fmtLog(l.z), fmtLog(mag));
            }
        } catch (Throwable t) {
            com.en001.bulwark.field.ImpactHooks.warnOnce(t);
        }
    }

    public double injectPulse(double amount) {
        if (!(amount > 0) || !Double.isFinite(amount)) {
            return 0.0;
        }
        double got = Math.max(0.0, Math.min(amount, fcCapacity() - fcStored));
        fcStored += got;
        if (got > 0) {
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        return got;
    }

    public void absorbLightning(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, Vec3 where, boolean shell) {
        double amount = BulwarkConfig.get(BulwarkConfig.LIGHTNING_FC);
        double got = injectPulse(amount);
        double overflow = Math.max(0.0, amount - got);
        com.en001.bulwark.core.FieldMetrics.inc(shell ? "lightning:shell" : "lightning:collector");
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, where.x, where.y, where.z, 40, 0.6, 0.6, 0.6, 0.3);
        sound(level, be, SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.6f);
        if (BulwarkConfig.get(BulwarkConfig.DEBUG_FIELD_STATE_TRACE)) {
            Bulwark.LOG.info("[Bulwark state-trace] lightning core={} via={} pulse+={} overflow={} store={}/{}", be.getBlockPos().toShortString(),
                    shell ? "shell" : "collector", fmtLog(got), fmtLog(overflow), fmtLog(fcStored), fmtLog(fcCapacity()));
        }
        double dmg = overflow * BulwarkConfig.get(BulwarkConfig.LIGHTNING_OVERFLOW_DAMAGE);
        if (dmg > 0 && hasPool() && state.projecting()) {
            com.en001.bulwark.damage.ProfileManager.DamageTypeDef t = com.en001.bulwark.damage.ProfileManager.type("create_bulwark:energy");
            hitLocal = null;
            hitNormal = null;
            applyDamage(level, be, holder, new DamagePipeline.Hit("create_bulwark:energy", dmg * t.integrity(), t.heatPer10(),
                    t.regenDelayTicks()), null);
        }
    }

    public double fcNetPerSecond() {
        return fcNetPerSecond;
    }

    public double fcStored() {
        return fcStored;
    }

    public double fcIncome() {
        return fcIncome;
    }

    public int hits() {
        return hits;
    }

    public float lastDamage() {
        return lastDamage;
    }

    private java.util.Map<ModuleType, Integer> moduleCounts = java.util.Map.of();

    public java.util.Map<ModuleType, Integer> moduleCounts() {
        return moduleCounts;
    }

    public int moduleCount() {
        return moduleCount;
    }

    public int matrices() {
        return matrices;
    }

    public int totalCollapses() {
        return totalCollapses;
    }

    public int lockoutRemaining() {
        return lockoutTicks;
    }

    public int coldStartRemaining() {
        return coldStartTicks;
    }

    public boolean feedFieldCharge() {
        return feedFieldCharge;
    }

    public boolean feedFuel() {
        return feedFuel;
    }

    public List<LogEntry> log() {
        return new ArrayList<>(log);
    }

    public String summary() {
        return String.format(java.util.Locale.ROOT,
                "state=%s integrity=%.1f/%.1f fc=%.0f/%.0f income=%.1f/t net=%.1f/s temp=%.1fC band=%s resonance=%.2f feeds[A=%s,B=%s] modules=%d matrices=%d coils=%d finFaces=%d caps=%d dynamos=%d hits=%d lockout=%d coldStart=%d",
                state, integrity, maxIntegrity, fcStored, fcCapacity(), lastIncome, fcNetPerSecond, temperature(), band, resonance,
                feedFieldCharge, feedFuel, moduleCount, matrices, coils, radiatorFaces, capacitors.size(), dynamos.size(), hits,
                lockoutTicks, coldStartTicks)
                + String.format(java.util.Locale.ROOT, " draw=%.1f hold=%.1f burn=%.1f intake=%.1f fe=%.0f/%.0f reserve=%s brownout=%s%s run=x%.2f size=%.3f dropped=%d priority=%s",
                drawPerTick(), Math.max(0.0, lastUpkeep), burnAvg, feInAvg, feStored, feCapacity(),
                Double.isInfinite(reserveSeconds()) ? "covered" : String.format(java.util.Locale.ROOT, "%.0fs", reserveSeconds()),
                brownout().id(), governing ? "(on)" : "", runningPower(), brownoutSize, Integer.bitCount(brownoutGates), pulsePriority.id())
                + String.format(java.util.Locale.ROOT, " slots=%d/%d ignored=%d%s kinetic=%d pool=%s discharge=%.0f spin=%.2f gyro=%.3f", slotsUsed, slotLimit,
                ignoredModules.size(), ignoredModules.isEmpty() ? "" : ignoredSummary(), kineticFlags, hasPool(), dischargeLimit(),
                netSpin, lastGyroImpulse)
                + String.format(java.util.Locale.ROOT, " overcharge=%.1f breaches=%d fizzle=%s", overcharge, panels.openCount(), fizzle)
                + String.format(java.util.Locale.ROOT, " multicore=%s others=%d fleet=%s", multiCore.id(), otherCores.size(),
                fleetLeader == null ? (multiCore == MultiCore.SHARED && !otherCores.isEmpty() ? "leader" : "none") : fleetLeader.toShortString());
    }

    private String ignoredSummary() {
        java.util.Map<String, Integer> n = new java.util.TreeMap<>();
        for (AssemblyScanner.IgnoredModule m : ignoredModules) {
            n.merge(m.reason().name(), 1, Integer::sum);
        }
        StringBuilder b = new StringBuilder("(");
        n.forEach((k, v) -> b.append(b.length() > 1 ? ", " : "").append(k).append(" x").append(v));
        return b.append(')').toString();
    }

    public void setPulseFraction(double fraction) {
        fcStored = BulwarkMath.clamp(Double.isFinite(fraction) ? fraction : 0, 0, 1) * fcCapacity();
        lastSyncTick = Long.MIN_VALUE / 2;
    }

    public void setIntegrityFraction(double fraction) {
        integrity = Math.max(0, Math.min(1, fraction)) * maxIntegrity;
    }

    public void setTemperature(double t) {
        temperature = t;
    }

    public void preview(String style, long untilTick) {
        previewStyle = style;
        previewUntil = untilTick;
        lastSyncTick = Long.MIN_VALUE / 2;
    }

    public void forceRescan() {
        nextScanTick = Long.MIN_VALUE;
    }

    public boolean ownsPortClaim(long claimTick) {
        return claimTick != Long.MIN_VALUE && claimTick == lastScanTick;
    }

    public boolean preRefresh(BlockEntity be, BulwarkCoreHolder holder, ServerLevel level) {
        long now = level.getGameTime();
        if (!baseRefresh.begin(now)) {
            return baseRefresh.suppressed();
        }
        rollFcAccounting(now);
        if (!tracked) {
            CoreRegistry.track(be);
            tracked = true;
        }
        if (Double.isNaN(temperature)) {
            temperature = ambient(level, be.getBlockPos());
        }
        flushHitEvents(level, be.getBlockPos());
        if (now >= nextScanTick) {
            scan(level, be.getBlockPos(), now);
            lastScanTick = now;
            nextScanTick = now + 20;
        }
        fcIncome = linked() ? collectIncome(level) : 0.0;
        lastIncome = fcIncome;
        if (linked()) {
            kineticEffects(level, be, now);
        }
        fcSpent = 0.0;
        fcIncomeOpen = linked();
        feedFieldCharge = false;

        if (!linked()) {
            return false;
        }

        sampleIntake(now);
        if (lockoutTicks > 0) {
            baseRefresh.suppress();
            lockoutTicks--;
            if (holder.bulwark$isActive()) {
                holder.bulwark$deactivate(level);
            }
            transitionState(CoreState.LOCKOUT, "lockout", level, be, holder);
            integrity = 0.0;
            boolean trace = BulwarkConfig.get(BulwarkConfig.DEBUG_FIELD_STATE_TRACE);
            if (trace && now % 40 == 0) {
                Bulwark.LOG.info("[Bulwark state-trace] lockout-energy tick={} core={} lockout={} FE={}/{} inAvg={} demand={} awaiting={}",
                        now, be.getBlockPos().toShortString(), lockoutTicks, fmtLog(feStored), fmtLog(feCapacity()), fmtLog(feInAvg),
                        fmtLog(lastDemand), awaitingPower);
            }
            if (lockoutTicks == 0 && energyRule() && BulwarkConfig.get(BulwarkConfig.COLD_START_NEEDS_POWER)
                    && !coldStartReady(feStored, effectiveBrownout() == EnergyBudget.Brownout.HOLD ? lastDemand : lastDemandMin,
                    feInAvg, coldStartTotal())) {
                lockoutTicks = 1;
                if (!awaitingPower) {
                    com.en001.bulwark.core.FieldMetrics.inc("awaiting-power");
                }
                if (!awaitingPower && trace) {
                    Bulwark.LOG.info("[Bulwark state-trace] awaiting-power tick={} core={} FE={} inAvg={} demand={}", now,
                            be.getBlockPos().toShortString(), fmtLog(feStored), fmtLog(feInAvg), fmtLog(lastDemand));
                }
                awaitingPower = true;
            } else if (lockoutTicks == 0) {
                awaitingPower = false;
                coldStartTicks = coldStartTotal();
                if (perkState.dawning()) {
                    sound(level, be, com.en001.bulwark.registry.BulwarkSounds.perk(com.en001.bulwark.shape.PerkAbility.SECOND_DAWN), 1.4f, 1.0f);
                }
            }
            postRefresh(be, holder, level);
            return true;
        }

        if (transitTicks > 0) {
            transitTicks--;
        }
        standby = transitTicks > 0 || isStandby(level, be.getBlockPos()) || v2io$standby(level, be.getBlockPos());
        if (standby) {
            baseRefresh.suppress();
            if (holder.bulwark$isActive()) {
                holder.bulwark$deactivate(level);
            }
            transitionState(CoreState.STANDBY, "standby", level, be, holder);
            payStandbyUpkeep(now);
            postRefresh(be, holder, level);
            return true;
        }
        if (state == CoreState.STANDBY && !payStartup(be, now)) {
            baseRefresh.suppress();
            if (holder.bulwark$isActive()) {
                holder.bulwark$deactivate(level);
            }
            standby = true;
            transitionState(CoreState.STANDBY, "startup-unpaid", level, be, holder);
            postRefresh(be, holder, level);
            return true;
        }
        return false;
    }

    static final class BaseRefreshGate {
        private long tick = Long.MIN_VALUE;
        private boolean suppressed;

        boolean begin(long now) {
            if (tick == now) {
                return false;
            }
            tick = now;
            suppressed = false;
            return true;
        }

        void suppress() {
            suppressed = true;
        }

        boolean suppressed() {
            return suppressed;
        }
    }

    public boolean tickEnergy(Object generator, boolean running, double surfaceArea) {
        if (Double.isFinite(surfaceArea) && surfaceArea > 0) {
            lastArea = surfaceArea;
        }
        boolean active = generator instanceof BulwarkCoreHolder holder && holder.bulwark$isActive();
        boolean carry = carriesThroughFuelShortfall(active);
        long now = timeOf(generator, feTick);
        payUpkeep(now, running, carry);
        boolean paid = !energyRule() || energyActualPaid >= 1.0;
        boolean powered = paid || carry;
        if (running) {
            lastDemand = Math.max(0, lastUpkeep);
            lastDemandMin = minimumDemand();
        }
        if (Double.isFinite(lastArea) && lastArea > 0 && brownoutSize >= 1.0 - 1.0e-9) {
            fullArea = lastArea;
        }
        baseHeat = 0;
        feedFuel = running && paid;
        resonancePulseQualified = PulseModel.resonanceQualified(availableFc(now), fcCapacity(), resonancePulseQualified);
        feedFieldCharge = resonancePulseQualified;
        double rampStep = 1.0 / Math.max(1, BulwarkConfig.get(BulwarkConfig.RESONANCE_RAMP_TICKS));
        resonance = BulwarkMath.clamp(resonance + ((feedFieldCharge && feedFuel) ? rampStep : -rampStep), 0.0, 1.0);
        return !running || powered;
    }

    public boolean carriesThroughFuelShortfall(boolean active) {
        return active && linked() && hasPool() && state.projecting() && state != CoreState.COLD_START && energyRule();
    }

    static double starveDrainPct() {
        return Math.max(MIN_STARVE_DRAIN_PCT, BulwarkConfig.get(BulwarkConfig.ENERGY_STARVE_DRAIN));
    }

    static final double MIN_STARVE_DRAIN_PCT = 1.0;

    public boolean energyRule() {
        return BulwarkConfig.get(BulwarkConfig.ENERGY_RULE);
    }

    public int maxEnergyInput() {
        int cfg = BulwarkConfig.get(BulwarkConfig.ENERGY_MAX_INPUT);
        return generatorClass != null ? generatorClass.bodyFeInput() : cfg;
    }

    public double power() {
        return Double.isNaN(linkPower) ? power : linkPower;
    }

    public double powerSetting() {
        return power;
    }

    public Tuning tuning() {
        return tuning;
    }

    public void setTuning(Tuning t) {
        Tuning v = t == null ? Tuning.BALANCED : t;
        if (v != tuning) {
            tuning = v;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public void chargeRepel(double fc) {
        if (fc > 0 && Double.isFinite(fc)) {
            pendingRepelFc += fc;
        }
    }

    public double repelPower() {
        return repelPower;
    }

    public double strengthCap() {
        if (generatorClass == null) {
            return Double.NaN;
        }
        return generatorClass.strengthCap(matrixHealth, hullSurface());
    }

    public double hullSurface() {
        return lastArea > 0 ? lastArea : classNominalArea();
    }

    public void setPower(double p) {
        double v = generatorClass != null ? generatorClass.clampStrength(Math.round(p * 20.0) / 20.0) : EnergyModel.clampPower(p);
        if (v != power) {
            power = v;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public FieldConfig config() {
        return config;
    }

    public int loadedSchema() {
        return loadedSchema;
    }

    private void configChanged() {
        lastSyncTick = Long.MIN_VALUE / 2;
        nextScanTick = Long.MIN_VALUE;
    }

    public void writeShapeSize(double size) {
        if (config.setShapeSize(size)) {
            configChanged();
        }
    }

    public void writeLensType(String typeId) {
        boolean c = config.setShapeType(typeId);
        if (config.typeGrandfathered() && typeId != null && !typeId.isEmpty()) {
            config.setTypeGrandfathered(false);
            c = true;
        }
        if (c) {
            configChanged();
        }
    }

    public void writeOffset(double x, double y, double z) {
        if (config.setOffset(x, y, z)) {
            shape.setOffset(config.offset());
            configChanged();
        }
    }

    public void writeStyleId(String id) {
        if (config.setStyleId(id)) {
            configChanged();
        }
    }

    public void writeLook(int color, float opacity, float speed, float scale) {
        if (config.setLook(color, opacity, speed, scale)) {
            configChanged();
        }
    }

    public ConfigMerge.TypeLock typeLock() {
        return typeLock;
    }

    public BlockPos lensPos() {
        return lensPos;
    }

    public BlockPos projectorPos() {
        return projectorPos;
    }

    public BlockPos tablePos() {
        return tablePos;
    }

    private final String[] sectorStyles = {"", "", "", "", "", ""};

    public void setSectorStyles(String[] styles) {
        boolean changed = false;
        for (int i = 0; i < SectorModel.COUNT; i++) {
            String v = styles != null && i < styles.length && styles[i] != null ? styles[i] : "";
            if (!v.equals(sectorStyles[i])) {
                sectorStyles[i] = v;
                changed = true;
            }
        }
        if (changed) {
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public String sectorStylesText() {
        boolean any = false;
        for (String st : sectorStyles) {
            if (!st.isEmpty()) {
                any = true;
                break;
            }
        }
        return any ? String.join(",", sectorStyles) : "";
    }

    private double feStored;
    private long feTick = Long.MIN_VALUE;
    private int feInThisTick;
    private double feInAvg;
    private double lastDemand;
    private boolean awaitingPower;
    private long feInTotal, feInSampled;
    private long feSampleTick = Long.MIN_VALUE;
    private double feInSlow;
    private double burnAvg, burnFull;
    private double fullArea = Double.NaN;
    private EnergyBudget.Brownout brownout;
    private EnergyBudget.PulsePriority pulsePriority = EnergyBudget.PulsePriority.BALANCED;
    private double governorCap = Double.NaN;
    private double brownoutSize = 1.0;
    private int brownoutGates;
    private long nextGovernorTick = Long.MIN_VALUE, nextBrownoutStep = Long.MIN_VALUE;
    private boolean governing;
    private long lastEnergyAlert = Long.MIN_VALUE / 2;
    private final EnergyAlertGate alertGate = new EnergyAlertGate();
    private double lastDemandMin;

    static boolean coldStartReady(double store, double demand, double intakeAvg, int coldStartTicks) {
        if (!(demand > 0) || !Double.isFinite(demand)) {
            return true;
        }
        return intakeAvg >= demand * 0.95 || store >= demand * Math.max(1, coldStartTicks);
    }

    private void sampleIntake(long now) {
        long dt = feSampleTick == Long.MIN_VALUE ? 1 : now - feSampleTick;
        if (dt <= 0) {
            return;
        }
        double per = (feInTotal - feInSampled) / (double) dt;
        feInSampled = feInTotal;
        feSampleTick = now;
        if (dt > 200) {
            feInAvg = per;
            feInSlow = per;
            return;
        }
        feInAvg += (per - feInAvg) * (1.0 - Math.pow(0.95, dt));
        feInSlow += (per - feInSlow) * (1.0 - Math.pow(0.975, dt));
    }

    public double intakeAvg() {
        return feInAvg;
    }

    public double feCapacity() {
        if (generatorClass != null) {
            double area = Double.isFinite(fullArea) && fullArea > 0 ? fullArea
                    : Double.isFinite(lastArea) && lastArea > 0 ? lastArea : classNominalArea();
            return EnergyModel.bufferCapacity(generatorClass.peakDraw(classFullBurn(power(), area)),
                    BulwarkConfig.get(BulwarkConfig.ENERGY_BUFFER_SECONDS) * generatorClass.storeFactor(), 20.0);
        }
        double area = Double.isFinite(fullArea) && fullArea > 0 ? fullArea
                : Double.isFinite(lastArea) && lastArea > 0 ? lastArea : EnergyModel.REFERENCE_AREA;
        return EnergyModel.bufferCapacity(holdAt(power(), area) + Math.max(0.0, burnFull),
                BulwarkConfig.get(BulwarkConfig.ENERGY_BUFFER_SECONDS), 20.0);
    }

    public double feStored() {
        return feStored;
    }

    public int acceptFe(int amount, boolean simulate, boolean limited, long gameTime) {
        if (amount <= 0) {
            return 0;
        }
        if (gameTime != feTick) {
            feTick = gameTime;
            feInThisTick = 0;
        }
        double room = Math.max(0, feCapacity() - feStored);
        long can = (long) Math.floor(room);
        if (limited) {
            can = Math.min(can, Math.max(0, (long) maxEnergyInput() - feInThisTick));
        }
        int got = (int) Math.max(0, Math.min(amount, can));
        if (!simulate && got > 0) {
            feStored += got;
            feInTotal += got;
            if (limited) {
                feInThisTick += got;
            }
        }
        return got;
    }

    public boolean canAcceptFe(boolean limited, long gameTime) {
        if (feCapacity() - feStored < 1.0) {
            return false;
        }
        return !limited || maxEnergyInput() > (gameTime == feTick ? feInThisTick : 0);
    }

    public double takeFe(double amount) {
        if (!(amount > 0)) {
            return 0;
        }
        double got = Math.max(0, Math.min(amount, feStored));
        feStored -= got;
        return got;
    }

    private final FeLedger ledger = new FeLedger();
    private int baseGiven;
    private long baseGivenTick = Long.MIN_VALUE;
    private double lastBaseBurn;

    public void restoreFe(double fe) {
        feStored += BulwarkMath.storedAmount(fe);
    }

    public double anchorSurplus(double keepShare, long now) {
        return Math.max(0.0, Math.min(ledger.available(FeLedger.Concept.ANCHORS, feStored, now), feStored - feCapacity() * keepShare));
    }

    public double payAnchor(double fe, long now) {
        return spend(FeLedger.Concept.ANCHORS, fe, now);
    }

    private String linkedFrequency = "";

    public void linkFrequency(String key) {
        linkedFrequency = key == null ? "" : key;
    }

    public FeLedger ledger() {
        return ledger;
    }

    public double lastBaseBurn() {
        return lastBaseBurn;
    }

    public double shieldArea() {
        return lastArea;
    }

    double spend(FeLedger.Concept c, double amount, long now) {
        double got = ledger.take(c, amount, feStored, now);
        feStored -= got;
        return got;
    }

    private static long timeOf(Object generator, long fallback) {
        if (generator instanceof BlockEntity b && b.getLevel() != null) {
            return b.getLevel().getGameTime();
        }
        return fallback;
    }


    public void setPassageExtras(int mask, double upkeepShare) {
        extrasUpkeep = Double.isFinite(upkeepShare) ? Math.max(1.0, upkeepShare) : 1.0;
        passageExtras = mask;
    }

    public int passageExtras() {
        return passageExtras;
    }

    private int barrier;

    public void setBarrier(int bits) {
        barrier = bits;
    }

    public double upkeep() {
        return lastUpkeep;
    }

    public double supply() {
        return lastSupply;
    }

    public double energyActualPaid() {
        return energyActualPaid;
    }

    public double energyFunded() {
        return energyFunded;
    }

    private double runningPower = Double.NaN;

    public double runningPower() {
        return Double.isFinite(runningPower) ? runningPower : power();
    }

    private void rampPower() {
        int ticks = BulwarkConfig.get(BulwarkConfig.POWER_RAMP_TICKS);
        double target = Double.isFinite(governorCap) ? Math.min(power(), governorCap) : power();
        if (generatorClass != null) {
            double t = Math.min(generatorClass.clampStrength(target), strengthCap());
            double step = ticks <= 0 ? Double.POSITIVE_INFINITY : Math.max(1.0, generatorClass.maxStrength() / 3.0) / ticks;
            double c = Double.isFinite(runningPower) ? generatorClass.clampStrength(runningPower) : t;
            runningPower = t <= c ? t : Math.min(t, c + step);
            return;
        }
        runningPower = ticks <= 0 ? target : EnergyModel.rampPower(runningPower, target, 1.0 / ticks);
    }

    private double powerIntegrity() {
        if (generatorClass != null) {
            return generatorClass.clampStrength(runningPower());
        }
        return energyRule() ? EnergyModel.integrityFactor(runningPower()) : 1.0;
    }

    private double powerRegen() {
        if (generatorClass != null) {
            return 1.0;
        }
        return energyRule() ? EnergyModel.regenFactor(runningPower()) : 1.0;
    }

    private double powerDamage() {
        if (generatorClass != null) {
            return 1.0;
        }
        return energyRule() ? EnergyModel.damageFactor(runningPower()) : 1.0;
    }

    private double nominalUpkeep() {
        double area = Double.isFinite(lastArea) && lastArea > 0 ? lastArea : EnergyModel.REFERENCE_AREA;
        return holdAt(runningPower(), area) * EnergyBudget.heldShare(brownoutGates) * protocol.upkeep(protocolTick);
    }

    private double holdAt(double p, double area) {
        if (generatorClass != null) {
            return classFullBurn(p, area);
        }
        double need = EnergyModel.upkeep(area, p, tm(ShieldTypeDef::sustain),
                BulwarkConfig.get(BulwarkConfig.ENERGY_FE_BASE), BulwarkConfig.get(BulwarkConfig.ENERGY_AREA_EXPONENT),
                BulwarkConfig.get(BulwarkConfig.ENERGY_POWER_EXPONENT));
        return need * BulwarkConfig.get(BulwarkConfig.ENERGY_UPKEEP_SCALE)
                * BulwarkConfig.get(BulwarkConfig.ENERGY_LINKED_UPKEEP_SCALE) * extrasUpkeep * strengthFactor();
    }

    public double strengthFactor() {
        return EnergyModel.strengthFactor(matrices, BulwarkConfig.get(BulwarkConfig.STRENGTH_REF_MATRICES),
                BulwarkConfig.get(BulwarkConfig.STRENGTH_EXPONENT), BulwarkConfig.get(BulwarkConfig.STRENGTH_MIN));
    }


    private void payStandbyUpkeep(long now) {
        if (!energyRule()) {
            lastUpkeep = 0;
            lastSupply = -1;
            energyFunded = 1.0;
            energyActualPaid = 1.0;
            energyShortTicks = 0;
            ledger.expect(FeLedger.Concept.UPKEEP, 0, now);
            ledger.expect(FeLedger.Concept.RECOVERY, 0, now);
            settlePendingRepel(now);
            return;
        }
        double need = EnergyModel.standbyUpkeep(nominalUpkeep(), BulwarkConfig.get(BulwarkConfig.ENERGY_STANDBY_FRACTION));
        lastUpkeep = need;
        ledger.expect(FeLedger.Concept.UPKEEP, need, now);
        ledger.expect(FeLedger.Concept.RECOVERY, 0, now);
        double got = spend(FeLedger.Concept.UPKEEP, need, now);
        lastSupply = got;
        energyActualPaid = EnergyModel.paidFraction(need, got);
        energyFunded = energyActualPaid;
        settlePendingRepel(now);
    }

    private boolean payStartup(BlockEntity generator, long now) {
        if (!energyRule()) {
            return true;
        }
        double maintenance = nominalUpkeep();
        double cost = EnergyModel.startupCost(maintenance, BulwarkConfig.get(BulwarkConfig.ENERGY_STARTUP_SECONDS), 20.0);
        ledger.expect(FeLedger.Concept.UPKEEP, maintenance, now);
        ledger.expect(FeLedger.Concept.STARTUP, 0, now);
        if (!ShotPolicy.paid(cost, ledger.available(FeLedger.Concept.STARTUP, feStored, now))) {
            return false;
        }
        double paid = spend(FeLedger.Concept.STARTUP, cost, now);
        return ShotPolicy.paid(cost, paid);
    }

    private void payUpkeep(long now, boolean running, boolean carry) {
        if (!energyRule() || !running) {
            lastUpkeep = 0;
            lastSupply = -1;
            energyFunded = 1.0;
            energyActualPaid = 1.0;
            if (!energyRule()) {
                energyShortTicks = 0;
            }
            pendingRepelFc = 0;
            repelPower = 1.0;
            ledger.expect(FeLedger.Concept.UPKEEP, 0, now);
            settlePendingRepel(now);
            return;
        }
        double need = nominalUpkeep();
        lastUpkeep = need;
        ledger.expect(FeLedger.Concept.UPKEEP, need, now);
        double got = carry || feStored >= need ? spend(FeLedger.Concept.UPKEEP, need, now)
                : ledger.take(FeLedger.Concept.UPKEEP, need, 0, now);
        lastSupply = got;
        energyActualPaid = EnergyModel.paidFraction(need, got);
        energyFunded = energyActualPaid;
        settlePendingRepel(now);
    }

    private void settlePendingRepel(long now) {
        if (pendingRepelFc > 0) {
            double paid = takeFc(Math.min(pendingRepelFc, availableFor(EnergyBudget.PulseUse.ACTION, now)), now);
            repelPower = Math.max(0.1, Math.min(1.0, paid / Math.max(1.0, pendingRepelFc)));
            pendingRepelFc = 0;
        } else if (repelPower < 1.0) {
            repelPower = Math.min(1.0, repelPower + 0.05);
        }
    }

    public EnergyBudget.Brownout brownout() {
        return brownout != null ? brownout
                : generatorClass == GeneratorClass.ANCHOR ? EnergyBudget.Brownout.HOLD
                : EnergyBudget.Brownout.parse(BulwarkConfig.get(BulwarkConfig.BROWNOUT_DEFAULT), EnergyBudget.Brownout.WEAKEN);
    }

    public boolean brownoutSet() {
        return brownout != null;
    }

    public void setBrownout(EnergyBudget.Brownout b) {
        if (b != brownout) {
            brownout = b;
            releaseGovernor();
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    private final ProtocolState protocol = new ProtocolState();
    private long protocolTick;

    public Protocol protocol() {
        return protocol.chosen();
    }

    public Protocol protocolNow() {
        return protocol.running();
    }

    public void setProtocol(Protocol p) {
        if (protocol.choose(p)) {
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    private void tickProtocol(ServerLevel level, BlockPos pos, long now) {
        protocolTick = now;
        boolean was = protocol.changing(now - 1);
        int link = com.en001.bulwark.core.io.FieldLinks.max(level, pos, com.en001.bulwark.core.io.IoChannel.PROTOCOL);
        protocol.ask(link > 0 ? com.en001.bulwark.core.io.FieldIo.preset(List.of(Protocol.values()), link) : null);
        Protocol before = protocol.running();
        boolean moved = protocol.tick(!sensors.isEmpty(), ticksSinceHit(now), integrityFraction(), BulwarkConfig.get(BulwarkConfig.PROTOCOL_CHANGEOVER), now);
        if (moved || was != protocol.changing(now)) {
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        if (protocol.running() != before) {
            com.en001.bulwark.core.io.FieldSignals.post(level, pos, com.en001.bulwark.core.io.FieldSignals.Kind.PROTOCOL, protocol.running().id(), 0);
        }
    }

    public EnergyBudget.PulsePriority pulsePriority() {
        return pulsePriority;
    }

    public void setPulsePriority(EnergyBudget.PulsePriority p) {
        EnergyBudget.PulsePriority v = p == null ? EnergyBudget.PulsePriority.BALANCED : p;
        if (v != pulsePriority) {
            pulsePriority = v;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public double governorCap() {
        return governorCap;
    }

    public double brownoutSize() {
        return brownoutSize;
    }

    public boolean governing() {
        return governing;
    }

    public double burnAverage() {
        return burnAvg;
    }

    public double drawPerTick() {
        return Math.max(0.0, lastUpkeep) + Math.max(0.0, burnAvg);
    }

    public double fullDrawPerTick() {
        double area = Double.isFinite(fullArea) && fullArea > 0 ? fullArea
                : Double.isFinite(lastArea) && lastArea > 0 ? lastArea : EnergyModel.REFERENCE_AREA;
        return holdAt(power(), area) * protocol.upkeep(protocolTick) + Math.max(0.0, burnFull);
    }

    public double reserveSeconds() {
        return EnergyBudget.reserveSeconds(feStored, drawPerTick(), feInAvg);
    }

    EnergyBudget.Brownout effectiveBrownout() {
        EnergyBudget.Brownout b = brownout();
        return b == EnergyBudget.Brownout.SHRINK && !shrinkable() ? EnergyBudget.Brownout.WEAKEN : b;
    }

    private boolean shrinkable() {
        return !shape.onShip() && shape.def() != null && !"create_bulwark:hull_skin".equals(shape.typeId());
    }

    private void releaseGovernor() {
        governorCap = Double.NaN;
        if (brownoutGates != 0) {
            brownoutGates = 0;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        if (brownoutSize != 1.0) {
            brownoutSize = 1.0;
            nextScanTick = Long.MIN_VALUE;
        }
        governing = false;
    }

    private double minimumDemand() {
        double hold = Math.max(0.0, lastUpkeep), burn = Math.max(0.0, lastBaseBurn);
        double area = Double.isFinite(lastArea) && lastArea > 0 ? lastArea : EnergyModel.REFERENCE_AREA;
        return switch (effectiveBrownout()) {
            case HOLD -> hold + burn;
            case WEAKEN -> holdAt(EnergyModel.MIN_POWER, area) * EnergyBudget.heldShare(brownoutGates) * protocol.upkeep(protocolTick) + burn;
            case SHRINK -> EnergyBudget.shrinkDraw(EnergyBudget.SHRINK_MIN / Math.max(EnergyBudget.SHRINK_MIN, brownoutSize), hold, burn,
                    BulwarkConfig.get(BulwarkConfig.ENERGY_AREA_EXPONENT));
            case SECTORS -> (hold + burn) / EnergyBudget.heldShare(brownoutGates) / SectorModel.COUNT;
        };
    }

    private void governEnergy(ServerLevel level, BlockEntity be, long now) {
        EnergyBudget.Brownout policy = effectiveBrownout();
        boolean running = energyRule() && linked() && lastUpkeep > 0 && !standby && state != CoreState.LOCKOUT;
        if (policy == EnergyBudget.Brownout.HOLD) {
            if (governing || Double.isFinite(governorCap) || brownoutGates != 0 || brownoutSize != 1.0) {
                releaseGovernor();
            }
            energyAlerts(level, be, now, running);
            return;
        }
        if (policy != EnergyBudget.Brownout.WEAKEN && Double.isFinite(governorCap)) {
            governorCap = Double.NaN;
        }
        if (policy != EnergyBudget.Brownout.SECTORS && brownoutGates != 0) {
            brownoutGates = 0;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        if (policy != EnergyBudget.Brownout.SHRINK && brownoutSize != 1.0) {
            brownoutSize = 1.0;
            nextScanTick = Long.MIN_VALUE;
        }
        if (!running || now < nextGovernorTick) {
            return;
        }
        nextGovernorTick = now + 10;
        double cap = feCapacity();
        double fill = cap > 0 ? feStored / cap : 0.0;
        double intakeEst = fill >= 0.95 ? Math.max(feInSlow, Math.max(0.0, lastUpkeep) + Math.max(0.0, burnAvg)) : feInSlow;
        double budget = EnergyBudget.budget(intakeEst, fill, BulwarkConfig.get(BulwarkConfig.BROWNOUT_TARGET_FILL),
                BulwarkConfig.get(BulwarkConfig.BROWNOUT_GAIN));
        double burn = Math.max(0.0, burnAvg);
        double hold = Math.max(0.0, lastUpkeep);
        boolean full = fill >= 0.98;
        boolean was = governing;
        switch (policy) {
            case WEAKEN -> {
                double area = Double.isFinite(lastArea) && lastArea > 0 ? lastArea : EnergyModel.REFERENCE_AREA;
                double holdAtOne = holdAt(1.0, area) * EnergyBudget.heldShare(brownoutGates) * protocol.upkeep(protocolTick);
                double p = EnergyBudget.powerFor(budget, holdAtOne, burn, BulwarkConfig.get(BulwarkConfig.ENERGY_POWER_EXPONENT),
                        EnergyModel.MIN_POWER, power());
                double next = p >= power() - 1.0e-9 ? Double.NaN : p;
                boolean same = Double.isNaN(next) ? Double.isNaN(governorCap) : Math.abs(next - governorCap) < 1.0e-9;
                if (!same) {
                    governorCap = next;
                    lastSyncTick = Long.MIN_VALUE / 2;
                }
            }
            case SHRINK -> {
                if (now >= nextBrownoutStep) {
                    double e = BulwarkConfig.get(BulwarkConfig.ENERGY_AREA_EXPONENT);
                    if (hold + burn > budget && brownoutSize > EnergyBudget.SHRINK_MIN + 1.0e-9) {
                        brownoutSize = Math.max(EnergyBudget.SHRINK_MIN, brownoutSize - EnergyBudget.SHRINK_STEP);
                        nextScanTick = Long.MIN_VALUE;
                        nextBrownoutStep = now + 60;
                    } else if (brownoutSize < 1.0 - 1.0e-9) {
                        double up = Math.min(1.0, brownoutSize + EnergyBudget.SHRINK_STEP);
                        double r = (up * up) / (brownoutSize * brownoutSize);
                        double predicted = hold * Math.pow(r, e) + burn * r;
                        if (predicted <= intakeEst * 0.98 || full) {
                            brownoutSize = up;
                            nextScanTick = Long.MIN_VALUE;
                            nextBrownoutStep = now + 100;
                        }
                    }
                }
            }
            case SECTORS -> {
                if (now >= nextBrownoutStep) {
                    int others = gateMask | linkGates;
                    if (hold + burn > budget) {
                        int side = EnergyBudget.nextSideToDrop(brownoutGates, others);
                        if (side >= 0) {
                            brownoutGates |= 1 << side;
                            lastSyncTick = Long.MIN_VALUE / 2;
                            nextBrownoutStep = now + 40;
                        }
                    } else if (brownoutGates != 0) {
                        int side = EnergyBudget.lastDroppedSide(brownoutGates);
                        int after = brownoutGates & ~(1 << side);
                        double predicted = (hold + burn) * EnergyBudget.heldShare(after) / EnergyBudget.heldShare(brownoutGates);
                        if (predicted <= intakeEst * 0.98 || full) {
                            brownoutGates = after;
                            lastSyncTick = Long.MIN_VALUE / 2;
                            nextBrownoutStep = now + 100;
                        }
                    }
                }
            }
            default -> {
            }
        }
        governing = Double.isFinite(governorCap) || brownoutSize < 1.0 - 1.0e-9 || brownoutGates != 0;
        if (governing != was) {
            com.en001.bulwark.core.FieldMetrics.inc(governing ? "brownout:start" : "brownout:end");
            lastSyncTick = Long.MIN_VALUE / 2;
            if (BulwarkConfig.get(BulwarkConfig.DEBUG_FIELD_STATE_TRACE)) {
                Bulwark.LOG.info("[Bulwark state-trace] brownout-{} tick={} core={} policy={} intake={} draw={} budget={} fill={} cap={} size={} sides={}",
                        governing ? "start" : "end", now, be.getBlockPos().toShortString(), policy.id(), fmtLog(feInSlow),
                        fmtLog(hold + burn), fmtLog(budget), fmtLog(fill), fmtLog(governorCap), fmtLog(brownoutSize),
                        Integer.toBinaryString(brownoutGates));
            }
        }
        energyAlerts(level, be, now, running);
    }

    private void energyAlerts(ServerLevel level, BlockEntity be, long now, boolean running) {
        double alertAt = BulwarkConfig.get(BulwarkConfig.ENERGY_ALERT_SECONDS);
        if (!running) {
            alertGate.reset();
            return;
        }
        if (alertAt <= 0 || now - lastEnergyAlert < 200) {
            return;
        }
        double draw = drawPerTick();
        double secs = EnergyBudget.reserveSeconds(feStored, draw, feInAvg);
        EnergyAlertGate.Alert alert = alertGate.step(now, governing, secs < alertAt, feStored);
        if (alert == EnergyAlertGate.Alert.NONE) {
            return;
        }
        boolean started = alert == EnergyAlertGate.Alert.BROWNOUT;
        lastEnergyAlert = now;
        com.en001.bulwark.core.FieldMetrics.inc(started ? "energy-alert:brownout" : "energy-alert:low");
        String where = be.getBlockPos().toShortString();
        String in = String.format(java.util.Locale.ROOT, "%.0f", feInAvg);
        String need = String.format(java.util.Locale.ROOT, "%.0f", fullDrawPerTick());
        net.minecraft.network.chat.Component msg = started
                ? net.minecraft.network.chat.Component.translatableWithFallback("create_bulwark.economy.alert_brownout",
                        "Shield at %s: not enough FE (intake %s FE/t, needs %s FE/t). Brownout: %s.", where, in, need,
                        net.minecraft.network.chat.Component.translatableWithFallback("create_bulwark.economy.brownout." + effectiveBrownout().id(),
                                effectiveBrownout().id()))
                : net.minecraft.network.chat.Component.translatableWithFallback("create_bulwark.economy.alert_low",
                        "Shield at %s: FE store empty in %s s (intake %s FE/t, draw %s FE/t). Feed more FE or lower strength or size.",
                        where, String.format(java.util.Locale.ROOT, "%.0f", secs), in, String.format(java.util.Locale.ROOT, "%.0f", draw));
        Vec3 at = WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos()));
        sound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_LOW_ENERGY.get(), 1.0f, 1.0f);
        java.util.UUID owner = PassageStore.owner(be);
        for (net.minecraft.server.level.ServerPlayer pl : level.players()) {
            double d2 = pl.position().distanceToSqr(at);
            if (d2 <= 32 * 32 || owner != null && owner.equals(pl.getUUID()) && d2 <= 128 * 128) {
                pl.displayClientMessage(msg, true);
            }
        }
    }

    private void updateEnergyHysteresis() {
        int grace = BulwarkConfig.get(BulwarkConfig.ENERGY_STARVE_GRACE_TICKS);
        EnergyFunding.State state = EnergyFunding.advance(energyActualPaid, energyShortTicks, energyRule(), grace,
                feStored >= lastDemand * grace);
        energyActualPaid = state.actualPaid();
        energyFunded = state.funded();
        energyShortTicks = state.shortTicks();
    }

    public void postRefresh(BlockEntity be, BulwarkCoreHolder holder, ServerLevel level) {
        long now = level.getGameTime();
        if (now == lastPostTick) {
            return;
        }
        rollFcAccounting(now);
        lastPostTick = now;
        if (outboundTracePending && now - lastOutboundTrace >= 20) {
            lastOutboundTrace = now;
            outboundTracePending = false;
            Bulwark.LOG.info("[Bulwark outbound-trace] tick={} core={} shots={} refused={} spent={} stored={}/{} incomePerTick={} dischargePerTick={}",
                    now, be.getBlockPos().toShortString(), outboundPaid, outboundDenied, fmtLog(outboundSpent),
                    fmtLog(fcStored), fmtLog(fcCapacity()), fmtLog(lastIncome), fmtLog(dischargeLimit()));
        }
        if (now % 20 == 0) {
            double feCap = feCapacity();
            analyzerHistory.push((float) integrityFraction(), (float) (fcCapacity() > 0 ? fcStored / fcCapacity() : 0.0),
                    (float) (feCap > 0 ? feStored() / feCap : 0.0), (float) temperature());
            if (state.projecting()) {
                forecast.push(integrity, maxIntegrity, temperature());
            } else {
                forecast.clear();
            }
        }
        if (!linked()) {
            if (state != CoreState.OFFLINE || maxIntegrity != 0) {
                transitionState(CoreState.OFFLINE, "unlinked", level, be, holder);
                maxIntegrity = 0;
                integrity = 0;
                sync(level, be.getBlockPos(), now, true);
            }
            return;
        }
        if (fleetLeader != null && mirrorFleet(level, be, holder, now)) {
            return;
        }

        double incomeThisTick = fcIncomeOpen ? fcIncome : 0.0;
        double spentThisTick = fcSpentTotal;
        double leftover = fcIncomeOpen ? Math.max(0.0, fcIncome - fcSpent) : 0.0;
        double stored = Math.min(fcCapacity(), fcStored + leftover);
        double wasted = fcStored + leftover - stored;
        fcStored = stored;
        fcIncome = 0.0;
        fcSpent = 0.0;
        fcIncomeOpen = false;

        double ambient = ambient(level, be.getBlockPos());
        double coolCoef = coolingCoefficient();
        lastAmbient = ambient;
        temperature = temperature() - BulwarkMath.coolingPerSecond(temperature(), ambient, coolCoef) / 20.0;
        band = HeatBand.of(temperature,
                BulwarkConfig.get(BulwarkConfig.BAND_WARM), BulwarkConfig.get(BulwarkConfig.BAND_HOT),
                BulwarkConfig.get(BulwarkConfig.BAND_OVERHEAT), BulwarkConfig.get(BulwarkConfig.BAND_MELTDOWN));

        tickProtocol(level, be.getBlockPos(), now);
        governEnergy(level, be, now);
        rampPower();
        IntegrityBreakdown integrityFactors = integrityBreakdown();
        maxIntegrity = integrityFactors.total();
        double stateFactor = integrityFactors.resonance() * integrityFactors.heat() * integrityFactors.power();
        if (Double.isFinite(prevStateFactor) && integrity > 0) {
            integrity = EnergyModel.rescaleIntegrity(integrity, prevStateFactor, stateFactor, maxIntegrity);
            perkState.scaleDebt(prevStateFactor > 0 ? stateFactor / prevStateFactor : 1.0);
        } else if (integrity > maxIntegrity) {
            integrity = maxIntegrity;
        }
        prevStateFactor = stateFactor;
        if (!Double.isNaN(ownShare)) {
            integrity = Math.min(integrity, ownShare * maxIntegrity);
            lockoutTicks = Math.max(lockoutTicks, ownLockout);
            ownShare = Double.NaN;
        }

        boolean active = holder.bulwark$isActive();
        if (wardHolding && !active) {
            collapse(level, be, holder, "depleted", false);
        }
        if (generatorClass != null && active && lockoutTicks == 0 && coldStartTicks == 0 && !wardHolding
                && (state == CoreState.OFFLINE || state == CoreState.STANDBY) && maxIntegrity > 0
                && integrity < maxIntegrity * BulwarkConfig.get(BulwarkConfig.COLD_START_FRACTION)
                && (integrity <= 0 || now - lastHitTick >= BulwarkConfig.get(BulwarkConfig.REGEN_DELAY_TICKS))) {
            coldStartTicks = coldStartTotal();
        }
        if (state == CoreState.LOCKOUT && lockoutTicks > 0) {
        } else if (!active) {
            beamPending = 0;
            transitionState(standby ? CoreState.STANDBY : CoreState.OFFLINE,
                    standby ? "generator-inactive-standby" : "generator-inactive", level, be, holder);
        } else if (!hasPool()) {
            transitionState(CoreState.ONLINE, "no-integrity-pool", level, be, holder);
            integrity = 0;
        } else if (coldStartTicks > 0) {
            int total = coldStartTotal();
            coldStartTicks--;
            double target = maxIntegrity * BulwarkConfig.get(BulwarkConfig.COLD_START_FRACTION);
            integrity = Math.min(target, Math.max(0.0, integrity) + target / Math.max(1, total));
            transitionState(coldStartTicks > 0 ? CoreState.COLD_START : stateFor(integrityFraction()),
                    "cold-start", level, be, holder);
            if (coldStartTicks == 0) {
                perkState.risen();
                effects(level, be, false);
                event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.ONLINE, "online", 0f);
            }
        } else {
            regenLevel = level;
            regenPos = be.getBlockPos();
            if (sectorMode() && now % 10 == 0) {
                updateThreatFocus(level, be.getBlockPos());
            }
            if (beamPending > 0 && now >= beamDueTick) {
                flushBeam(level, be, holder);
                if (state == CoreState.LOCKOUT) {
                    return;
                }
            }
            updateEnergyHysteresis();
            if (!perkTick(level, be, holder, now)) {
                return;
            }
            regen(now);
            overchargeTick(now);
            if (fizzle && integrity >= maxIntegrity * BulwarkConfig.get(BulwarkConfig.SOFT_COLLAPSE_RECOVER)) {
                fizzle = false;
                com.en001.bulwark.core.FieldMetrics.inc("fizzle:recovered");
                lastSyncTick = Long.MIN_VALUE / 2;
            }
            panelTick(level, be, now);
            if (energyRule() && energyFunded < 0.999 && maxIntegrity > 0) {
                double remaining = integrity - EnergyModel.starveDrain(maxIntegrity, energyFunded, starveDrainPct());
                if (sectorMode() && remaining > 0) {
                    ensureSectors();
                    sectors.reconcile(remaining, maxIntegrity);
                }
                integrity = remaining;
                regenerating = false;
                if (integrity <= 0) {
                    integrity = 0;
                    collapse(level, be, holder, "unpowered");
                    return;
                }
            }
            if (sectorMode() && maxIntegrity > 0) {
                ensureSectors();
                sectors.balance(BulwarkConfig.get(BulwarkConfig.SECTOR_BALANCE) / 20.0);
                if (sectors.tickBoost()) {
                    integrity = sectors.total();
                    lastSyncTick = Long.MIN_VALUE / 2;
                }
                integrity = sectors.total();
            }
            if (shape.outerSpent() && integrity >= maxIntegrity * 0.999) {
                shape.setOuterSpent(false);
            }
            integrity = Math.min(integrity, maxIntegrity);
            transitionState(stateFor(integrityFraction()), "integrity-fraction", level, be, holder);
        }

        if (active != lastActive) {
            perkCues.reset();
            forceSync();
            if (active) {
                if (!perkState.dawning()) {
                    sound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_ACTIVATE.get(), 1.4f, 1.0f);
                }
            } else if (state != CoreState.LOCKOUT) {
                sound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_DEACTIVATE.get(), 1.2f, 1.0f);
            }
            lastActive = active;
        }

        if (active && state != CoreState.LOCKOUT && band.ordinal() >= HeatBand.OVERHEAT.ordinal()) {
            overheatTicks++;
            boolean melting = band == HeatBand.MELTDOWN;
            if (melting || overheatTicks >= BulwarkConfig.get(BulwarkConfig.OVERHEAT_GRACE_TICKS)) {
                double remaining = integrity - EnergyModel.heatDrain(maxIntegrity,
                        BulwarkConfig.get(melting ? BulwarkConfig.MELTDOWN_DRAIN : BulwarkConfig.OVERHEAT_DRAIN));
                if (sectorMode() && remaining > 0) {
                    ensureSectors();
                    sectors.reconcile(remaining, maxIntegrity);
                }
                integrity = Math.max(0.0, remaining);
                regenerating = false;
                if (integrity <= 0) {
                    collapse(level, be, holder, "overheat");
                }
            }
        } else {
            overheatTicks = 0;
        }

        fcNetPerSecond = fcNetPerSecond * 0.9 + (incomeThisTick - wasted - spentThisTick) * 20.0 * 0.1;

        if (now % 10 == 0) {
            updateComparators(level, be);
        }
        updateModuleVisuals(level, be.getBlockPos());
        if (now % 20 == 0) {
            updateCapacitorVisuals(level);
            be.setChanged();
        }
        sync(level, be.getBlockPos(), now, false);
    }

    public HitOutcome onProjectileHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, Entity projectile, Vec3 normal,
                                     Vec3 local, Vec3 localNormal) {
        return onProjectileHit(level, be, holder, projectile, normal, local, localNormal, null, false);
    }

    public HitOutcome onProjectileHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, Entity projectile, Vec3 normal,
                                     Vec3 local, Vec3 localNormal, Vec3 worldHit, boolean discarding) {
        return onProjectileHit(level, be, holder, projectile, normal, local, localNormal, worldHit, discarding,
                projectile.getDeltaMovement());
    }

    public HitOutcome onProjectileHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, Entity projectile, Vec3 normal,
                                     Vec3 local, Vec3 localNormal, Vec3 worldHit, boolean discarding, Vec3 move) {
        Fleet fleet = fleetLeader == null ? null : fleet(level, be.getBlockPos());
        if (fleet != null) {
            com.en001.bulwark.core.FieldMetrics.inc("fleet:forward");
            return fleet.a().onProjectileHit(level, fleet.be(), fleet.holder(), projectile, normal, shifted(local, fleet.shift()),
                    localNormal, worldHit, discarding, move);
        }
        hitLocal = local;
        hitNormal = localNormal;
        hitSource = net.minecraft.world.entity.EntityType.getKey(projectile.getType()).toString();
        if (!linked() || !hasPool()) {
            return HitOutcome.PASS;
        }
        long now = level.getGameTime();
        boolean incoming = normal == null || PassageMath.incoming(move.x, move.y, move.z, normal.x, normal.y, normal.z);
        ShotPolicy.FieldState fs = state == CoreState.LOCKOUT ? ShotPolicy.FieldState.LOCKOUT
                : coldStartTicks > 0 ? ShotPolicy.FieldState.COLD_START : ShotPolicy.FieldState.UP;
        boolean allied = incoming && fs != ShotPolicy.FieldState.LOCKOUT && !frequencyKey.isEmpty()
                && Affiliation.alliedOrigin(level, be, this, projectile);
        boolean hostileOutbound = !incoming && Affiliation.hostileOutboundOrigin(level, be, this, projectile);
        ShotPolicy.ShotClass cls = ShotPolicy.classify(incoming, allied, hostileOutbound);
        PassageRules rules = com.en001.bulwark.field.PassageHooks.ready() ? PassageStore.get(be) : null;
        Boolean allow = rules == null ? null : rules.allows(PassageRules.Category.PROJECTILES, incoming, move.length());
        boolean open = local != null && sideOpenAt(local);
        boolean reflects = shape.reflects();
        if (reflects) {
            traceMirror(level, be, projectile, "hit",
                    "type={} incoming={} class={} fieldState={} normal={} local={} localNormal={} dot={} worldHit={} open={} allow={} discarding={}",
                    shape.typeId(), incoming, cls, fs, normal, local, localNormal, normal == null ? Double.NaN : move.dot(normal),
                    worldHit, open, allow, discarding);
        }
        if (ShotPolicy.mirrorOwnOutbound(cls, fs, reflects, allow, open)) {
            return mirrorOwnOutbound(level, be, projectile, normal, worldHit, discarding, now);
        }
        switch (ShotPolicy.decide(cls, fs, allow, open)) {
            case PASS -> {
                if (fs != ShotPolicy.FieldState.LOCKOUT && cls == ShotPolicy.ShotClass.ALLY_FREQUENCY) {
                    friendlyPasses++;
                    record(now, "friendly", 0f, true);
                    event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.FRIENDLY, "friendly", 0f);
                } else if (fs != ShotPolicy.FieldState.LOCKOUT) {
                    return projectilePass(level, be, now, open ? openSideReason(local) : "passage_rule", incoming);
                }
                return HitOutcome.LEAK;
            }
            case TURN_BACK -> {
                return HitOutcome.TURN_BACK;
            }
            case PAY_AND_PASS -> {
                double damage = DamagePipeline.forOwnShot(projectile, WorldPos.shieldVelocity(be, worldHit)).damage();
                if (payOutward(now, projectile.getId(), be.getBlockPos(), outboundShotCost(damage)) == HitOutcome.LEAK) {
                    return HitOutcome.LEAK;
                }
                return blockUnpaidShot(level, be, projectile, normal, worldHit);
            }
            default -> {
                if (open) {
                    return projectilePass(level, be, now, openSideReason(local), incoming);
                }
                return damageProjectile(level, be, holder, projectile, normal, worldHit, discarding, now);
            }
        }
    }

    private HitOutcome projectilePass(ServerLevel level, BlockEntity be, long now, String reason, boolean incoming) {
        record(now, reason, 0, true);
        passCue(level, be.getBlockPos(), "", 0, incoming);
        if (now - lastPassageTrace >= 20 && BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)) {
            lastPassageTrace = now;
            Bulwark.LOG.info("[Bulwark passage-trace] tick={} core={} projectile={} result={} incoming={} power={}",
                    now, be.getBlockPos().toShortString(), hitSource, reason, incoming, fmtLog(runningPower()));
        }
        return HitOutcome.LEAK;
    }

    private void passCue(ServerLevel level, BlockPos core, String type, float damage, boolean incoming) {
        Vec3 direction = hitNormal == null || !incoming ? hitNormal : hitNormal.reverse();
        eventAt(level, core, com.en001.bulwark.network.FieldEventPayload.LEAK, type, damage, hitLocal, direction, (byte) 0);
    }

    private String openSideReason(Vec3 local) {
        return (gateMask() & (1 << sectorAt(local))) != 0 ? "gate" : "sector_open";
    }

    private boolean sideOpenAt(Vec3 local) {
        int side = sectorAt(local);
        return (gateMask() & (1 << side)) != 0 || openedByFall(local);
    }

    public java.util.function.Predicate<Vec3> blastOpenings(ServerLevel level, BlockPos position) {
        Fleet fleet = fleet(level, position);
        return fleet == null ? this::blastSideOpen : local ->
                blastSideOpen(local) || fleet.a().blastSideOpen(shifted(local, fleet.shift()));
    }

    private boolean blastSideOpen(Vec3 local) {
        return (gateMask() != 0 || sectorMode() || wardHolding) && sideOpenAt(local);
    }

    private HitOutcome payOutward(long now, int projectileId, BlockPos core, double cost) {
        if (spendFc(cost, now, EnergyBudget.PulseUse.ACTION)) {
            outboundPaid++;
            outboundSpent += cost;
            outboundTracePending = BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE);
            addPulseHeat(cost);
            record(now, "outward_paid", (float) cost, true);
            com.en001.bulwark.core.FieldMetrics.inc("outward:paid");
            return HitOutcome.LEAK;
        }
        if (com.en001.bulwark.field.ImpactHooks.firstOutboundDenial(projectileId, core)) {
            outboundDenied++;
            outboundTracePending = BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE);
            record(now, "outward_unpaid", 0f, false);
            com.en001.bulwark.core.FieldMetrics.inc("outward:unpaid");
        }
        return HitOutcome.TURN_BACK;
    }

    private HitOutcome blockUnpaidShot(ServerLevel level, BlockEntity be, Entity projectile, Vec3 normal, Vec3 worldHit) {
        com.en001.bulwark.field.CannonShells.note(level, projectile, worldHit, normal == null ? null : normal.scale(-1),
                be.getBlockPos());
        com.en001.bulwark.field.ImpactHooks.markMirrorFailed(projectile);
        return HitOutcome.PASS;
    }

    public int payableOutboundShots(long now) {
        double cost = outboundShotCost(BulwarkConfig.get(BulwarkConfig.MIRROR_REF_DAMAGE));
        rollFcAccounting(now);
        return cost <= 0 ? com.en001.bulwark.network.FieldReport.PAYABLE_SHOTS_FREE
                : PulseModel.affordableShots(spendablePulse(EnergyBudget.PulseUse.ACTION), cost);
    }

    public long outboundPaid() {
        return outboundPaid;
    }

    public long outboundDenied() {
        return outboundDenied;
    }

    public double outboundSpent() {
        return outboundSpent;
    }

    private double outboundShotCost(double damage) {
        return PulseModel.outwardShotCost(fcCapacity(), damage, BulwarkConfig.get(BulwarkConfig.MIRROR_REF_DAMAGE),
                BulwarkConfig.get(BulwarkConfig.OUTWARD_SHOT_PULSE_FRACTION),
                BulwarkConfig.get(BulwarkConfig.OUTWARD_SHOT_MIN_FRACTION));
    }

    private long reflectTick = Long.MIN_VALUE;
    private int reflectsThisTick;
    private double lastArea;

    private HitOutcome damageProjectile(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, Entity projectile, Vec3 normal,
                                        Vec3 worldHit, boolean discarding, long now) {
        com.en001.bulwark.field.CannonShells.note(level, projectile, worldHit, normal, be.getBlockPos());
        DamagePipeline.Hit hit = DamagePipeline.forProjectile(projectile, normal);
        ShieldTypeDef t = shape.def();
        if (t != null && t.porous() && hit.damage() <= t.porousMaxDamage()) {
            record(now, "porous", (float) hit.damage(), true);
            Vec3 in = hitNormal == null ? new Vec3(0, -1, 0) : hitNormal.scale(-1);
            eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.LEAK, hit.typeId(), (float) hit.damage(), hitLocal, in, (byte) 0);
            return HitOutcome.LEAK;
        }
        ProjectilePolicy.Shot shot = com.en001.bulwark.field.CannonShells.shot(projectile);
        if (shape.reflects() && (!discarding || com.en001.bulwark.field.ImpactHooks.canPreserveDiscardingProjectile())) {
            if (tryMirror(level, be, projectile, normal, hit, shot, discarding, now)) {
                return HitOutcome.PASS;
            }
            com.en001.bulwark.field.ImpactHooks.markMirrorFailed(projectile);
        }
        if (!discarding && com.en001.bulwark.field.ImpactHooks.willBillByExplosion(level, projectile, shot)) {
            hit = new DamagePipeline.Hit(hit.typeId(), 0.0, hit.heatPer10(), hit.regenDelayTicks(), hit.panelScale());
        } else {
            Vec3 fieldVelocity = WorldPos.shieldVelocity(be, worldHit);
            if (fieldVelocity.lengthSqr() > 0) {
                hit = DamagePipeline.forProjectile(projectile, normal, fieldVelocity);
            }
        }
        return applyDamage(level, be, holder, hit, projectile);
    }

    private HitOutcome mirrorOwnOutbound(ServerLevel level, BlockEntity be, Entity projectile, Vec3 normal, Vec3 worldHit,
                                         boolean discarding, long now) {
        com.en001.bulwark.field.CannonShells.note(level, projectile, worldHit, normal, be.getBlockPos());
        DamagePipeline.Hit hit = DamagePipeline.forProjectile(projectile, normal);
        ProjectilePolicy.Shot shot = com.en001.bulwark.field.CannonShells.shot(projectile);
        boolean canPreserve = !discarding || com.en001.bulwark.field.ImpactHooks.canPreserveDiscardingProjectile();
        if (canPreserve && tryMirror(level, be, projectile, normal, hit, shot, discarding, now)) {
            record(now, "mirror_outbound", (float) hit.damage(), false);
            return HitOutcome.PASS;
        }
        com.en001.bulwark.field.ImpactHooks.markMirrorFailed(projectile);
        record(now, "mirror_outbound_failed", (float) hit.damage(), false);
        return HitOutcome.PASS;
    }

    private boolean tryMirror(ServerLevel level, BlockEntity be, Entity projectile, Vec3 normal, DamagePipeline.Hit hit,
                              ProjectilePolicy.Shot shot, boolean discarding, long now) {
        int n = com.en001.bulwark.field.ImpactHooks.reflections(projectile);
        if (now != reflectTick) {
            reflectTick = now;
            reflectsThisTick = 0;
        }
        traceMirror(level, be, projectile, "attempt",
                "damageType={} damage={} reflections={} thisTick={} maxPerTick={} shot={} discarding={} fcStored={} fcIncome={} fcSpent={} fcCapacity={}",
                hit.typeId(), hit.damage(), n, reflectsThisTick, BulwarkConfig.get(BulwarkConfig.MIRROR_MAX_PER_TICK), shot,
                discarding, fcStored, fcIncome, fcSpent, fcCapacity());
        if (!ProjectilePolicy.mayReflect(shot, n, reflectsThisTick, BulwarkConfig.get(BulwarkConfig.MIRROR_MAX_PER_TICK))) {
            traceMirror(level, be, projectile, "denied", "reason=reflection-limit");
            return false;
        }
        double cost = ProjectilePolicy.mirrorPulseCost(fcCapacity(), hit.damage(), n,
                BulwarkConfig.get(BulwarkConfig.MIRROR_BASE_PULSE_FRACTION), BulwarkConfig.get(BulwarkConfig.MIRROR_REF_DAMAGE),
                BulwarkConfig.get(BulwarkConfig.MIRROR_GROWTH), BulwarkConfig.get(BulwarkConfig.MIRROR_MIN_PULSE_FRACTION));
        if (!spendFc(cost, now, EnergyBudget.PulseUse.ACTION)) {
            traceMirror(level, be, projectile, "denied",
                    "reason=insufficient-pulse cost={} fcStored={} fcIncome={} fcSpent={} fcCapacity={}",
                    cost, fcStored, fcIncome, fcSpent, fcCapacity());
            return false;
        }
        addPulseHeat(cost);
        reflectsThisTick++;
        lastHitTick = now;
        record(now, "mirror", (float) cost, false);
        Vec3 back = hitNormal == null ? new Vec3(0, 1, 0) : hitNormal;
        Vec3 v = projectile.getDeltaMovement();
        if (!shape.onShip() && v.lengthSqr() > 1.0e-6) {
            back = v.normalize().scale(-1);
        }
        com.en001.bulwark.field.ImpactHooks.armReflect(projectile, hit.typeId(), (float) hit.damage(), hitLocal, back);
        traceMirror(level, be, projectile, "armed",
                "damageType={} damage={} cost={} eventDeferred=true reflectionCount={} direction={}",
                hit.typeId(), hit.damage(), cost, com.en001.bulwark.field.ImpactHooks.reflections(projectile), back);
        return true;
    }

    public void mirrorReflectionApplied(ServerLevel level, BlockEntity be, String damageType, float damage, Vec3 local, Vec3 direction) {
        eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.REFLECT, damageType, damage, local, direction, (byte) 0);
    }

    private long lastDeflectionEffect = Long.MIN_VALUE;

    public void deflectionApplied(ServerLevel level, BlockEntity be, Vec3 worldPoint, Vec3 relativeVelocity) {
        long now = level.getGameTime();
        if (now == lastDeflectionEffect) {
            return;
        }
        lastDeflectionEffect = now;
        Vec3 plot = com.en001.bulwark.util.WorldPos.toPlot(be, worldPoint);
        Vec3 tip = com.en001.bulwark.util.WorldPos.toPlot(be, worldPoint.add(relativeVelocity.normalize()));
        BlockPos core = be.getBlockPos();
        Vec3 at = plot.subtract(core.getX(), core.getY(), core.getZ());
        Vec3 dir = tip.subtract(plot).normalize();
        var event = new com.en001.bulwark.network.FieldEventPayload(core, com.en001.bulwark.network.FieldEventPayload.DEFLECT,
                "", (float) relativeVelocity.length(), (float) at.x, (float) at.y, (float) at.z, (float) dir.x, (float) dir.y, (float) dir.z, (byte) 0);
        new com.en001.bulwark.network.FieldMotionPayload(event).sendNear(level, worldPoint);
    }

    private static void traceMirror(ServerLevel level, BlockEntity be, Entity projectile, String phase, String details,
                                    Object... values) {
        com.en001.bulwark.core.FieldMetrics.inc("mirror:" + phase);
        if (!BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)) {
            return;
        }
        Object[] args = new Object[7 + values.length];
        args[0] = level.getGameTime();
        args[1] = be.getBlockPos().toShortString();
        args[2] = projectile.getId();
        args[3] = projectile.getType();
        args[4] = phase;
        args[5] = projectile.position();
        args[6] = projectile.getDeltaMovement();
        System.arraycopy(values, 0, args, 7, values.length);
        Bulwark.LOG.info("[Bulwark mirror-trace] tick={} core={} entity={} type={} phase={} pos={} velocity={} " + details, args);
    }

    public HitOutcome onBeamHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, String typeId, double damage,
                                Vec3 local, Vec3 localNormal) {
        return onBeamHit(level, be, holder, typeId, damage, local, localNormal,
                com.en001.bulwark.damage.DamagePipeline.BeamScale.NONE);
    }

    public HitOutcome onBeamHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, String typeId, double damage,
                                Vec3 local, Vec3 localNormal, com.en001.bulwark.damage.DamagePipeline.BeamScale scale) {
        Fleet fleet = fleetLeader == null ? null : fleet(level, be.getBlockPos());
        if (fleet != null) {
            return fleet.a().onBeamHit(level, fleet.be(), fleet.holder(), typeId, damage, shifted(local, fleet.shift()), localNormal,
                    scale);
        }
        hitSource = "beam";
        if (!linked() || !hasPool()) {
            return HitOutcome.PASS;
        }
        if (state == CoreState.LOCKOUT) {
            return HitOutcome.LEAK;
        }
        if (fizzle || local != null && (sideOpenAt(local) || panelStressOn() && panels.open(panelAt(local)))) {
            return HitOutcome.LEAK;
        }
        if (!(damage > 0) || !Double.isFinite(damage)) {
            return HitOutcome.PASS;
        }
        long now = level.getGameTime();
        if (beamPending > 0 && (now >= beamDueTick || !typeId.equals(beamType) || !scale.equals(beamScale))) {
            flushBeam(level, be, holder);
            if (state == CoreState.LOCKOUT || fizzle) {
                return HitOutcome.LEAK;
            }
        }
        if (beamPending == 0) {
            beamDueTick = now + 4;
            beamSamples = 0;
        }
        if (beamSamples == 0 || lastBeamSample != now) {
            beamSamples++;
            lastBeamSample = now;
        }
        beamType = typeId;
        beamScale = scale;
        beamPending += damage;
        beamLocal = local;
        beamNormal = localNormal;
        return HitOutcome.PASS;
    }

    private HitOutcome flushBeam(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder) {
        if (beamPending <= 0) {
            return HitOutcome.PASS;
        }
        double dmg = beamPending;
        beamPending = 0;
        hitSource = "beam";
        hitLocal = beamLocal;
        hitNormal = beamNormal;
        double before = integrity;
        HitOutcome out = applyDamage(level, be, holder, com.en001.bulwark.damage.DamagePipeline.forBeam(beamType, dmg, beamScale),
                null, beamScale.thermalShielding() ? beamSamples : 0);
        traceBeam(level, be, dmg, before, out);
        return out;
    }

    private void traceBeam(ServerLevel level, BlockEntity be, double gathered, double integrityBefore, HitOutcome out) {
        beamTraceDamage += gathered;
        if (out == HitOutcome.LEAK) {
            beamTraceLeaks++;
        }
        long now = level.getGameTime();
        if (!BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE) || (lastBeamTrace != Long.MIN_VALUE && now - lastBeamTrace < 20)) {
            return;
        }
        lastBeamTrace = now;
        Bulwark.LOG.info("[Bulwark beam-trace] tick={} core={} type={} beamDamage={} through={} lastStep={}->{} max={} heat={} breaches={} state={}",
                now, be.getBlockPos().toShortString(), beamType, fmtLog(beamTraceDamage), beamTraceLeaks, fmtLog(integrityBefore),
                fmtLog(integrity), fmtLog(maxIntegrity), fmtLog(temperature()), panels.openCount(), state);
        beamTraceDamage = 0;
        beamTraceLeaks = 0;
    }

    private final BlastTopUp blastTopUp = new BlastTopUp();

    public void onExplosion(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, float radius, double distance, long explosionKey,
                            Vec3 local, Vec3 localNormal) {
        Fleet fleet = fleetLeader == null ? null : fleet(level, be.getBlockPos());
        if (fleet != null) {
            fleet.a().onExplosion(level, fleet.be(), fleet.holder(), radius, distance, explosionKey, shifted(local, fleet.shift()), localNormal);
            return;
        }
        if (!linked() || !hasPool() || state == CoreState.LOCKOUT) {
            return;
        }
        DamagePipeline.Hit hit = DamagePipeline.forExplosion(radius, distance);
        if (hit.damage() > 0) {
            applyExplosionHit(level, be, holder, radius, distance, explosionKey, local, localNormal, hit, false);
        }
    }

    public boolean tryContainBlast(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, float radius,
                                   double distance, long explosionKey, Vec3 local, Vec3 localNormal) {
        Fleet fleet = fleet(level, be.getBlockPos());
        if (fleet != null) {
            return fleet.a().tryContainBlast(level, fleet.be(), fleet.holder(), radius, distance, explosionKey,
                    shifted(local, fleet.shift()), localNormal);
        }
        if (!linked() || !hasPool() || !state.projecting() || fizzle || blastSideOpen(local)) {
            return false;
        }
        DamagePipeline.Hit hit = DamagePipeline.forContainment(radius);
        long now = level.getGameTime();
        double remaining = blastTopUp.remaining(explosionKey, now, hit.damage());
        if (remaining <= 0) {
            return true;
        }
        double capacity = integrity;
        if (sectorMode()) {
            ensureSectors();
            capacity = sectors.pool(sectorAt(local));
        }
        double scaled = scaledDamage(hit.typeId(), remaining, local, now);
        if (!(capacity + overcharge > scaled) || !Double.isFinite(scaled)) {
            return false;
        }
        return applyExplosionHit(level, be, holder, radius, distance, explosionKey, local, localNormal, hit, true) == HitOutcome.PASS;
    }

    private HitOutcome applyExplosionHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, float radius,
                                         double distance, long explosionKey, Vec3 local, Vec3 localNormal,
                                         DamagePipeline.Hit hit, boolean contained) {
        long now = level.getGameTime();
        boolean first = explosionLedger.accept(explosionKey, now);
        double add = blastTopUp.add(explosionKey, now, hit.damage());
        if (add <= 0) {
            return HitOutcome.PASS;
        }
        com.en001.bulwark.core.FieldMetrics.inc(first ? "blast:first" : "blast:topup");
        if (contained) {
            com.en001.bulwark.core.FieldMetrics.inc("blast:contained");
        }
        if (first && BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)) {
            Bulwark.LOG.info("[Bulwark blast-trace] tick={} core={} radius={} distance={} raw={} add={} integrity={}/{} contained={}", now,
                    be.getBlockPos().toShortString(), radius, fmtLog(distance), fmtLog(hit.damage()), fmtLog(add), fmtLog(integrity),
                    fmtLog(maxIntegrity), contained);
        }
        hitLocal = local;
        hitNormal = localNormal;
        hitSource = "explosion";
        return applyDamage(level, be, holder, new DamagePipeline.Hit(hit.typeId(), add, hit.heatPer10(), hit.regenDelayTicks()), null);
    }

    private HitOutcome applyDamage(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, DamagePipeline.Hit hit, Entity projectile) {
        return applyDamage(level, be, holder, hit, projectile, 0);
    }

    private double heatFromHit(double damage, double heatPer10) {
        return damage / 10.0 * heatPer10 * tm(ShieldTypeDef::heat)
                * BulwarkMath.lerp(1.0, BulwarkConfig.get(BulwarkConfig.RESONANCE_HEAT_GAIN), resonance);
    }

    private HitOutcome applyDamage(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, DamagePipeline.Hit hit,
                                   Entity projectile, int beamTicks) {
        double before = integrity;
        ramShare = 0.0;
        HitOutcome out = landHit(level, be, holder, hit, projectile, beamTicks);
        returnRamEnergy(before - integrity, level.getGameTime());
        return out;
    }

    private HitOutcome landHit(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, DamagePipeline.Hit hit,
                               Entity projectile, int beamTicks) {
        if (Double.isNaN(hit.damage()) || hit.damage() < 0) {
            return HitOutcome.PASS;
        }
        if (hit.damage() > MAX_HIT) {
            hit = new DamagePipeline.Hit(hit.typeId(), MAX_HIT, hit.heatPer10(), hit.regenDelayTicks(), hit.panelScale());
        }
        long now = level.getGameTime();
        if (wardHolding && openedByFall(hitLocal)) {
            record(now, "sector_open", (float) hit.damage(), true);
            return HitOutcome.LEAK;
        }
        double dmg = scaledDamage(hit.typeId(), hit.damage(), hitLocal, now);
        com.en001.bulwark.api.ShieldDamageEvent apiEvent = com.en001.bulwark.api.BulwarkApi.post(new com.en001.bulwark.api.ShieldDamageEvent(
                view(level, be.getBlockPos()), hit.typeId(), dmg, projectile, hitLocal, hitLocal == null ? -1 : sectorAt(hitLocal)));
        if (apiEvent.isCanceled()) {
            record(now, "cancelled", 0f, false);
            return HitOutcome.PASS;
        }
        dmg = apiEvent.damage();
        double harmonics = BulwarkConfig.get(BulwarkConfig.ADAPTIVE_HARMONICS);
        if (harmonics > 0 && hit.typeId().equals(harmonicType) && now - harmonicTick <= BulwarkConfig.get(BulwarkConfig.HARMONICS_WINDOW)) {
            dmg *= 1.0 - harmonics;
            com.en001.bulwark.core.FieldMetrics.inc("harmonics:adapted");
        }
        harmonicType = hit.typeId();
        harmonicTick = now;
        double beamHeat = 0.0;
        if (beamTicks > 0) {
            beamHeat = heatFromHit(dmg, hit.heatPer10());
            double warm = BulwarkConfig.get(BulwarkConfig.BAND_WARM);
            double hot = BulwarkConfig.get(BulwarkConfig.BAND_HOT);
            double operatingTemperature = (warm + hot) * 0.5;
            double capacity = BulwarkMath.coolingPerSecond(operatingTemperature, lastAmbient, coolingCoefficient());
            if (!energyRule() || energyActualPaid >= 0.999) {
                dmg *= BulwarkMath.uncooledBeamShare(beamHeat, capacity, beamTicks, temperature(), operatingTemperature, hot);
            }
        }
        if (fizzle && (dmg > BulwarkConfig.get(BulwarkConfig.SOFT_COLLAPSE_MAX_HIT) || "explosion".equals(hitSource)
                || "beam".equals(hitSource))) {
            com.en001.bulwark.core.FieldMetrics.inc("fizzle:through");
            record(now, "fizzle", (float) dmg, true);
            if (projectile != null) {
                passCue(level, be.getBlockPos(), hit.typeId(), (float) dmg, true);
            }
            return HitOutcome.LEAK;
        }
        int panel = panelStressOn() ? panelAt(hitLocal) : -1;
        if (panel >= 0 && panels.open(panel) && !"explosion".equals(hitSource)) {
            com.en001.bulwark.core.FieldMetrics.inc("breach:through");
            record(now, "breach", (float) dmg, true);
            eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.LEAK, hit.typeId(), (float) dmg, hitLocal,
                    hitNormal == null ? new Vec3(0, -1, 0) : hitNormal.scale(-1), (byte) 0);
            return HitOutcome.LEAK;
        }
        double perkShare = 0.0;
        if (gateMask() == 0 || hitLocal == null || (gateMask() & (1 << sectorAt(hitLocal))) == 0) {
            if (!openSide(hitLocal)) {
                perkShare = payPerk(hit.typeId(), hit.damage(), hitLocal, now);
                dmg = deferHit(dmg, now);
                dmg = wardHit(dmg, now);
            }
        }
        com.en001.bulwark.damage.ProfileManager.DamageTypeDef dtype = com.en001.bulwark.damage.ProfileManager.type(hit.typeId());
        if (panel >= 0 && panels.add(panel, dmg * dtype.panelStress() * hit.panelScale()
                        / Math.max(1.0, maxIntegrity * BulwarkConfig.get(BulwarkConfig.PANEL_CAPACITY)),
                BulwarkConfig.get(BulwarkConfig.BREACH_SPREAD))) {
            breachAt[panel] = hitLocal;
            com.en001.bulwark.core.FieldMetrics.inc("breach:open");
            record(now, "breach_open", (float) dmg, false);
            com.en001.bulwark.api.BulwarkApi.post(new com.en001.bulwark.api.BreachEvent(view(level, be.getBlockPos()), -1, panel));
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        if (dtype.penetration() > 0 && dmg < integrity && level.random.nextDouble() < dtype.penetration()) {
            com.en001.bulwark.core.FieldMetrics.inc("hit:penetrated");
            if (sectorMode() && maxIntegrity > 0) {
                ensureSectors();
                sectors.damage(hitLocal == null ? SectorModel.FORE : sectorAt(hitLocal), dmg, BulwarkConfig.get(BulwarkConfig.SECTOR_SPILL));
                integrity = sectors.total();
            } else {
                integrity -= dmg;
            }
            regenerating = false;
            lastHitTick = now;
            record(now, "penetrated", (float) dmg, true);
            eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.LEAK, hit.typeId(), (float) dmg, hitLocal,
                    hitNormal == null ? new Vec3(0, -1, 0) : hitNormal.scale(-1), (byte) 0);
            return HitOutcome.LEAK;
        }
        if (overcharge > 0) {
            double left = absorbOvercharge(dmg);
            if (left <= 0) {
                lastHitTick = now;
                record(now, hit.typeId(), (float) dmg, false);
                eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.HIT, hit.typeId(), (float) dmg, hitLocal, hitNormal, (byte) 0);
                return HitOutcome.PASS;
            }
            dmg = left;
        }
        lastHitTick = now;
        regenDelayOverride = hit.regenDelayTicks();
        hits++;
        lastDamage = (float) dmg;
        lastType = hit.typeId();
        double heat = beamTicks > 0 ? beamHeat : heatFromHit(dmg, hit.heatPer10());
        if (PerkState.warms(hit.typeId()) && shape.perk() != null
                && shape.perk().ability() == com.en001.bulwark.shape.PerkAbility.COOL_HITS) {
            heat *= 1.0 - perkShare;
        }
        temperature = temperature() + heat;
        if (heat > 0) {
            heatCause = hit.typeId();
        }
        if (gateMask() != 0 && hitLocal != null && (gateMask() & (1 << sectorAt(hitLocal))) != 0) {
            record(now, "gate", (float) dmg, true);
            return HitOutcome.LEAK;
        }
        if (sectorMode() && maxIntegrity > 0) {
            return applySectorDamage(level, be, holder, hit, projectile, dmg, now);
        }
        if (dmg < integrity) {
            if (dmg >= Math.max(40.0, maxIntegrity * 0.1)) {
                hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_HIT_HEAVY.get(), (float) Math.min(2.5, 1.0 + dmg / maxIntegrity * 4));
            }
            integrity -= dmg;
            regenerating = false;
            record(now, hit.typeId(), (float) dmg, false);
            eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.HIT, hit.typeId(), (float) dmg, hitLocal, hitNormal,
                    (byte) (onWeakZone() ? com.en001.bulwark.network.FieldEventPayload.FLAG_WEAK_ZONE : 0));
            return HitOutcome.PASS;
        }
        ShieldTypeDef t = shape.def();
        if (t != null && t.layered() && !shape.outerSpent()) {
            shape.setOuterSpent(true);
            double overflow = Math.max(0.0, dmg - integrity) * BulwarkConfig.get(BulwarkConfig.LAYER_OVERFLOW_SHARE);
            integrity = Math.max(1.0, maxIntegrity * t.spill() - overflow);
            record(now, "layer_lost", (float) dmg, false);
            hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_LAYER_LOST.get(), 2.0f);
            regenerating = false;
            event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.LAYER_LOST, hit.typeId(), (float) dmg);
            sync(level, be.getBlockPos(), now, true);
            return HitOutcome.PASS;
        }
        event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.OVERFLOW, hit.typeId(), (float) dmg);
        hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_OVERFLOW.get(), 2.0f);
        double before = integrity;
        double excess = dmg > 0 ? (dmg - integrity) / dmg : 0.0;
        integrity = 0.0;
        record(now, hit.typeId(), (float) dmg, true);
        if (projectile != null) {
            projectile.setDeltaMovement(projectile.getDeltaMovement().scale(Math.max(0.2, excess)));
        }
        if (rescue(level, be, now, dmg - before)) {
            return HitOutcome.PASS;
        }
        if (lastStand(level, be, now)) {
            return HitOutcome.LEAK;
        }
        if (softCollapse(level, be, now, dmg)) {
            return HitOutcome.LEAK;
        }
        collapse(level, be, holder, "depleted", false);
        return HitOutcome.LEAK;
    }

    private HitOutcome applySectorDamage(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, DamagePipeline.Hit hit,
                                         Entity projectile, double dmg, long now) {
        ensureSectors();
        int s = hitLocal == null ? SectorModel.FORE : sectorAt(hitLocal);
        lastSector = s;
        SectorModel.Hit h = sectors.damage(s, dmg, BulwarkConfig.get(BulwarkConfig.SECTOR_SPILL));
        integrity = sectors.total();
        regenerating = false;
        if (h.wasDown()) {
            record(now, "sector_open", (float) dmg, true);
            return HitOutcome.LEAK;
        }
        if (h.fell()) {
            com.en001.bulwark.api.BulwarkApi.post(new com.en001.bulwark.api.BreachEvent(view(level, be.getBlockPos()), s));
        }
        if (!h.fell()) {
            if (dmg >= Math.max(40.0, maxIntegrity * 0.1)) {
                hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_HIT_HEAVY.get(), (float) Math.min(2.5, 1.0 + dmg / maxIntegrity * 4));
            }
            record(now, hit.typeId(), (float) dmg, false);
            eventAt(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.HIT, hit.typeId(), (float) dmg, hitLocal, hitNormal,
                    (byte) (onWeakZone() ? com.en001.bulwark.network.FieldEventPayload.FLAG_WEAK_ZONE : 0));
            return HitOutcome.PASS;
        }
        ShieldTypeDef t = shape.def();
        if (sectors.allDown()) {
            if (t != null && t.layered() && !shape.outerSpent()) {
                shape.setOuterSpent(true);
                sectors.reconcile(0, maxIntegrity);
                sectors.reconcile(maxIntegrity * t.spill(), maxIntegrity);
                integrity = sectors.total();
                record(now, "layer_lost", (float) dmg, false);
                hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_LAYER_LOST.get(), 2.0f);
                event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.LAYER_LOST, hit.typeId(), (float) dmg);
                sync(level, be.getBlockPos(), now, true);
                return HitOutcome.PASS;
            }
            event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.OVERFLOW, hit.typeId(), (float) dmg);
            hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_OVERFLOW.get(), 2.0f);
            integrity = 0.0;
            record(now, hit.typeId(), (float) dmg, true);
            if (projectile != null) {
                projectile.setDeltaMovement(projectile.getDeltaMovement().scale(Math.max(0.2, dmg > 0 ? h.lost() / dmg : 0)));
            }
            if (rescue(level, be, now, h.lost())) {
                return HitOutcome.PASS;
            }
            if (lastStand(level, be, now)) {
                return HitOutcome.LEAK;
            }
            collapse(level, be, holder, "depleted", false);
            return HitOutcome.LEAK;
        }
        event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.OVERFLOW, hit.typeId(), (float) dmg);
        hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_OVERFLOW.get(), 1.4f);
        record(now, "sector_down", (float) dmg, h.lost() > 1e-9);
        sync(level, be.getBlockPos(), now, true);
        if (h.lost() <= 1e-9) {
            return HitOutcome.PASS;
        }
        if (projectile != null) {
            projectile.setDeltaMovement(projectile.getDeltaMovement().scale(Math.max(0.2, h.lost() / dmg)));
        }
        return HitOutcome.LEAK;
    }

    private void updateThreatFocus(ServerLevel level, BlockPos core) {
        double[] c = fieldCentre();
        Vec3 centre = new Vec3(core.getX() + c[0], core.getY() + c[1], core.getZ() + c[2]);
        Vec3 o = com.en001.bulwark.util.WorldPos.of(level, centre);
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos r : relays) {
            if (level.isLoaded(r) && level.getBlockEntity(r) instanceof com.en001.bulwark.content.module.ThreatRelayBlockEntity t
                    && t.nearestHostilePos() != null) {
                double d = t.nearestHostilePos().distanceToSqr(o);
                if (d < bestD) {
                    bestD = d;
                    best = t.nearestHostilePos();
                }
            }
        }
        if (best == null) {
            setFocusSector(-1);
            return;
        }
        Vec3 ex = com.en001.bulwark.util.WorldPos.of(level, centre.add(1, 0, 0)).subtract(o);
        Vec3 ey = com.en001.bulwark.util.WorldPos.of(level, centre.add(0, 1, 0)).subtract(o);
        Vec3 ez = com.en001.bulwark.util.WorldPos.of(level, centre.add(0, 0, 1)).subtract(o);
        Vec3 d = best.subtract(o);
        int fx = 0, fz = -1;
        if (lensAim != null && lensAim.getAxis() != net.minecraft.core.Direction.Axis.Y) {
            fx = lensAim.getStepX();
            fz = lensAim.getStepZ();
        }
        setFocusSector(SectorModel.classifyWorld(new double[]{d.x, d.y, d.z}, new double[]{ex.x, ex.y, ex.z},
                new double[]{ey.x, ey.y, ey.z}, new double[]{ez.x, ez.y, ez.z}, fx, fz));
    }

    public void setGate(int sector, boolean open) {
        if (sector < 0 || sector >= SectorModel.COUNT) {
            return;
        }
        int m = open ? gateMask | (1 << sector) : gateMask & ~(1 << sector);
        if (m != gateMask) {
            gateMask = m;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public void clearGates() {
        if (gateMask != 0) {
            gateMask = 0;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public int gateMask() {
        return gateMask | linkGates | brownoutGates;
    }

    public int brownoutGateMask() {
        return brownoutGates;
    }

    public int savedGateMask() {
        return gateMask;
    }

    public int linkGateMask() {
        return linkGates;
    }

    public void setSavedGates(int mask) {
        int m = mask & 0x3F;
        if (m != gateMask) {
            gateMask = m;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public boolean sectorMode() {
        return !wardHolding && config.sectorsEnabled(BulwarkConfig.get(BulwarkConfig.SECTOR_MODE));
    }

    public boolean setSectorMode(boolean on) {
        boolean was = sectorMode();
        boolean changed = config.setSectors(on);
        if (was == on) {
            return changed;
        }
        if (on) {
            pendingSectorFill = null;
            double frac = maxIntegrity > 0 ? Math.max(0, Math.min(1, integrity / maxIntegrity)) : 1.0;
            double[] fills = new double[SectorModel.COUNT];
            java.util.Arrays.fill(fills, frac);
            sectors.loadFractions(fills, 0, maxIntegrity);
            sectors.reconcile(integrity, maxIntegrity);
        } else if (maxIntegrity > 0 && sectors.max() > 0 && pendingSectorFill == null) {
            integrity = Math.max(0, Math.min(maxIntegrity, sectors.total()));
        }
        configChanged();
        return true;
    }

    public SectorModel sectors() {
        ensureSectors();
        return sectors;
    }

    public int lastSector() {
        return lastSector;
    }

    public void setFocusSector(int sector) {
        focusSector = sector >= 0 && sector < SectorModel.COUNT ? sector : -1;
    }

    public int focusSector() {
        return focusSector;
    }

    private void ensureSectors() {
        if (pendingSectorFill != null && maxIntegrity > 0) {
            sectors.loadFractions(pendingSectorFill, pendingSectorDown, maxIntegrity);
            pendingSectorFill = null;
        }
        sectors.reconcile(integrity, maxIntegrity);
    }

    private double[] fieldCentre() {
        com.en001.bulwark.shape.ShapeSpec f = shape.fitted();
        if (f != null && f.kind() != com.en001.bulwark.shape.ShapeKind.HULL) {
            double[] b = f.bounds();
            return new double[]{(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2};
        }
        return new double[]{0.5, 0.5, 0.5};
    }

    public static final int BOOST_TICKS = 60;

    public int sectorToward(double dx, double dy, double dz) {
        int fx = 0, fz = -1;
        if (lensAim != null && lensAim.getAxis() != net.minecraft.core.Direction.Axis.Y) {
            fx = lensAim.getStepX();
            fz = lensAim.getStepZ();
        }
        return SectorModel.classify(dx, dy, dz, fx, fz);
    }

    public boolean boostSector(int s) {
        if (!sectorMode() || maxIntegrity <= 0 || !(state == CoreState.ONLINE || state == CoreState.STRAINED || state == CoreState.CRITICAL)) {
            return false;
        }
        ensureSectors();
        if (!sectors.boost(s, BOOST_TICKS)) {
            return false;
        }
        integrity = sectors.total();
        lastSyncTick = Long.MIN_VALUE / 2;
        return true;
    }

    public void setSectorWeights(double[] w) {
        if (sectors.setWeights(w)) {
            integrity = sectors.total();
            lastSyncTick = Long.MIN_VALUE / 2;
        }
    }

    public int sectorAt(Vec3 local) {
        double[] c = fieldCentre();
        int fx = 0, fz = -1;
        if (lensAim != null && lensAim.getAxis() != net.minecraft.core.Direction.Axis.Y) {
            fx = lensAim.getStepX();
            fz = lensAim.getStepZ();
        }
        return SectorModel.classify(local.x - c[0], local.y - c[1], local.z - c[2], fx, fz);
    }

    private double scaledDamage(String damageType, double amount, Vec3 local, long now) {
        double base = baseDamage(damageType, amount, local);
        return base * perkCharge(damageType, local, base, now).multiplier();
    }

    private double baseDamage(String damageType, double amount, Vec3 local) {
        return Math.max(0.0, amount) * typeDamageMultiplier(damageType, local) * powerDamage() * tuning.multiplier(damageType)
                * protocol.damage(protocolTick);
    }

    private double typeDamageMultiplier(String damageType, Vec3 local) {
        ShieldTypeDef t = shape.def();
        if (t == null) {
            return 1.0;
        }
        double m = t.resistFor(damageType);
        ShapeSpec fitted = shape.fitted();
        if (fitted != null && local != null) {
            m *= t.zoneMultiplier(fitted.zone(local.x, local.y, local.z));
        }
        return m;
    }

    private record PerkCharge(double multiplier, double pulse, double full) {
        static final PerkCharge NONE = new PerkCharge(1.0, 0.0, 0.0);
    }

    private PerkCharge perkCharge(String damageType, Vec3 local, double base, long now) {
        ShieldTypeDef.Perk perk = shape.perk();
        if (perk == null) {
            return PerkCharge.NONE;
        }
        ShapeSpec fitted = shape.fitted();
        ShapeSpec.Zone zone = fitted == null || local == null ? null : fitted.zone(local.x, local.y, local.z);
        double weak = 1.0, strong = 1.0;
        double before = base * perk.resistFor(damageType) * perk.zoneFor(zone);
        for (double m : new double[]{perk.resistFor(damageType), perk.zoneFor(zone),
                perkState.multiplier(perk, damageType, before, maxIntegrity, zone == ShapeSpec.Zone.RIM, now)}) {
            weak *= Math.max(1.0, m);
            strong *= Math.min(1.0, m);
        }
        double needed = perk.pulseFor(base * weak, strong);
        if (needed <= 0) {
            return new PerkCharge(weak * strong, 0.0, 0.0);
        }
        double affordable = Math.min(needed, availableFor(EnergyBudget.PulseUse.ACTION, now));
        return new PerkCharge(weak * ShieldTypeDef.Perk.paidMultiplier(strong, needed, affordable), affordable, needed);
    }

    private double payPerk(String damageType, double amount, Vec3 local, long now) {
        ShieldTypeDef.Perk perk = shape.perk();
        if (perk == null) {
            return 0.0;
        }
        double base = baseDamage(damageType, amount, local);
        PerkCharge charge = perkCharge(damageType, local, base, now);
        if (charge.pulse() > 0) {
            addPulseHeat(takeFc(charge.pulse(), now));
            com.en001.bulwark.core.FieldMetrics.inc("perk:paid");
        }
        double share = charge.full() > 0 ? charge.pulse() / charge.full() : 0.0;
        boolean ram = perk.ability() == com.en001.bulwark.shape.PerkAbility.RAM_ENERGY;
        if (ram && PerkState.collision(damageType)) {
            ramShare = share * BulwarkMath.clamp(perk.param("fe_share", 0.5), 0, 1);
        }
        perkState.landed(perk, damageType, share > 0 && !ram, now);
        return share;
    }

    private double ramShare;

    private void returnRamEnergy(double lost, long now) {
        double gain = ramShare * lost * (ramShare > 0 ? recoveryFePerPoint() : 0.0);
        ramShare = 0.0;
        double room = Math.max(0.0, feCapacity() - feStored);
        if (Double.isFinite(gain) && gain > 0 && room > 0) {
            feStored += Math.min(room, gain);
            perkState.used(now);
        }
    }

    private boolean openSide(Vec3 local) {
        if (!sectorMode() || maxIntegrity <= 0) {
            return false;
        }
        ensureSectors();
        return sectors.down(local == null ? SectorModel.FORE : sectorAt(local));
    }

    private double deferHit(double damage, long now) {
        ShieldTypeDef.Perk perk = shape.perk();
        if (perk == null || perk.ability() != com.en001.bulwark.shape.PerkAbility.ELASTIC || damage <= 0 || !Double.isFinite(damage)) {
            return damage;
        }
        double later = damage * BulwarkMath.clamp(perk.param("share", 0.5), 0, 0.9), price = perk.cost() * later;
        if (price > 0) {
            double paid = Math.min(price, availableFor(EnergyBudget.PulseUse.ACTION, now));
            later *= paid / price;
            addPulseHeat(takeFc(paid, now));
        }
        perkState.owe(perk, later);
        return damage - later;
    }

    private boolean perkTick(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, long now) {
        if (!wardTick(level, be, holder, now)) {
            return false;
        }
        double due = perkState.due();
        if (due > 0) {
            if (sectorMode()) {
                ensureSectors();
                sectors.damage(sectors.standing(lastSector), due, BulwarkConfig.get(BulwarkConfig.SECTOR_SPILL));
                integrity = sectors.allDown() ? 0.0 : sectors.total();
            } else {
                integrity -= due;
            }
            if (integrity <= 0) {
                integrity = 0;
                if (rescue(level, be, now, 0) || lastStand(level, be, now)) {
                    return true;
                }
                if (!sectorMode() && softCollapse(level, be, now, due)) {
                    perkState.fell();
                    return true;
                }
                collapse(level, be, holder, "depleted");
                return false;
            }
        }
        ShieldTypeDef.Perk perk = shape.perk();
        if (perk == null) {
            return true;
        }
        if (now % 5 == 0 && (perk.ability() == com.en001.bulwark.shape.PerkAbility.SLIPSTREAM
                || perk.ability() == com.en001.bulwark.shape.PerkAbility.DOCK
                || perk.ability() == com.en001.bulwark.shape.PerkAbility.RAM_ENERGY)) {
            perkState.moved(WorldPos.shieldVelocity(be, WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos()))).length() * 20.0,
                    perk.param("knock", 5), now);
        }
        if (now % 20 == 0) {
            com.en001.bulwark.field.PerkAuras.tick(level, be, this, perk, now);
        }
        perkSound(level, be, perk.ability(), now);
        return true;
    }

    private void perkSound(ServerLevel level, BlockEntity be, com.en001.bulwark.shape.PerkAbility ability, long now) {
        PerkCues.Cue cue = perkCues.step(ability, perkShown(now), perkState.usedAt(), now);
        if (cue == PerkCues.Cue.NONE) {
            return;
        }
        net.minecraft.sounds.SoundEvent s = cue == PerkCues.Cue.ENDS ? com.en001.bulwark.registry.BulwarkSounds.PERK_SILENT_END.get()
                : com.en001.bulwark.registry.BulwarkSounds.perk(ability);
        switch (ability) {
            case HIT_CAP, COOL_HITS, CHAIN_BLAST, ELASTIC, MEMORY, RAM_ENERGY -> hitSound(level, be, s, 0.8f);
            default -> sound(level, be, s, 0.9f, 1.0f);
        }
    }

    private boolean rescue(ServerLevel level, BlockEntity be, long now, double excess) {
        if (now - rescuedAt < BulwarkConfig.get(BulwarkConfig.EMERGENCY_COOLDOWN) && now >= rescuedAt || !(maxIntegrity > 0)) {
            return false;
        }
        var offer = com.en001.bulwark.content.energy.EmergencyRacks.find(level, be.getBlockPos(), now);
        EmergencyRules.Rescue r = offer == null ? null : EmergencyRules.rescue(offer.pulse(), excess, maxIntegrity,
                BulwarkConfig.get(BulwarkConfig.EMERGENCY_RESTORE_SHARE), fcCapacity() - fcStored);
        if (r == null) {
            return false;
        }
        offer.spend(now);
        rescuedAt = now;
        endStand();
        integrity = r.integrity();
        fcStored += r.pulse();
        perkState.fell();
        if (sectorMode()) {
            ensureSectors();
            sectors.reconcile(0, maxIntegrity);
            sectors.reconcile(integrity, maxIntegrity);
        }
        record(now, "rescued", (float) integrity, false);
        com.en001.bulwark.core.FieldMetrics.inc(offer.remote() ? "emergency-rack:remote" : "emergency-rack:own");
        hitSound(level, be, com.en001.bulwark.registry.BulwarkSounds.FIELD_RECHARGE_FULL.get(), 2.5f);
        event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.ONLINE, "rescued", 0f);
        com.en001.bulwark.core.io.FieldSignals.post(level, be.getBlockPos(), com.en001.bulwark.core.io.FieldSignals.Kind.RESCUED,
                offer.remote() ? "remote" : "own", integrity);
        sync(level, be.getBlockPos(), now, true);
        return true;
    }

    private BlockPos wardPos;
    private static final long NOT_SEEN = Long.MIN_VALUE / 2;
    private long wardSeen = NOT_SEEN;
    private double wardStore;
    private boolean wardHolding;

    public boolean wardAt(BlockPos plate, BlockPos core, long now) {
        BlockPos at = plate.subtract(core);
        if (!at.equals(wardPos)) {
            if (wardPos != null && now - wardSeen < 60 && now >= wardSeen) {
                return false;
            }
            wardPos = at;
            wardStore = 0;
        }
        wardSeen = now;
        return true;
    }

    private boolean warded(long now) {
        return wardPos != null && now - wardSeen < 60;
    }

    private double wardCapacity() {
        return maxIntegrity * BulwarkConfig.get(BulwarkConfig.WARD_STORE);
    }

    public double wardFill() {
        double c = wardCapacity();
        return wardPos == null || !(c > 0) ? 0 : BulwarkMath.clamp((wardHolding ? integrity : wardStore) / c, 0, 1);
    }

    public boolean wardHolding() {
        return wardHolding;
    }

    private double wardDistance(Vec3 local) {
        return wardPos == null || local == null ? Double.MAX_VALUE : local.distanceTo(Vec3.atCenterOf(wardPos));
    }

    public boolean openedByFall(Vec3 local) {
        return wardHolding ? wardDistance(local) >= BulwarkConfig.get(BulwarkConfig.WARD_RADIUS)
                : sectorMode() && sectors.down(sectorAt(local));
    }

    public boolean openedByFall(ServerLevel level, BlockPos self, Vec3 local) {
        Fleet fleet = fleet(level, self);
        return fleet == null ? openedByFall(local) : fleet.a().openedByFall(shifted(local, fleet.shift()));
    }

    private double wardHit(double dmg, long now) {
        if (!warded(now) || wardHolding) {
            return dmg;
        }
        WardRules.Cut cut = WardRules.soften(dmg, WardRules.weight(wardDistance(hitLocal), BulwarkConfig.get(BulwarkConfig.WARD_RADIUS)),
                BulwarkConfig.get(BulwarkConfig.WARD_SHARE), EmergencyRules.PULSE_PER_POINT, availableFor(EnergyBudget.PulseUse.ACTION, now));
        return cut.pulse() > 0 && payAura(cut.pulse(), now) ? dmg * cut.multiplier() : dmg;
    }

    private boolean lastStand(ServerLevel level, BlockEntity be, long now) {
        if (wardHolding || !warded(now) || !WardRules.ready(wardStore, wardCapacity())) {
            return false;
        }
        wardHolding = true;
        integrity = Math.min(wardStore, wardCapacity());
        regenerating = false;
        perkState.fell();
        record(now, "last_stand", (float) integrity, false);
        com.en001.bulwark.core.FieldMetrics.inc("ward:last-stand");
        sync(level, be.getBlockPos(), now, true);
        return true;
    }

    private void endStand() {
        if (wardHolding) {
            wardHolding = false;
            wardStore = 0;
        }
    }

    private boolean wardTick(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, long now) {
        if (wardSeen == NOT_SEEN && wardPos != null) {
            wardSeen = now;
        }
        double cap = wardCapacity();
        if (wardHolding) {
            integrity -= WardRules.fade(cap, BulwarkConfig.get(BulwarkConfig.WARD_TICKS));
            if (integrity <= 1.0e-6 || !warded(now)) {
                integrity = 0;
                collapse(level, be, holder, "depleted");
                return false;
            }
            return true;
        }
        wardStore = Math.min(wardStore, cap);
        if (warded(now) && integrityFraction() >= 0.5 && fcStored >= fcCapacity() * 0.5) {
            double points = WardRules.charge(wardStore, cap, BulwarkConfig.get(BulwarkConfig.WARD_RATE), EmergencyRules.PULSE_PER_POINT,
                    availableFor(EnergyBudget.PulseUse.ACTION, now));
            if (points > 0 && payAura(points * EmergencyRules.PULSE_PER_POINT, now)) {
                wardStore += points;
            }
        }
        return true;
    }

    private com.en001.bulwark.network.FieldReport.Ward wardReport(long now) {
        return wardPos == null || !warded(now) && !wardHolding ? com.en001.bulwark.network.FieldReport.Ward.NONE
                : new com.en001.bulwark.network.FieldReport.Ward(true, wardHolding, wardPos.getX() + 0.5f, wardPos.getY() + 0.5f, wardPos.getZ() + 0.5f,
                (float) (double) BulwarkConfig.get(BulwarkConfig.WARD_RADIUS), (float) wardFill());
    }

    public boolean payAura(double pulse, long now) {
        if (pulse > 0 && availableFor(EnergyBudget.PulseUse.ACTION, now) + 1.0e-9 < pulse) {
            return false;
        }
        addPulseHeat(takeFc(pulse, now));
        return true;
    }

    public void perkOnUntil(long tick) {
        perkState.auraUntil(tick);
    }

    public void perkUsed(long now) {
        perkState.used(now);
    }

    public long ticksSinceHit(long now) {
        return now - lastHitTick;
    }

    public boolean perkHides(long now) {
        ShieldTypeDef.Perk perk = shape.perk();
        return perk != null && perkState.hidden(perk, lastHitTick, now);
    }

    public double perkShown(long now) {
        ShieldTypeDef.Perk perk = shape.perk();
        return perk == null ? 0.0 : perkState.charge(perk, maxIntegrity, lastHitTick, now);
    }

    private double perkRegen(double pointsPerTick, long now) {
        ShieldTypeDef.Perk perk = shape.perk();
        double m = perk == null ? 1.0 : perkState.regen(perk, now);
        double price = perk == null || m <= 1.0 ? 0.0 : perk.cost() * pointsPerTick * (m - 1.0);
        if (price <= 0) {
            return m;
        }
        double paid = Math.min(price, availableFor(EnergyBudget.PulseUse.REGEN, now));
        takeFc(paid, now);
        return 1.0 + (m - 1.0) * paid / price;
    }

    public void collapse(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, String reason) {
        collapse(level, be, holder, reason, true);
    }

    public void collapse(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder, String reason, boolean deactivateNow) {
        overcharge = 0;
        fizzle = false;
        endStand();
        panels.clear();
        long now = level.getGameTime();
        lastCollapseReason = collapseReasonCode(reason);
        switch (reason == null ? "" : reason) {
            case "unpowered" -> record(now, "unpowered", 0f, true);
            case "overheat" -> record(now, "overheat", 0f, true);
            case "depleted" -> record(now, "depleted", 0f, true);
            default -> {
            }
        }
        beamPending = 0;
        long window = BulwarkConfig.get(BulwarkConfig.FATIGUE_WINDOW_TICKS);
        int recent = 1;
        List<Long> kept = new ArrayList<>();
        for (long t : collapseTimes) {
            if (now - t <= window) {
                kept.add(t);
                recent++;
            }
        }
        kept.add(now);
        collapseTimes = kept.stream().mapToLong(Long::longValue).toArray();
        lockoutTicks = generatorClass != null ? Math.max(1, generatorClass.lockoutTicks())
                : BulwarkMath.lockoutTicks(BulwarkConfig.get(BulwarkConfig.LOCKOUT_TICKS),
                BulwarkConfig.get(BulwarkConfig.LOCKOUT_PER_COLLAPSE_TICKS),
                BulwarkConfig.get(BulwarkConfig.LOCKOUT_MAX_TICKS), recent);
        coldStartTicks = 0;
        integrity = 0.0;
        ShieldTypeDef.Perk fallen = shape.perk();
        perkState.fell();
        if (fallen != null && perkState.dawnReady(fallen, now) && payAura(fallen.param("reserve", 0.25) * fcCapacity(), now)) {
            perkState.startDawn(fallen, now);
            lockoutTicks = Math.max(1, (int) Math.round(lockoutTicks * fallen.param("share", 0.5)));
            com.en001.bulwark.core.FieldMetrics.inc("perk:second-dawn");
        }
        sectors.reconcile(0, maxIntegrity);
        resonance = 0.0;
        overheatTicks = 0;
        totalCollapses++;
        shape.setOuterSpent(false);
        transitionState(CoreState.LOCKOUT, reason, level, be, holder);
        effects(level, be, true);
        event(level, be.getBlockPos(), com.en001.bulwark.network.FieldEventPayload.COLLAPSE, reason, 0f);
        if (deactivateNow && holder.bulwark$isActive()) {
            holder.bulwark$deactivate(level);
        }
        long lastHitAge = lastHitTick == Long.MIN_VALUE ? -1 : Math.max(0, now - lastHitTick);
        Bulwark.LOG.info("[Bulwark] Field at {} collapsed ({}), lockout {} ticks, {} recent collapse(s); "
                        + "integrity={}/{}, upkeep={} FE/t, paid={} FE/t ({}%), store={}/{}, lastHit={} {} ({} ticks ago)",
                be.getBlockPos().toShortString(), reason, lockoutTicks, recent,
                fmtLog(integrity), fmtLog(maxIntegrity), fmtLog(lastUpkeep), fmtLog(lastSupply),
                Math.round(energyActualPaid * 100), fmtLog(feStored), fmtLog(feCapacity()), lastType, fmtLog(lastDamage), lastHitAge);
        sync(level, be.getBlockPos(), now, true);
    }

    private static String fmtLog(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private final com.en001.bulwark.core.io.FieldPorts ports = new com.en001.bulwark.core.io.FieldPorts(this);

    public com.en001.bulwark.core.io.FieldPorts ports() {
        return ports;
    }

    public List<BlockPos> sensors() {
        return sensors;
    }

    public net.minecraft.core.Direction hitSide(Vec3 at) {
        Vec3 hitLocal = at != null && Double.isFinite(at.x) && Double.isFinite(at.y) && Double.isFinite(at.z) ? at : this.hitLocal;
        if (hitLocal == null) {
            return null;
        }
        double cx = 0.5, cy = 0.5, cz = 0.5;
        com.en001.bulwark.shape.ShapeSpec f = shape.fitted();
        if (f != null && f.kind() != com.en001.bulwark.shape.ShapeKind.HULL) {
            double[] b = f.bounds();
            cx = (b[0] + b[3]) / 2;
            cy = (b[1] + b[4]) / 2;
            cz = (b[2] + b[5]) / 2;
        }
        return net.minecraft.core.Direction.getNearest(hitLocal.x - cx, hitLocal.y - cy, hitLocal.z - cz);
    }

    private void regen(long now) {
        if (wardHolding) {
            return;
        }
        if (maxIntegrity <= 0 || integrity >= maxIntegrity) {
            return;
        }
        if (energyRule() && energyActualPaid < 0.999) {
            return;
        }
        if (beamPending > 0) {
            return;
        }
        int delay = regenDelayOverride > 0 ? regenDelayOverride : BulwarkConfig.get(BulwarkConfig.REGEN_DELAY_TICKS);
        if (shape.perk() != null) {
            delay = perkState.regenDelay(shape.perk(), delay, availableFor(EnergyBudget.PulseUse.REGEN, now) > 0, now);
        }
        if (now - lastHitTick < delay) {
            return;
        }
        double heatMul = switch (band) {
            case NORMAL -> 1.0;
            case WARM -> BulwarkConfig.get(BulwarkConfig.WARM_REGEN);
            default -> 0.0;
        };
        if (heatMul <= 0) {
            return;
        }
        double usedCoils = Math.min(coilHealth, BulwarkConfig.get(BulwarkConfig.REGEN_MAX_COILS));
        if (generatorClass != null) {
            regenClass(now, usedCoils, heatMul);
            return;
        }
        double peakPct = BulwarkConfig.get(BulwarkConfig.REGEN_BASE_PCT) + usedCoils * BulwarkConfig.get(BulwarkConfig.REGEN_PER_COIL_PCT);
        double feedMul = BulwarkMath.regenFeedMultiplier(feedFieldCharge, feedFuel, resonance,
                BulwarkConfig.get(BulwarkConfig.FUEL_ONLY_REGEN), BulwarkConfig.get(BulwarkConfig.RESONANT_REGEN));
        if (!feedFieldCharge && !feedFuel) {
            return;
        }
        double points = maxIntegrity * peakPct / 100.0 / 20.0
                * BulwarkMath.regenShape(integrityFraction(), BulwarkConfig.get(BulwarkConfig.REGEN_FLOOR))
                * feedMul * heatMul * CrystalUses.regenMultiplier(frequencyKey);
        points = Math.min(points * tm(ShieldTypeDef::regen) * powerRegen(), maxIntegrity - integrity);
        double costPer = BulwarkConfig.get(BulwarkConfig.REGEN_FC_PER_POINT);
        if (costPer > 0) {
            double affordable = availableFor(EnergyBudget.PulseUse.REGEN, now) / costPer;
            points = Math.min(points, affordable);
            spendFc(points * costPer, now);
        }
        if (sectorMode()) {
            ensureSectors();
            sectors.regen(Math.max(0.0, points), focusSector, BulwarkConfig.get(BulwarkConfig.THREAT_FOCUS_SHARE),
                    BulwarkConfig.get(BulwarkConfig.SECTOR_REOPEN));
            integrity = sectors.total();
        } else {
            integrity += Math.max(0.0, points);
        }
        if (points > 0 && regenLevel != null) {
            if (!regenerating && integrity < maxIntegrity * 0.98) {
                regenerating = true;
                rechargeAnnounced = integrity < maxIntegrity * RECHARGE_ANNOUNCE_BELOW;
                if (rechargeAnnounced) {
                    eventAt(regenLevel, regenPos, com.en001.bulwark.network.FieldEventPayload.RECHARGE_START, "", (float) (integrity / maxIntegrity), null, null, (byte) 0);
                }
            } else if (regenerating && integrity >= maxIntegrity * 0.999) {
                regenerating = false;
                if (rechargeAnnounced) {
                    eventAt(regenLevel, regenPos, com.en001.bulwark.network.FieldEventPayload.RECHARGE_FULL, "", 1f, null, null, (byte) 0);
                }
                rechargeAnnounced = false;
            }
        }
    }

    private void regenClass(long now, double usedCoils, double heatMul) {
        if (!feedFieldCharge && !feedFuel) {
            return;
        }
        double common = maxIntegrity / 100.0 / 20.0
                * BulwarkMath.regenShape(integrityFraction(), BulwarkConfig.get(BulwarkConfig.REGEN_FLOOR))
                * heatMul * CrystalUses.regenMultiplier(frequencyKey) * tm(ShieldTypeDef::regen)
                * protocol.regen(ticksSinceHit(now), now);
        common *= perkRegen(common * (feedFuel ? generatorClass.regenPctPerSecond() : 0.0), now);
        double free = feedFuel ? common * generatorClass.regenPctPerSecond() : 0.0;
        double coil = common * usedCoils * BulwarkConfig.get(BulwarkConfig.REGEN_PER_COIL_PCT)
                * BulwarkMath.regenFeedMultiplier(feedFieldCharge, feedFuel, resonance,
                BulwarkConfig.get(BulwarkConfig.FUEL_ONLY_REGEN), BulwarkConfig.get(BulwarkConfig.RESONANT_REGEN));
        double room = Math.max(0.0, maxIntegrity - integrity);
        free = Math.min(free, room);
        if (free > 0 && energyRule()) {
            double perPoint = recoveryFePerPoint();
            if (perPoint > 0) {
                free = spend(FeLedger.Concept.RECOVERY, free * perPoint, now) / perPoint;
            }
        }
        coil = Math.min(coil, room - free);
        double costPer = BulwarkConfig.get(BulwarkConfig.REGEN_FC_PER_POINT);
        if (costPer > 0 && coil > 0) {
            coil = Math.min(coil, availableFor(EnergyBudget.PulseUse.REGEN, now) / costPer);
            spendFc(coil * costPer, now);
        }
        double points = Math.max(0.0, free) + Math.max(0.0, coil);
        if (sectorMode()) {
            ensureSectors();
            sectors.regen(points, focusSector, BulwarkConfig.get(BulwarkConfig.THREAT_FOCUS_SHARE),
                    BulwarkConfig.get(BulwarkConfig.SECTOR_REOPEN));
            integrity = sectors.total();
        } else {
            integrity += points;
        }
        if (points > 0 && regenLevel != null) {
            if (!regenerating && integrity < maxIntegrity * 0.98) {
                regenerating = true;
                rechargeAnnounced = integrity < maxIntegrity * RECHARGE_ANNOUNCE_BELOW;
                if (rechargeAnnounced) {
                    eventAt(regenLevel, regenPos, com.en001.bulwark.network.FieldEventPayload.RECHARGE_START, "", (float) (integrity / maxIntegrity), null, null, (byte) 0);
                }
            } else if (regenerating && integrity >= maxIntegrity * 0.999) {
                regenerating = false;
                if (rechargeAnnounced) {
                    eventAt(regenLevel, regenPos, com.en001.bulwark.network.FieldEventPayload.RECHARGE_FULL, "", 1f, null, null, (byte) 0);
                }
                rechargeAnnounced = false;
            }
        }
    }

    private boolean onWeakZone() {
        ShieldTypeDef t = shape.def();
        ShapeSpec fitted = shape.fitted();
        return t != null && fitted != null && hitLocal != null && t.zoneMultiplier(fitted.zone(hitLocal.x, hitLocal.y, hitLocal.z)) > 1.0;
    }

    public String frequencyKey() {
        return frequencyKey;
    }

    public void onRiftJump(ServerLevel level, BlockEntity be, BulwarkCoreHolder holder) {
        transitTicks = BulwarkConfig.get(BulwarkConfig.RIFT_TRANSIT_TICKS);
        temperature = temperature() + BulwarkConfig.get(BulwarkConfig.RIFT_SHOCK_C);
        heatCause = "rift";
        if (holder.bulwark$isActive()) {
            holder.bulwark$deactivate(level);
        }
        record(level.getGameTime(), "rift_jump", 0f, false);
    }

    public int friendlyPasses() {
        return friendlyPasses;
    }

    private boolean v2io$standby(ServerLevel level, BlockPos core) {
        return com.en001.bulwark.core.io.FieldLinks.standby(level, core);
    }

    private com.en001.bulwark.core.io.FieldLinks.Overrides v2io$inputs(ServerLevel level, BlockPos core) {
        com.en001.bulwark.core.io.FieldLinks.Overrides o = com.en001.bulwark.core.io.FieldLinks.overrides(level, core);
        if (o.style() != null) {
            styleId = o.style();
            styleColor = -1;
        }
        return o;
    }

    public String styleId() {
        return styleId;
    }

    public double nearestHostileDistance(ServerLevel level) {
        double best = -1;
        for (BlockPos p : relays) {
            if (level.getBlockEntity(p) instanceof com.en001.bulwark.content.module.ThreatRelayBlockEntity r) {
                double d = r.nearestHostileDistance();
                if (d >= 0 && (best < 0 || d < best)) {
                    best = d;
                }
            }
        }
        return best;
    }

    public boolean hostileDetected(ServerLevel level) {
        for (BlockPos p : relays) {
            if (level.getBlockEntity(p) instanceof com.en001.bulwark.content.module.ThreatRelayBlockEntity r && r.tracking()) {
                return true;
            }
        }
        return false;
    }

    private CoreState stateFor(double fraction) {
        if (fraction > 0.5) {
            return CoreState.ONLINE;
        }
        if (fraction >= 0.25) {
            return CoreState.STRAINED;
        }
        return CoreState.CRITICAL;
    }

    private void transitionState(CoreState next, String cause, ServerLevel level, BlockEntity be, BulwarkCoreHolder holder) {
        CoreState previous = state;
        if (previous == next) {
            return;
        }
        com.en001.bulwark.core.FieldMetrics.inc("state:" + next);
        com.en001.bulwark.core.FieldMetrics.inc("cause:" + cause);
        state = next;
        if (level != null && be != null) {
            com.en001.bulwark.api.BulwarkApi.post(new com.en001.bulwark.api.ShieldStateChangeEvent(view(level, be.getBlockPos()),
                    previous.name(), next.name(), cause));
        }
        if (BulwarkConfig.get(BulwarkConfig.DEBUG_FIELD_STATE_TRACE)) {
            Bulwark.LOG.info("[Bulwark state-trace] tick={} core={} from={} to={} cause={} active={} integrity={}/{} "
                            + "FE={}/{} upkeep={} paid={} funded={} shortTicks={} heat={} band={} lockout={} coldStart={}",
                    level.getGameTime(), be.getBlockPos().toShortString(), previous, next, cause,
                    holder != null && holder.bulwark$isActive(), fmtLog(integrity), fmtLog(maxIntegrity),
                    fmtLog(feStored), fmtLog(feCapacity()), fmtLog(lastUpkeep), fmtLog(lastSupply),
                    fmtLog(energyFunded), energyShortTicks, fmtLog(temperature()), band, lockoutTicks, coldStartTicks);
        }
    }

    private void rollFcAccounting(long now) {
        if (fcAccountingTick == now) {
            return;
        }
        if (fcIncomeOpen) {
            double leftover = Math.max(0.0, fcIncome - fcSpent);
            fcStored = Math.min(fcCapacity(), fcStored + leftover);
        }
        fcIncome = 0.0;
        fcSpent = 0.0;
        fcSpentTotal = 0.0;
        fcDischarged = 0.0;
        fcIncomeOpen = false;
        fcAccountingTick = now;
    }

    private double availableFc(long now) {
        rollFcAccounting(now);
        double fromStore = Math.min(Math.max(0.0, fcStored), Math.max(0.0, dischargeLimit() - fcDischarged));
        return fromStore + (fcIncomeOpen ? Math.max(0.0, fcIncome - fcSpent) : 0.0);
    }

    public double dischargeLimit() {
        return BulwarkConfig.get(BulwarkConfig.CORE_BUFFER_FC)
                + capacitorHealth * BulwarkConfig.get(BulwarkConfig.CAPACITOR_FC) * BulwarkConfig.get(BulwarkConfig.CAPACITOR_DISCHARGE_SHARE);
    }

    private double takeFc(double amount, long now) {
        rollFcAccounting(now);
        if (amount <= 0) {
            return 0.0;
        }
        double got = Math.min(amount, availableFc(now));
        double fromIncome = fcIncomeOpen ? Math.min(got, Math.max(0.0, fcIncome - fcSpent)) : 0.0;
        fcSpent += fromIncome;
        fcSpentTotal += got;
        double rest = got - fromIncome;
        if (rest > 0) {
            fcStored = Math.max(0.0, fcStored - rest);
            fcDischarged += rest;
        }
        return got;
    }

    private boolean spendFc(double amount, long now) {
        return spendFc(amount, now, null);
    }

    private boolean spendFc(double amount, long now, EnergyBudget.PulseUse use) {
        if (amount <= 0) {
            return true;
        }
        double can = use == null ? availableFc(now) : availableFor(use, now);
        if (can + 1.0e-9 < amount) {
            return false;
        }
        return ShotPolicy.paid(amount, takeFc(amount, now));
    }

    private double availableFor(EnergyBudget.PulseUse use, long now) {
        double discharge = availableFc(now);
        return Math.min(discharge, spendablePulse(use));
    }

    private double spendablePulse(EnergyBudget.PulseUse use) {
        double floor = EnergyBudget.pulseFloor(pulsePriority, use, fcCapacity(), BulwarkConfig.get(BulwarkConfig.PULSE_RESERVE_SHARE));
        double remainingIncome = fcIncomeOpen ? Math.max(0, fcIncome - fcSpent) : 0;
        return Math.max(0.0, fcStored + remainingIncome - floor);
    }

    private void addPulseHeat(double cost) {
        double h = PulseModel.actionHeat(cost, fcCapacity(), BulwarkConfig.get(BulwarkConfig.PULSE_HEAT_PER_CAPACITY)) * tm(ShieldTypeDef::heat);
        temperature = temperature() + h;
        if (h > 0) {
            heatCause = "pulse_action";
        }
    }

    private String heatCause = "";
    private double lastAmbient = 20.0;

    private byte[] offsetBytes() {
        int[] o = config.offset();
        return new byte[]{(byte) o[0], (byte) o[1], (byte) o[2]};
    }

    double coolingCoefficient() {
        return BulwarkConfig.get(BulwarkConfig.PASSIVE_COOLING)
                + effectiveFinFaces() * BulwarkConfig.get(BulwarkConfig.FIN_COOLING_PER_FACE);
    }

    public double effectiveFinFaces() {
        return BulwarkMath.effectiveFinFaces(radiatorFaces, BulwarkConfig.get(BulwarkConfig.MAX_FIN_FACES),
                BulwarkConfig.get(BulwarkConfig.FIN_FACE_FALLOFF));
    }

    private final List<Integer> dynamoDepths = new ArrayList<>();

    static double busTransfer(int segments, double lossPerSegment, double maxLoss) {
        double loss = Math.max(0, segments) * Math.max(0.0, lossPerSegment);
        return 1.0 - Math.min(Math.max(0.0, Math.min(1.0, maxLoss)), loss);
    }

    private double lastIncome;

    public double lastIncome() {
        return lastIncome;
    }

    private int kineticFlags;
    private BlockPos slowDynamo;
    private long lastKineticEvent = Long.MIN_VALUE / 2;

    public int kineticFlags() {
        return kineticFlags;
    }

    private double collectIncome(ServerLevel level) {
        double income = creativeCells * BulwarkConfig.get(BulwarkConfig.CREATIVE_CELL_FC);
        int flags = 0;
        slowDynamo = null;
        for (int i = 0; i < dynamos.size(); i++) {
            BlockEntity be = level.getBlockEntity(dynamos.get(i));
            if (be instanceof FieldDynamoBlockEntity dynamo) {
                int segments = i < dynamoDepths.size() ? dynamoDepths.get(i) : 0;
                income += dynamo.fcPerTick() * busTransfer(segments, BulwarkConfig.get(BulwarkConfig.BUS_LOSS_PER_SEGMENT),
                        BulwarkConfig.get(BulwarkConfig.BUS_MAX_LOSS));
                if (dynamo.overstressed()) {
                    flags |= com.en001.bulwark.network.FieldReport.Energy.KINETIC_OVERSTRESSED;
                } else if (dynamo.underspeed()) {
                    flags |= com.en001.bulwark.network.FieldReport.Energy.KINETIC_UNDERSPEED;
                    slowDynamo = dynamos.get(i);
                }
            } else {
                nextScanTick = Long.MIN_VALUE;
            }
        }
        if (flags != kineticFlags) {
            if ((flags & com.en001.bulwark.network.FieldReport.Energy.KINETIC_OVERSTRESSED) != 0
                    && (kineticFlags & com.en001.bulwark.network.FieldReport.Energy.KINETIC_OVERSTRESSED) == 0) {
                com.en001.bulwark.core.FieldMetrics.inc("kinetic:starving");
            }
            kineticFlags = flags;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        return income;
    }

    private void kineticEffects(ServerLevel level, BlockEntity be, long now) {
        if (kineticFlags == 0 || now - lastKineticEvent < 20 + level.random.nextInt(12)) {
            return;
        }
        lastKineticEvent = now;
        boolean starving = (kineticFlags & com.en001.bulwark.network.FieldReport.Energy.KINETIC_OVERSTRESSED) != 0;
        com.en001.bulwark.core.FieldMetrics.inc(starving ? "kinetic:starving-event" : "kinetic:underspeed-event");
        event(level, be.getBlockPos(), starving ? com.en001.bulwark.network.FieldEventPayload.STARVING
                : com.en001.bulwark.network.FieldEventPayload.UNDERSPEED, "", 0f);
        if (!starving && slowDynamo != null) {
            if (level.random.nextFloat() < 0.4f) {
                level.playSound(null, slowDynamo, com.en001.bulwark.registry.BulwarkSounds.MACHINE_STRAIN.get(), SoundSource.BLOCKS,
                        0.5f, 0.9f + level.random.nextFloat() * 0.2f);
            }
        }
    }

    public int generatorControlSignal(int actual) {
        return actual == 0 && linked() && pulseControl ? 15 : actual;
    }

    private boolean isStandby(ServerLevel level, BlockPos core) {
        pulseControl = false;
        for (BlockPos p : interfaces) {
            if (level.getBlockEntity(p) instanceof com.en001.bulwark.content.module.SignalInterfaceBlockEntity m && core.equals(m.bulwark$core())) {
                pulseControl |= m.pulseControl();
            }
        }
        boolean anyNetwork = false;
        long now = level.getGameTime();
        for (BlockPos p : relays) {
            if (level.getBlockEntity(p) instanceof com.en001.bulwark.content.module.ThreatRelayBlockEntity r && r.hasNetwork()) {
                anyNetwork = true;
                if (!r.wantsStandby(now)) {
                    return false;
                }
            }
        }
        return anyNetwork;
    }

    private boolean overOwnerLimit;

    public boolean overOwnerLimit() {
        return overOwnerLimit;
    }

    private boolean refusedByOwnerLimit(ServerLevel level, BlockPos core) {
        int limit = BulwarkConfig.get(BulwarkConfig.MAX_FIELDS_PER_OWNER);
        if (limit <= 0 || linked()) {
            return false;
        }
        BlockEntity self = level.getBlockEntity(core);
        java.util.UUID owner = self == null ? null : PassageStore.owner(self);
        if (owner == null) {
            return false;
        }
        int count = 0;
        for (ServerLevel l : level.getServer().getAllLevels()) {
            for (BlockEntity be : CoreRegistry.in(l)) {
                if (be != self && be instanceof BulwarkCoreHolder h && h.bulwark$assembly().linked() && owner.equals(PassageStore.owner(be))) {
                    count++;
                }
            }
        }
        return count >= limit;
    }

    private void scan(ServerLevel level, BlockPos core, long now) {
        boolean wasLinked = linked();
        scanModules(level, core, now);
        if (linked() != wasLinked) {
            level.invalidateCapabilities(core);
        }
    }

    private void scanModules(ServerLevel level, BlockPos core, long now) {
        boolean refused = refusedByOwnerLimit(level, core);
        if (refused != overOwnerLimit) {
            overOwnerLimit = refused;
            lastSyncTick = Long.MIN_VALUE / 2;
            if (refused) {
                com.en001.bulwark.Bulwark.LOG.info("[Bulwark] The Shield Generator at {} stays a plain field: its owner has reached "
                        + "caps.maxFieldsPerOwner ({})", core.toShortString(), BulwarkConfig.get(BulwarkConfig.MAX_FIELDS_PER_OWNER));
            }
        }
        if (refused) {
            moduleCount = 0;
            moduleCounts = java.util.Map.of();
            overCapacity = true;
            return;
        }
        int claimMode = claimMode(level, core);
        AssemblyScanner.Result r = AssemblyScanner.scan(level, core, now,
                BulwarkConfig.get(BulwarkConfig.MAX_BUS),
                generatorClass != null ? generatorClass.slots() : BulwarkConfig.get(BulwarkConfig.MAX_MODULES),
                BulwarkConfig.get(BulwarkConfig.REGEN_MAX_COILS), claimMode,
                generatorClass != null && generatorClass.vehicle()
                        ? java.util.Set.of(ModuleType.INTEGRITY_MATRIX, ModuleType.ENERGY_PORT) : java.util.Set.of(ModuleType.ENERGY_PORT));
        otherCores = r.otherCores();
        BlockPos leader = claimMode == AssemblyScanner.CLAIM_NONE ? sharedLeaderFor(level, core) : null;
        if (!java.util.Objects.equals(leader, fleetLeader)) {
            fleetLeader = leader;
            lastSyncTick = Long.MIN_VALUE / 2;
            com.en001.bulwark.core.FieldMetrics.inc(leader != null ? "fleet:follow" : "fleet:release");
        }
        FieldEnergy.reconcileBuses(level, core, r.buses(), now);
        dynamos.clear();
        dynamos.addAll(r.dynamos());
        dynamoDepths.clear();
        for (BlockPos d : r.dynamos()) {
            dynamoDepths.add(r.depth(d));
        }
        capacitors.clear();
        capacitors.addAll(r.capacitors());
        interfaces.clear();
        interfaces.addAll(r.interfaces());
        relays.clear();
        relays.addAll(r.relays());
        sensors.clear();
        sensors.addAll(r.sensors());
        frequencyKey = generatorClass != null && !generatorClass.joinsBus() ? linkedFrequency : r.frequency();
        if (!config.sectorsSet()) {
            config.setSectors(BulwarkConfig.get(BulwarkConfig.SECTOR_MODE));
        }
        lensPos = r.lens();
        projectorPos = r.projector();
        tablePos = r.table();
        com.en001.bulwark.content.shape.ShapeLensBlockEntity lensBe = r.lens() != null
                && level.getBlockEntity(r.lens()) instanceof com.en001.bulwark.content.shape.ShapeLensBlockEntity l ? l : null;
        com.en001.bulwark.content.module.PatternProjectorBlockEntity projBe = r.projector() != null
                && level.getBlockEntity(r.projector()) instanceof com.en001.bulwark.content.module.PatternProjectorBlockEntity pp
                && !(pp instanceof com.en001.bulwark.content.architect.ArchitectTableBlockEntity) ? pp : null;
        com.en001.bulwark.content.architect.ArchitectTableBlockEntity tableBe = r.table() != null
                && level.getBlockEntity(r.table()) instanceof com.en001.bulwark.content.architect.ArchitectTableBlockEntity t0 ? t0 : null;
        ConfigMerge.Result merged = ConfigMerge.scan(config, new ConfigMerge.Modules(
                lensBe != null, lensBe == null ? "" : lensBe.typeId(), lensBe == null ? 1.0 : lensBe.sizeScale(),
                projBe != null, projBe == null ? "" : projBe.cardStyle(),
                projBe == null ? ConfigMerge.Look.DEFAULT
                        : new ConfigMerge.Look(projBe.styleId(), projBe.color(), projBe.opacity(), projBe.speed(), projBe.scale()),
                tableBe != null, tableBe == null ? "" : tableBe.legacyShapeType(), tableBe == null ? 1.0 : tableBe.legacySize(),
                tableBe == null ? ConfigMerge.Look.DEFAULT
                        : new ConfigMerge.Look(tableBe.styleId(), tableBe.color(), tableBe.opacity(), tableBe.speed(), tableBe.scale())));
        if (merged.changed()) {
            lastSyncTick = Long.MIN_VALUE / 2;
            if (level.getBlockEntity(core) != null) {
                level.getBlockEntity(core).setChanged();
            }
        }
        if (merged.clearTableLegacy() && tableBe != null) {
            tableBe.clearLegacyShape();
        }
        if (merged.typeLock() != typeLock) {
            typeLock = merged.typeLock();
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        styleId = merged.styleId();
        styleColor = config.styleColor();
        styleOpacity = config.styleOpacity();
        styleSpeed = config.styleSpeed();
        styleScale = config.styleScale();
        if (lensBe != null) {
            lensBe.mirrorSize(config.shapeSize());
        }
        if (projBe != null) {
            projBe.mirror(config.styleId(), config.styleColor(), config.styleOpacity(), config.styleSpeed(), config.styleScale());
        }
        if (r.distributor() != null && level.getBlockEntity(r.distributor()) instanceof com.en001.bulwark.content.module.SectorDistributorBlockEntity d) {
            setSectorWeights(d.weights());
            setSectorStyles(d.styles());
        } else {
            setSectorWeights(null);
            setSectorStyles(null);
        }
        com.en001.bulwark.core.io.FieldLinks.Overrides io = v2io$inputs(level, core);
        int ps = com.en001.bulwark.core.io.FieldLinks.max(level, core, com.en001.bulwark.core.io.IoChannel.POWER);
        linkPower = ps > 0 ? EnergyModel.clampPower(com.en001.bulwark.core.io.FieldIo.sizeFor(ps)) : Double.NaN;
        int locks = (io.type() != null ? com.en001.bulwark.network.CoreStatusPayload.LOCK_TYPE : 0)
                | (!Double.isNaN(io.size()) ? com.en001.bulwark.network.CoreStatusPayload.LOCK_SIZE : 0)
                | (io.style() != null ? com.en001.bulwark.network.CoreStatusPayload.LOCK_STYLE : 0)
                | (!Double.isNaN(linkPower) ? com.en001.bulwark.network.CoreStatusPayload.LOCK_POWER : 0);
        if (merged.typeLock() == ConfigMerge.TypeLock.CARD) {
            locks |= com.en001.bulwark.network.CoreStatusPayload.CARD_TYPE;
        } else {
            locks |= com.en001.bulwark.network.CoreStatusPayload.TYPE_NEEDS_LENS;
        }
        if (projBe != null && !projBe.cardStyle().isEmpty()) {
            locks |= com.en001.bulwark.network.CoreStatusPayload.CARD_STYLE;
        }
        if (locks != lockMask) {
            lockMask = locks;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        int lg = com.en001.bulwark.core.io.FieldLinks.gates(level, core);
        if (lg != linkGates) {
            linkGates = lg;
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        String type = lensBe != null ? io.type(merged.type()) : merged.type();
        net.minecraft.core.Direction aim = lensBe != null ? lensBe.aim() : null;
        shape.configure(type, aim, io.size(config.shapeSize()) * brownoutSize, lensBe == null ? "" : lensBe.perkId());
        shape.setOffset(config.offset());
        lensAim = aim;
        matrices = r.count(ModuleType.INTEGRITY_MATRIX);
        coils = r.count(ModuleType.REGENERATOR_COIL);
        creativeCells = r.count(ModuleType.CREATIVE_FIELD_CELL);
        radiatorFaces = r.radiatorFaces();
        matrixHealth = r.health(ModuleType.INTEGRITY_MATRIX);
        coilHealth = r.health(ModuleType.REGENERATOR_COIL);
        capacitorHealth = r.health(ModuleType.FLYWHEEL_CAPACITOR);
        overchargeCoils = r.health(ModuleType.OVERCHARGE_COIL);
        moduleCount = r.total();
        moduleCounts = java.util.Map.copyOf(r.counts());
        if (r.slotsUsed() != slotsUsed || r.slotLimit() != slotLimit || !r.ignored().equals(ignoredModules)) {
            slotsUsed = r.slotsUsed();
            slotLimit = r.slotLimit();
            ignoredModules = r.ignored();
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        overCapacity = r.overCapacity();
        if (r.foreign() > 0 && r.foreignCore() != null && !r.foreignCore().equals(sharedWith)) {
            sharedWith = r.foreignCore();
            com.en001.bulwark.Bulwark.LOG.info("[Bulwark] The Shield Generator at {} shares its Field Bus with the one at {}: {} module(s) "
                    + "serve that one ({}).", core.toShortString(), sharedWith.toShortString(), r.foreign(),
                    multiCore == MultiCore.SHARED ? "one fleet field" : "each module serves the nearest generator");
        } else if (r.foreign() == 0) {
            sharedWith = null;
        }
        fcStored = Math.min(fcStored, fcCapacity());
    }

    private void event(ServerLevel level, BlockPos pos, byte type, String damageType, float damage) {
        eventAt(level, pos, type, damageType, damage, hitLocal, hitNormal, (byte) 0);
    }

    private final ImpactAggregator hitEvents = new ImpactAggregator();

    private void eventAt(ServerLevel level, BlockPos pos, byte type, String damageType, float damage, Vec3 at, Vec3 dir, byte flags) {
        if (type == com.en001.bulwark.network.FieldEventPayload.HIT) {
            hitEvents.add(damageType, damage, at == null ? null : new double[]{at.x, at.y, at.z},
                    dir == null ? null : new double[]{dir.x, dir.y, dir.z}, flags);
            return;
        }
        sendEvent(level, pos, type, damageType, damage, at, dir, flags);
    }

    private void flushHitEvents(ServerLevel level, BlockPos pos) {
        if (hitEvents.isEmpty()) {
            return;
        }
        for (ImpactAggregator.Entry e : hitEvents.drain()) {
            Vec3 at = e.at() == null ? null : new Vec3(e.at()[0], e.at()[1], e.at()[2]);
            Vec3 dir = e.dir() == null ? null : new Vec3(e.dir()[0], e.dir()[1], e.dir()[2]);
            com.en001.bulwark.core.io.FieldSignals.post(level, pos, new com.en001.bulwark.core.io.FieldSignals.Signal(
                    com.en001.bulwark.core.io.FieldSignals.Kind.HIT, e.damageType(), e.damage(), at, e.hits()));
            sendEvent(level, pos, com.en001.bulwark.network.FieldEventPayload.HIT, e.damageType(), (float) e.damage(), at, dir, e.flags());
        }
    }

    private void sendEvent(ServerLevel level, BlockPos pos, byte type, String damageType, float damage, Vec3 at, Vec3 dir, byte flags) {
        var kind = switch (type) {
            case com.en001.bulwark.network.FieldEventPayload.OVERFLOW, com.en001.bulwark.network.FieldEventPayload.LAYER_LOST ->
                    com.en001.bulwark.core.io.FieldSignals.Kind.BREAK;
            case com.en001.bulwark.network.FieldEventPayload.COLLAPSE -> com.en001.bulwark.core.io.FieldSignals.Kind.COLLAPSE;
            default -> null;
        };
        if (kind != null) {
            com.en001.bulwark.core.io.FieldSignals.post(level, pos, new com.en001.bulwark.core.io.FieldSignals.Signal(kind, damageType, damage, at));
        }
        long now = level.getGameTime();
        if (now != eventTick) {
            eventTick = now;
            eventsThisTick = 0;
        }
        if (++eventsThisTick > 6) {
            return;
        }
        Vec3 p = at == null ? new Vec3(Float.NaN, Float.NaN, Float.NaN) : at;
        Vec3 n = dir == null ? new Vec3(0, 1, 0) : dir;
        var event = new com.en001.bulwark.network.FieldEventPayload(pos,
                type, damageType, damage, (float) p.x, (float) p.y, (float) p.z, (float) n.x, (float) n.y, (float) n.z, flags);
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), event);
        com.en001.bulwark.visibility.FieldPresence.sendEvent(level, pos, event);
    }

    public void forceSync() {
        lastSyncTick = Long.MIN_VALUE / 2;
        nextScanTick = Long.MIN_VALUE;
    }

    private void updateComparators(ServerLevel level, BlockEntity core) {
        int value = hasPool() ? (int) Math.round(integrityFraction() * 15.0) : (state.projecting() ? 15 : 0);
        if (value == lastComparator) {
            return;
        }
        lastComparator = value;
        level.updateNeighbourForOutputSignal(core.getBlockPos(), core.getBlockState().getBlock());
    }

    private void updateModuleVisuals(ServerLevel level, BlockPos core) {
        ModuleVisuals.update(level, core, this);
    }

    private void updateCapacitorVisuals(ServerLevel level) {
        double cap = fcCapacity();
        int lvl = cap > 0 ? (int) Math.round(fcStored / cap * 4.0) : 0;
        if (lvl == lastCapacitorLevel) {
            return;
        }
        lastCapacitorLevel = lvl;
        for (BlockPos p : capacitors) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof FlywheelCapacitorBlock && s.getValue(FlywheelCapacitorBlock.CHARGE) != lvl) {
                level.setBlock(p, s.setValue(FlywheelCapacitorBlock.CHARGE, lvl), 3);
            }
        }
    }

    private final AnalyzerHistory analyzerHistory = new AnalyzerHistory();
    private final Forecast forecast = new Forecast();

    public double secondsToFall() {
        return forecast.fall();
    }

    public double secondsToOverheat() {
        return forecast.overheat(BulwarkConfig.get(BulwarkConfig.BAND_OVERHEAT));
    }

    public AnalyzerHistory analyzerHistory() {
        return analyzerHistory;
    }

    public float[] panelStressMap() {
        float[] out = new float[PanelStress.COUNT];
        for (int i = 0; i < out.length; i++) {
            out[i] = (float) panels.stress(i);
        }
        return out;
    }

    public long panelOpenMask() {
        return panels.openMask();
    }

    public float[] sectorFillMap() {
        float[] out = new float[SectorModel.COUNT];
        for (int i = 0; i < out.length; i++) {
            out[i] = sectorMode() && maxIntegrity > 0 ? (float) sectors.fill(i) : -1f;
        }
        return out;
    }

    private final PanelStress panels = new PanelStress();
    private final Vec3[] breachAt = new Vec3[PanelStress.COUNT];

    public int openBreaches() {
        return panels.openCount();
    }

    private boolean panelStressOn() {
        return BulwarkConfig.get(BulwarkConfig.PANEL_STRESS) && maxIntegrity > 0;
    }

    private int panelAt(Vec3 local) {
        if (local == null) {
            return -1;
        }
        double[] c = fieldCentre();
        return PanelStress.panelOf(local.x - c[0], local.y - c[1], local.z - c[2]);
    }

    private void panelTick(ServerLevel level, BlockEntity be, long now) {
        if (!panelStressOn()) {
            return;
        }
        int resealed = panels.tick(BulwarkConfig.get(BulwarkConfig.PANEL_DECAY) / 20.0, BulwarkConfig.get(BulwarkConfig.PANEL_RESEAL));
        if (resealed > 0) {
            com.en001.bulwark.core.FieldMetrics.inc("breach:resealed");
            lastSyncTick = Long.MIN_VALUE / 2;
        }
        if (now % 10 == 0 && panels.openCount() > 0) {
            for (int i = 0; i < PanelStress.COUNT; i++) {
                if (panels.open(i) && breachAt[i] != null) {
                    Vec3 w = WorldPos.of(level, Vec3.atLowerCornerOf(be.getBlockPos()).add(breachAt[i]));
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, w.x, w.y, w.z, 6, 0.35, 0.35, 0.35, 0.05);
                    level.sendParticles(ParticleTypes.SMOKE, w.x, w.y, w.z, 2, 0.2, 0.2, 0.2, 0.01);
                }
            }
        }
    }

    private double overcharge;
    private double overchargeCoils;

    public double overcharge() {
        return overcharge;
    }

    private void overchargeTick(long now) {
        if (maxIntegrity <= 0) {
            overcharge = 0;
            return;
        }
        overcharge = Math.max(0.0, overcharge - maxIntegrity * BulwarkConfig.get(BulwarkConfig.OVERCHARGE_DECAY) / 20.0);
        if (overchargeCoils <= 0 || integrity < maxIntegrity * 0.999) {
            return;
        }
        double cap = maxIntegrity * BulwarkConfig.get(BulwarkConfig.OVERCHARGE_MAX);
        double points = Math.min(cap - overcharge, maxIntegrity * BulwarkConfig.get(BulwarkConfig.OVERCHARGE_PER_COIL) * overchargeCoils / 20.0);
        if (points <= 0) {
            return;
        }
        double costPer = 2.0 * BulwarkConfig.get(BulwarkConfig.REGEN_FC_PER_POINT);
        if (costPer > 0) {
            points = Math.min(points, availableFor(EnergyBudget.PulseUse.REGEN, now) / costPer);
            if (points <= 0 || !spendFc(points * costPer, now, EnergyBudget.PulseUse.REGEN)) {
                return;
            }
        }
        overcharge += points;
    }

    private double absorbOvercharge(double dmg) {
        if (overcharge <= 0 || dmg <= 0) {
            return dmg;
        }
        double take = Math.min(overcharge, dmg);
        overcharge -= take;
        com.en001.bulwark.core.FieldMetrics.inc("overcharge:absorbed");
        return dmg - take;
    }

    private String hitSource = "";

    private void record(long now, String type, float dmg, boolean leaked) {
        int sector = hitLocal == null ? -1 : sectorAt(hitLocal);
        log.addFirst(new LogEntry(now, type, dmg, leaked, sector, hitSource == null ? "" : hitSource));
        while (log.size() > 64) {
            log.removeLast();
        }
    }

    private void effects(ServerLevel level, BlockEntity be, boolean collapse) {
        Vec3 c = WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos()));
        if (collapse) {
            level.playSound(null, c.x, c.y, c.z, com.en001.bulwark.registry.BulwarkSounds.FIELD_COLLAPSE.get(), SoundSource.BLOCKS, 2.5f, 1.0f);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 60, 1.2, 1.2, 1.2, 0.35);
            AABB b = renderBounds(be);
            if (b != null) {
                var rnd = level.getRandom();
                for (int i = 0; i < 90; i++) {
                    double x = b.minX + rnd.nextDouble() * b.getXsize();
                    double y = b.minY + rnd.nextDouble() * b.getYsize();
                    double z = b.minZ + rnd.nextDouble() * b.getZsize();
                    switch (rnd.nextInt(3)) {
                        case 0 -> x = rnd.nextBoolean() ? b.minX : b.maxX;
                        case 1 -> y = rnd.nextBoolean() ? b.minY : b.maxY;
                        default -> z = rnd.nextBoolean() ? b.minZ : b.maxZ;
                    }
                    Vec3 w = WorldPos.of(level, new Vec3(x, y, z));
                    level.sendParticles(ParticleTypes.END_ROD, w.x, w.y, w.z, 1, 0, 0, 0, 0.02);
                }
            }
        } else {
            level.playSound(null, c.x, c.y, c.z, com.en001.bulwark.registry.BulwarkSounds.FIELD_ONLINE.get(), SoundSource.BLOCKS, 1.5f, 1.0f);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 20, 0.6, 0.6, 0.6, 0.2);
        }
    }

    private static void sound(ServerLevel level, BlockEntity be, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
        Vec3 c = WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos()));
        level.playSound(null, c.x, c.y, c.z, s, SoundSource.BLOCKS, volume, pitch);
    }

    private void hitSound(ServerLevel level, BlockEntity be, net.minecraft.sounds.SoundEvent s, float volume) {
        Vec3 local = hitLocal == null ? new Vec3(0.5, 0.5, 0.5) : hitLocal;
        Vec3 w = WorldPos.of(level, Vec3.atLowerCornerOf(be.getBlockPos()).add(local));
        level.playSound(null, w.x, w.y, w.z, s, SoundSource.BLOCKS, volume, 0.9f + level.getRandom().nextFloat() * 0.2f);
    }

    private static AABB renderBounds(BlockEntity be) {
        if (be instanceof BulwarkCoreHolder holder) {
            return holder.bulwark$assembly().shape().worldRenderBounds(be.getBlockPos());
        }
        return null;
    }

    private static double ambient(ServerLevel level, BlockPos pos) {
        double base = BulwarkConfig.get(BulwarkConfig.AMBIENT_C);
        if (level.dimensionType().ultraWarm()) {
            return base + 40.0;
        }
        try {
            float t = level.getBiome(pos).value().getBaseTemperature();
            return base + (t - 0.8) * 20.0;
        } catch (Throwable e) {
            return base;
        }
    }

    private long hullSentVersion = Long.MIN_VALUE;

    private void syncHull(ServerLevel level, BlockPos pos) {
        double[] tris = shape.renderTriangles();
        long v = tris == null ? Long.MIN_VALUE : shape.version();
        if (v == hullSentVersion) {
            return;
        }
        hullSentVersion = v;
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), tris == null
                ? com.en001.bulwark.network.HullMeshPayload.clear(pos)
                : com.en001.bulwark.network.HullMeshPayload.of(pos, v, tris, shape.renderTriangleCount()));
    }

    private void sync(ServerLevel level, BlockPos pos, long now, boolean force) {
        syncHull(level, pos);
        if (!force && now - lastSyncTick < 10) {
            return;
        }
        int h = java.util.Objects.hash(styleId, styleColor, styleOpacity, styleSpeed, styleScale, state, lastCollapseReason,
                (int) (integrityFraction() * 200), (int) maxIntegrity, (int) (fcStored / 50),
                (int) temperature(), band, (int) (resonance * 20), moduleCount, (int) fcIncome, shape.typeId(), shape.version(),
                now < previewUntil ? previewStyle : "",
                (int) (shape.coverage() * 1000), sectorHash(), (int) (power() * 20), (int) lastUpkeep, (int) lastSupply,
                (int) lastBaseBurn, (int) (fcNetPerSecond / 10), (int) (energyFunded * 20), tuning.ordinal(), passageExtras, barrier,
                sectorStylesText(), (int) (feStored / Math.max(1.0, feCapacity()) * 50),
                (int) (runningPower() * 20), (int) (brownoutSize * 8), brownoutGates, governing, (int) (feInAvg / 5),
                brownout == null ? -1 : brownout.ordinal(), pulsePriority.ordinal(), protocol.chosen().ordinal(), protocol.running().ordinal(), forecast.fall() >= 0, secondsToOverheat() >= 0,
                shape.perk() == null ? -1 : shape.perk().ability().ordinal(), (int) (perkShown(now) * 10), wardPos, wardHolding, (int) (wardFill() * 20));
        boolean due = now - lastSyncTick >= 10 && h != lastSyncHash;
        boolean heartbeat = now - lastSyncTick >= 60;
        if (!force && !due && !heartbeat) {
            return;
        }
        lastSyncTick = now;
        lastSyncHash = h;
        CoreStatusPayload status = statusPayload(level, pos, now);
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), status);
        com.en001.bulwark.visibility.FieldPresence.publish(level, pos, status, shape.spec());
    }

    public void sendStatusTo(net.minecraft.server.level.ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (linked()) {
            PacketDistributor.sendToPlayer(player, statusPayload(level, pos, level.getGameTime()));
            double[] tris = shape.renderTriangles();
            if (tris != null) {
                PacketDistributor.sendToPlayer(player, com.en001.bulwark.network.HullMeshPayload.of(pos, shape.version(), tris,
                        shape.renderTriangleCount()));
            }
        }
    }

    private CoreStatusPayload statusPayload(ServerLevel level, BlockPos pos, long now) {
        var sizing = level.getBlockEntity(pos) instanceof com.en001.bulwark.field.ShieldSizing s ? s.bulwark$sizingSettings() : null;
        boolean onShip = sizing == null ? shape.onShip() : sizing.onShip();
        int flags = (hasPool() ? 1 : 0) | (overCapacity ? 2 : 0) | (feedFieldCharge ? 4 : 0) | (feedFuel ? 8 : 0)
                | (dynamos.isEmpty() && creativeCells == 0 ? 16 : 0) | (radiatorFaces == 0 ? 32 : 0)
                | (shape.inactiveHere() ? CoreStatusPayload.FLAG_SHAPE_INACTIVE : 0) | (onShip ? CoreStatusPayload.FLAG_ON_SHIP : 0);
        return new CoreStatusPayload(pos, (byte) state.ordinal(), (float) (integrity + overcharge), (float) maxIntegrity,
                (float) fcStored, (float) fcCapacity(), (float) fcNetPerSecond, (float) temperature(), (byte) band.ordinal(),
                (float) resonance, (byte) flags, (short) moduleCount, (short) Math.min(Short.MAX_VALUE, lockoutTicks + coldStartTicks),
                now < previewUntil ? previewStyle : styleId.isEmpty() && shape.def() != null ? shape.def().style() : styleId,
                styleColor, styleOpacity, styleSpeed, styleScale,
                shape.typeId(), shapeKind(), shapeParams(), (float) shape.coverage(), shape.version(), (float) shape.sizeScale(),
                weakZoneId(), typeFlags(), sectorDownByte(), sectorFillBytes(),
                (float) power(), (float) lastUpkeep, (float) lastSupply, (float) energyFunded, (byte) tuning.ordinal(), (byte) lockMask,
                passageExtras | barrier, sectorStylesText(), (float) feStored, (float) feCapacity(), fieldReport(now),
                sizing == null ? 0f : sizing.size(), sizing == null ? 0f : sizing.maximum(),
                generatorClass == null ? CoreStatusPayload.NO_CLASS : (byte) generatorClass.ordinal(), classInfo(onShip, now));
    }

    private CoreStatusPayload.ClassInfo classInfo(boolean onShip, long now) {
        if (generatorClass == null) {
            return CoreStatusPayload.ClassInfo.EMPTY;
        }
        double surface = hullSurface();
        com.en001.bulwark.shape.Measure m = onShip ? shape.measure() : null;
        return new CoreStatusPayload.ClassInfo((float) strengthCap(), (float) matrixHealth, (float) surface,
                generatorClass.vehicle() ? GeneratorClass.hardwareFor(generatorClass.maxStrength(), surface) : 0,
                generatorClass.vehicle() ? GeneratorClass.hardwareFor(power(), surface) : 0,
                m == null ? -1 : m.count(), m == null ? 0f : (float) (m.maxX - m.minX), m == null ? 0f : (float) (m.maxY - m.minY),
                m == null ? 0f : (float) (m.maxZ - m.minZ),
                shape.perk() == null ? (byte) 0 : (byte) shape.perk().ability().ordinal(), (float) perkShown(now));
    }

    private com.en001.bulwark.network.FieldReport fieldReport(long now) {
        List<com.en001.bulwark.network.FieldReport.Ignored> ig = new ArrayList<>();
        for (AssemblyScanner.IgnoredModule m : ignoredModules) {
            if (ig.size() >= com.en001.bulwark.network.FieldReport.MAX_IGNORED) {
                break;
            }
            ig.add(new com.en001.bulwark.network.FieldReport.Ignored((byte) m.type().ordinal(), (byte) m.reason().ordinal(), m.pos()));
        }
        byte lock = typeLock == null ? com.en001.bulwark.network.FieldReport.TYPE_UNKNOWN : switch (typeLock) {
            case CARD -> com.en001.bulwark.network.FieldReport.TYPE_BY_CARD;
            case NEEDS_LENS -> com.en001.bulwark.network.FieldReport.TYPE_NEEDS_LENS;
            case NEEDS_CARD -> com.en001.bulwark.network.FieldReport.TYPE_NEEDS_CARD;
        };
        IntegrityBreakdown factors = integrityBreakdown();
        return new com.en001.bulwark.network.FieldReport((short) Math.min(Short.MAX_VALUE, slotsUsed),
                (short) Math.min(Short.MAX_VALUE, slotLimit), lock, config.typeGrandfathered(), List.copyOf(ig),
                lastCollapseReason, (float) (feStored - lastUpkeep - lastBaseBurn), (float) lastBaseBurn, payableOutboundShots(now),
                (float) factors.matrices(), (float) factors.resonance(), (float) factors.crystals(), (float) factors.heat(),
                (float) factors.type(), (float) factors.power(), areaTable(), sectorMode(),
                new com.en001.bulwark.network.FieldReport.Heat((float) effectiveFinFaces(), (float) coolingCoefficient(),
                        (float) BulwarkMath.coolingPerSecond(temperature(), lastAmbient, coolingCoefficient()),
                        (float) BulwarkConfig.get(BulwarkConfig.BAND_HOT), (float) BulwarkConfig.get(BulwarkConfig.BAND_OVERHEAT),
                        (float) BulwarkConfig.get(BulwarkConfig.HOT_INTEGRITY_PENALTY), heatCause),
                offsetBytes(), shape.offsetLock() == null ? "" : shape.offsetLock(), energyReport(), wardReport(now));
    }

    public com.en001.bulwark.network.FieldReport.Energy energyReport() {
        double secs = reserveSeconds();
        return new com.en001.bulwark.network.FieldReport.Energy((float) Math.max(0.0, lastUpkeep), (float) Math.max(0.0, burnAvg),
                (float) Math.max(0.0, feInAvg), (float) (fullDrawPerTick() - Math.max(0.0, burnFull)), (float) Math.max(0.0, burnFull),
                Double.isInfinite(secs) ? -1f : (float) secs,
                (float) runningPower(), (float) brownoutSize, (byte) brownoutGates, (byte) brownout().ordinal(), brownout != null,
                (byte) pulsePriority.ordinal(), governing, (byte) kineticFlags,
                (byte) protocol.chosen().ordinal(), (byte) protocol.running().ordinal(), protocol.changing(protocolTick),
                (float) secondsToFall(), (float) secondsToOverheat());
    }

    private float[] areaTable = new float[0];
    private long areaTableVersion = Long.MIN_VALUE;
    private String areaTableType = null;

    private float[] areaTable() {
        if (areaTableVersion != shape.version() || !shape.typeId().equals(areaTableType)) {
            areaTableVersion = shape.version();
            areaTableType = shape.typeId();
            float[] t = new float[com.en001.bulwark.shape.SizeRange.TABLE_POINTS];
            boolean any = false;
            for (int i = 0; i < t.length; i++) {
                double a = shape.areaAt(com.en001.bulwark.shape.SizeRange.tableSize(i));
                t[i] = (float) a;
                any |= Double.isFinite(a);
            }
            areaTable = any ? t : new float[0];
        }
        return areaTable;
    }

    private IntegrityBreakdown integrityBreakdown() {
        double heat = band.ordinal() >= HeatBand.HOT.ordinal()
                ? 1.0 - BulwarkConfig.get(BulwarkConfig.HOT_INTEGRITY_PENALTY) : 1.0;
        double pool = matrixHealth * BulwarkConfig.get(BulwarkConfig.INTEGRITY_PER_MATRIX);
        if (generatorClass != null) {
            pool += generatorClass.baseIntegrity();
        }
        return new IntegrityBreakdown(pool,
                BulwarkMath.integrityFeedMultiplier(resonance, BulwarkConfig.get(BulwarkConfig.RESONANT_INTEGRITY)),
                CrystalUses.integrityMultiplier(frequencyKey), heat, tm(ShieldTypeDef::integrity), powerIntegrity());
    }

    private static byte collapseReasonCode(String reason) {
        return switch (reason) {
            case "depleted" -> com.en001.bulwark.network.FieldReport.COLLAPSE_DEPLETED;
            case "unpowered" -> com.en001.bulwark.network.FieldReport.COLLAPSE_UNPOWERED;
            case "overheat" -> com.en001.bulwark.network.FieldReport.COLLAPSE_OVERHEAT;
            default -> com.en001.bulwark.network.FieldReport.COLLAPSE_UNKNOWN;
        };
    }

    public int slotsUsed() {
        return slotsUsed;
    }

    public int slotLimit() {
        return slotLimit;
    }

    public List<AssemblyScanner.IgnoredModule> ignoredModules() {
        return ignoredModules;
    }

    private boolean sendSectors() {
        return (sectorMode() && maxIntegrity > 0) || gateMask() != 0 || !sectorStylesText().isEmpty();
    }

    private int sectorHash() {
        if (!sendSectors()) {
            return 0;
        }
        if (!sectorMode() || maxIntegrity <= 0) {
            return 7919 * (gateMask() + 1) + sectorStylesText().hashCode();
        }
        ensureSectors();
        int h = (sectors.downMask() | gateMask() << 6) + 1;
        for (int i = 0; i < SectorModel.COUNT; i++) {
            h = h * 31 + (int) (sectors.fill(i) * 40);
        }
        return h;
    }

    private byte sectorDownByte() {
        if (!sendSectors()) {
            return 0;
        }
        int fore = 0;
        if (lensAim != null) {
            fore = switch (lensAim) {
                case EAST -> 1;
                case SOUTH -> 2;
                case WEST -> 3;
                default -> 0;
            };
        }
        int open = (sectorMode() && maxIntegrity > 0 ? sectors.downMask() : 0) | gateMask();
        return (byte) (open | (fore << 6));
    }

    private byte[] sectorFillBytes() {
        if (!sendSectors()) {
            return new byte[0];
        }
        byte[] b = new byte[SectorModel.COUNT];
        boolean real = sectorMode() && maxIntegrity > 0;
        for (int i = 0; i < SectorModel.COUNT; i++) {
            b[i] = real ? (byte) Math.round(Math.max(0, Math.min(1, sectors.fill(i))) * 255) : (byte) 255;
        }
        return b;
    }

    private byte weakZoneId() {
        ShieldTypeDef t = shape.def();
        return t == null || t.weakZone() == null || t.weakMul() <= 1.0 ? -1 : (byte) t.weakZone().ordinal();
    }

    private byte typeFlags() {
        ShieldTypeDef t = shape.def();
        int fizzleBit = fizzle ? CoreStatusPayload.TYPE_FIZZLE : 0;
        if (t == null) {
            return (byte) fizzleBit;
        }
        return (byte) (fizzleBit | (t.porous() ? CoreStatusPayload.TYPE_POROUS : 0) | (shape.reflects() ? CoreStatusPayload.TYPE_REFLECT : 0)
                | (t.layered() ? CoreStatusPayload.TYPE_LAYERED : 0) | (shape.outerSpent() ? CoreStatusPayload.TYPE_OUTER_SPENT : 0));
    }

    private byte shapeKind() {
        ShapeSpec s = shape.spec();
        return s == null || s.kind() == com.en001.bulwark.shape.ShapeKind.HULL ? CoreStatusPayload.NO_SHAPE : (byte) s.kind().ordinal();
    }

    private float[] shapeParams() {
        ShapeSpec s = shape.spec();
        return s == null ? new float[0] : s.toArray();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Schema", SCHEMA);
        t.putDouble("Integrity", integrity);
        t.putDouble("Fc", fcStored);
        perkState.save(t);
        if (!Double.isNaN(temperature)) {
            t.putDouble("Temp", temperature);
        }
        t.putInt("Lockout", lockoutTicks);
        if (!Double.isNaN(ownShare)) {
            t.putDouble("FleetShare", ownShare);
        }
        t.putInt("ColdStart", coldStartTicks);
        t.putInt("Transit", transitTicks);
        t.putDouble("Resonance", resonance);
        t.put("Collapses", new LongArrayTag(collapseTimes));
        t.putByte("LastCollapseReason", lastCollapseReason);
        t.putInt("TotalCollapses", totalCollapses);
        t.putLong("RescuedAt", rescuedAt);
        if (pendingSectorFill != null || maxIntegrity > 0) {
            double[] f = pendingSectorFill != null ? pendingSectorFill : sectors.fills();
            int[] q = new int[SectorModel.COUNT];
            for (int i = 0; i < q.length; i++) {
                q[i] = (int) Math.round(Math.max(0, Math.min(1, f[i])) * 10000);
            }
            t.putIntArray("SectorFill", q);
            t.putInt("SectorDown", pendingSectorFill != null ? pendingSectorDown : sectors.downMask());
        }
        if (gateMask != 0) {
            t.putInt("Gates", gateMask);
        }
        if (power != 1.0) {
            t.putDouble("Power", power);
        }
        if (Double.isFinite(classRadius)) {
            t.putDouble("ClassRadius", classRadius);
        }
        if (feStored > 0) {
            t.putDouble("FeStored", feStored);
        }
        if (energyShortTicks > 0) {
            t.putInt("EnergyShortTicks", energyShortTicks);
        }
        if (tuning != Tuning.BALANCED) {
            t.putString("Tuning", tuning.id());
        }
        if (brownout != null) {
            t.putString("Brownout", brownout.id());
        }
        if (wardPos != null) {
            t.putLong("WardPos", wardPos.asLong());
            t.putDouble("WardStore", wardStore);
            t.putBoolean("WardHolding", wardHolding);
        }
        if (protocol.chosen() != Protocol.BALANCED || protocol.running() != Protocol.BALANCED) {
            t.putString("Protocol", protocol.chosen().id());
            t.putString("ProtocolNow", protocol.running().id());
            t.putLong("ProtocolReady", protocol.readyAt());
        }
        if (pulsePriority != EnergyBudget.PulsePriority.BALANCED) {
            t.putString("PulsePriority", pulsePriority.id());
        }
        if (multiCore != MultiCore.INDEPENDENT) {
            t.putString("MultiCore", multiCore.id());
        }
        if (overcharge > 0) {
            t.putDouble("Overcharge", overcharge);
        }
        if (fizzle) {
            t.putBoolean("Fizzle", true);
        }
        if (!linkedFrequency.isEmpty()) {
            t.putString("LinkedFrequency", linkedFrequency);
        }
        config.save(t);
        t.putBoolean("OuterSpent", shape.outerSpent());
        return t;
    }

    public void load(CompoundTag t) {
        integrity = BulwarkMath.storedAmount(t.getDouble("Integrity"));
        fcStored = BulwarkMath.storedAmount(t.getDouble("Fc"));
        temperature = t.contains("Temp") && Double.isFinite(t.getDouble("Temp")) ? t.getDouble("Temp") : Double.NaN;
        lockoutTicks = Math.clamp(t.getInt("Lockout"), 0, MAX_SAVED_WAIT);
        coldStartTicks = Math.clamp(t.getInt("ColdStart"), 0, MAX_SAVED_WAIT);
        ownShare = t.contains("FleetShare") ? BulwarkMath.clamp(BulwarkMath.storedAmount(t.getDouble("FleetShare")), 0, 1) : Double.NaN;
        perkState.load(t);
        transitTicks = Math.clamp(t.getInt("Transit"), 0, MAX_SAVED_WAIT);
        resonance = BulwarkMath.clamp(BulwarkMath.storedAmount(t.getDouble("Resonance")), 0.0, 1.0);
        collapseTimes = t.getLongArray("Collapses");
        lastCollapseReason = t.contains("LastCollapseReason")
                ? t.getByte("LastCollapseReason") : com.en001.bulwark.network.FieldReport.COLLAPSE_NONE;
        totalCollapses = t.getInt("TotalCollapses");
        rescuedAt = t.contains("RescuedAt") ? Math.max(Long.MIN_VALUE / 2, t.getLong("RescuedAt")) : Long.MIN_VALUE / 2;
        if (t.contains("SectorFill")) {
            int[] q = t.getIntArray("SectorFill");
            pendingSectorFill = new double[SectorModel.COUNT];
            for (int i = 0; i < SectorModel.COUNT; i++) {
                pendingSectorFill[i] = i < q.length ? BulwarkMath.clamp(q[i] / 10000.0, 0.0, 1.0) : 1.0;
            }
            pendingSectorDown = t.getInt("SectorDown");
        }
        gateMask = t.getInt("Gates") & 0x3F;
        double savedPower = t.contains("Power") ? t.getDouble("Power") : 1.0;
        power = generatorClass != null ? generatorClass.clampStrength(savedPower) : EnergyModel.clampPower(savedPower);
        classRadius = t.contains("ClassRadius") ? t.getDouble("ClassRadius") : Double.NaN;
        feStored = BulwarkMath.storedAmount(t.getDouble("FeStored"));
        energyShortTicks = Math.clamp(t.getInt("EnergyShortTicks"), 0,
                BulwarkConfig.get(BulwarkConfig.ENERGY_STARVE_GRACE_TICKS) + 1);
        tuning = Tuning.BALANCED;
        for (Tuning v : Tuning.values()) {
            if (v.id().equals(t.getString("Tuning"))) {
                tuning = v;
            }
        }
        brownout = t.contains("Brownout") ? EnergyBudget.Brownout.parse(t.getString("Brownout"), null) : null;
        wardPos = t.contains("WardPos") ? BlockPos.of(t.getLong("WardPos")) : null;
        wardStore = BulwarkMath.storedAmount(t.getDouble("WardStore"));
        wardHolding = wardPos != null && t.getBoolean("WardHolding");
        wardSeen = NOT_SEEN;
        protocol.load(t.getString("Protocol"), t.getString("ProtocolNow"), t.contains("ProtocolReady") ? t.getLong("ProtocolReady") : Long.MIN_VALUE / 2);
        pulsePriority = EnergyBudget.PulsePriority.parse(t.getString("PulsePriority"), EnergyBudget.PulsePriority.BALANCED);
        multiCore = "shared".equals(t.getString("MultiCore")) ? MultiCore.SHARED : MultiCore.INDEPENDENT;
        overcharge = BulwarkMath.storedAmount(t.getDouble("Overcharge"));
        fizzle = t.getBoolean("Fizzle");
        linkedFrequency = t.getString("LinkedFrequency");
        loadedSchema = t.getInt("Schema");
        config = FieldConfig.load(t);
        shape.setOuterSpent(t.getBoolean("OuterSpent"));
        lastScanTick = Long.MIN_VALUE;
        nextScanTick = Long.MIN_VALUE;
    }

    public static CoreAssembly of(ServerLevel level, BlockPos core) {
        if (core != null && level.getBlockEntity(core) instanceof BulwarkCoreHolder h) {
            return h.bulwark$assembly();
        }
        return null;
    }
}
