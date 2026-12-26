package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class ShotState {
    static final int CAPACITY = 2048;
    private static final int MAX_DENIAL_CORES = 16, MAX_BOUNCED_ON = 16;

    private static final LinkedHashMap<Integer, ShotState> STATES = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, ShotState> eldest) {
            return size() > CAPACITY;
        }
    };

    int reflections;
    int bounces;
    private Map<BlockPos, Long> bouncedOn;
    boolean spent;
    Vec3 reflectIn;
    String reflectType;
    float reflectDamage;
    Vec3 reflectLocal, reflectDirection;
    boolean mirrorFailed;
    boolean turnedBack;
    Vec3 impactHit, impactVel, impactNormal;
    Vec3 approachVelocity;
    BlockPos impactCore;
    long impactTick = Long.MIN_VALUE;
    long discardingReflectTick = Long.MIN_VALUE;
    BlockPos discardingReflectCore;
    long rollTick = Long.MIN_VALUE;
    double roll;
    private Set<BlockPos> outboundDenialCores;

    private ShotState() {
    }

    static ShotState get(int id) {
        return STATES.get(id);
    }

    static ShotState of(int id) {
        return STATES.computeIfAbsent(id, k -> new ShotState());
    }

    static void forget(int id) {
        STATES.remove(id);
    }

    static int size() {
        return STATES.size();
    }

    void bounced(BlockPos core, long until) {
        if (bouncedOn == null || bouncedOn.size() >= MAX_BOUNCED_ON) {
            bouncedOn = new java.util.HashMap<>(4);
        }
        bouncedOn.put(core.immutable(), until);
    }

    boolean rollingOn(BlockPos core, long now) {
        Long until = bouncedOn == null ? null : bouncedOn.get(core);
        return until != null && (spent || now <= until);
    }

    void useSegment(Vec3 move, Vec3 flown) {
        if (impactVel == null || move.lengthSqr() == 0) {
            return;
        }
        approachVelocity = flown.lengthSqr() == 0 ? impactVel : flown.scale(impactVel.length() / flown.length());
        impactVel = move;
        lastNormal = CannonShells.outward(impactNormal, move);
        if (reflectIn != null) {
            reflectIn = approachVelocity;
        }
    }

    boolean firstOutboundDenial(BlockPos core) {
        if (outboundDenialCores == null) {
            outboundDenialCores = new HashSet<>(2);
        }
        return outboundDenialCores.size() < MAX_DENIAL_CORES && outboundDenialCores.add(core.immutable());
    }

    public static void clear() {
        STATES.clear();
    }

    double roll(long tick, java.util.function.DoubleSupplier rng) {
        if (rollTick != tick) {
            rollTick = tick;
            roll = rng.getAsDouble();
        }
        return roll;
    }

    Vec3 lastNormal;

    void endImpact() {
        reflectIn = null;
        reflectType = null;
        reflectDamage = 0;
        reflectLocal = null;
        reflectDirection = null;
        mirrorFailed = false;
        turnedBack = false;
        impactHit = null;
        impactVel = null;
        approachVelocity = null;
        impactNormal = null;
        impactCore = null;
        impactTick = Long.MIN_VALUE;
    }
}
