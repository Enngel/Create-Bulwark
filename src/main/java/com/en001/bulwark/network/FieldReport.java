package com.en001.bulwark.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record FieldReport(short moduleUsed, short moduleLimit, byte typeLock, boolean grandfathered, List<Ignored> ignored,
                          byte collapseReason, float feMargin, float baseBurn, int payableShots, float matrixIntegrity,
                          float resonanceMultiplier, float crystalMultiplier, float heatMultiplier, float typeMultiplier,
                          float powerMultiplier, float[] areaBySize, boolean sectorsEnabled, Heat heat, byte[] offset, String offsetLock,
                          Energy energy, Ward ward) {
    public record Ward(boolean present, boolean holding, float x, float y, float z, float radius, float fill) {
        public static final Ward NONE = new Ward(false, false, 0, 0, 0, 0, 0);

        public boolean open(double px, double py, double pz) {
            double dx = px - x, dy = py - y, dz = pz - z;
            return holding && dx * dx + dy * dy + dz * dz >= radius * radius;
        }
    }

    public record Energy(float hold, float burn, float intake, float fullHold, float fullBurn, float reserveSeconds, float runningPower,
                         float sizeFactor, byte droppedSides, byte brownout, boolean brownoutSet, byte pulsePriority,
                         boolean governing, byte kinetic, byte protocol, byte protocolNow, boolean protocolChanging,
                         float fallSeconds, float overheatSeconds) {
        public Energy(float hold, float burn, float intake, float fullHold, float fullBurn, float reserveSeconds, float runningPower,
                      float sizeFactor, byte droppedSides, byte brownout, boolean brownoutSet, byte pulsePriority,
                      boolean governing, byte kinetic, byte protocol, byte protocolNow, boolean protocolChanging) {
            this(hold, burn, intake, fullHold, fullBurn, reserveSeconds, runningPower, sizeFactor, droppedSides, brownout, brownoutSet,
                    pulsePriority, governing, kinetic, protocol, protocolNow, protocolChanging, -1f, -1f);
        }

        public Energy(float hold, float burn, float intake, float fullHold, float fullBurn, float reserveSeconds, float runningPower,
                      float sizeFactor, byte droppedSides, byte brownout, boolean brownoutSet, byte pulsePriority,
                      boolean governing, byte kinetic) {
            this(hold, burn, intake, fullHold, fullBurn, reserveSeconds, runningPower, sizeFactor, droppedSides, brownout, brownoutSet,
                    pulsePriority, governing, kinetic, (byte) 0, (byte) 0, false);
        }

        public static final Energy NONE = new Energy(0, 0, 0, 0, 0, -1, 1, 1, (byte) 0, (byte) 0, false, (byte) 0, false, (byte) 0);
        public static final int KINETIC_OVERSTRESSED = 1, KINETIC_UNDERSPEED = 2;

        public float fullDraw() {
            return fullHold + fullBurn;
        }

        public float draw() {
            return hold + burn;
        }

        public float balance() {
            return intake - draw();
        }
    }

    public FieldReport(short moduleUsed, short moduleLimit, byte typeLock, boolean grandfathered, List<Ignored> ignored,
                       byte collapseReason, float feMargin, float baseBurn, int payableShots, float matrixIntegrity,
                       float resonanceMultiplier, float crystalMultiplier, float heatMultiplier, float typeMultiplier,
                       float powerMultiplier, float[] areaBySize, boolean sectorsEnabled, Heat heat, byte[] offset, String offsetLock) {
        this(moduleUsed, moduleLimit, typeLock, grandfathered, ignored, collapseReason, feMargin, baseBurn, payableShots,
                matrixIntegrity, resonanceMultiplier, crystalMultiplier, heatMultiplier, typeMultiplier, powerMultiplier, areaBySize,
                sectorsEnabled, heat, offset, offsetLock, Energy.NONE, Ward.NONE);
    }

    public FieldReport(short moduleUsed, short moduleLimit, byte typeLock, boolean grandfathered, List<Ignored> ignored,
                       byte collapseReason, float feMargin, float baseBurn, int payableShots, float matrixIntegrity,
                       float resonanceMultiplier, float crystalMultiplier, float heatMultiplier, float typeMultiplier,
                       float powerMultiplier, float[] areaBySize, boolean sectorsEnabled, Heat heat) {
        this(moduleUsed, moduleLimit, typeLock, grandfathered, ignored, collapseReason, feMargin, baseBurn, payableShots,
                matrixIntegrity, resonanceMultiplier, crystalMultiplier, heatMultiplier, typeMultiplier, powerMultiplier, areaBySize,
                sectorsEnabled, heat, new byte[3], "");
    }

    public record Heat(float effectiveFins, float coolingCoef, float coolingPerSecond, float hotAt, float overheatAt, float hotPenalty,
                       String cause) {
        public static final Heat NONE = new Heat(0, 0, 0, 90, 120, 0.2f, "");
    }

    public FieldReport(short moduleUsed, short moduleLimit, byte typeLock, boolean grandfathered, List<Ignored> ignored,
                       byte collapseReason, float feMargin, float baseBurn, int payableShots, float matrixIntegrity,
                       float resonanceMultiplier, float crystalMultiplier, float heatMultiplier, float typeMultiplier,
                       float powerMultiplier, float[] areaBySize, boolean sectorsEnabled) {
        this(moduleUsed, moduleLimit, typeLock, grandfathered, ignored, collapseReason, feMargin, baseBurn, payableShots,
                matrixIntegrity, resonanceMultiplier, crystalMultiplier, heatMultiplier, typeMultiplier, powerMultiplier, areaBySize,
                sectorsEnabled, Heat.NONE, new byte[3], "");
    }

    public FieldReport(short moduleUsed, short moduleLimit, byte typeLock, boolean grandfathered, List<Ignored> ignored,
                       byte collapseReason, float feMargin, float baseBurn, int payableShots, float matrixIntegrity,
                       float resonanceMultiplier, float crystalMultiplier, float heatMultiplier, float typeMultiplier,
                       float powerMultiplier, float[] areaBySize) {
        this(moduleUsed, moduleLimit, typeLock, grandfathered, ignored, collapseReason, feMargin, baseBurn, payableShots,
                matrixIntegrity, resonanceMultiplier, crystalMultiplier, heatMultiplier, typeMultiplier, powerMultiplier, areaBySize, false,
                Heat.NONE, new byte[3], "");
    }

    public FieldReport(short moduleUsed, short moduleLimit, byte typeLock, boolean grandfathered, List<Ignored> ignored,
                       byte collapseReason, float feMargin, float baseBurn, int payableShots, float matrixIntegrity,
                       float resonanceMultiplier, float crystalMultiplier, float heatMultiplier, float typeMultiplier,
                       float powerMultiplier) {
        this(moduleUsed, moduleLimit, typeLock, grandfathered, ignored, collapseReason, feMargin, baseBurn, payableShots,
                matrixIntegrity, resonanceMultiplier, crystalMultiplier, heatMultiplier, typeMultiplier, powerMultiplier, new float[0], false,
                Heat.NONE, new byte[3], "");
    }

    public float[] areaBySize() {
        return areaBySize == null ? new float[0] : areaBySize;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof FieldReport r && moduleUsed == r.moduleUsed && moduleLimit == r.moduleLimit && typeLock == r.typeLock
                && grandfathered == r.grandfathered && java.util.Objects.equals(ignored, r.ignored) && collapseReason == r.collapseReason
                && Float.compare(feMargin, r.feMargin) == 0 && Float.compare(baseBurn, r.baseBurn) == 0 && payableShots == r.payableShots
                && Float.compare(matrixIntegrity, r.matrixIntegrity) == 0 && Float.compare(resonanceMultiplier, r.resonanceMultiplier) == 0
                && Float.compare(crystalMultiplier, r.crystalMultiplier) == 0 && Float.compare(heatMultiplier, r.heatMultiplier) == 0
                && Float.compare(typeMultiplier, r.typeMultiplier) == 0 && Float.compare(powerMultiplier, r.powerMultiplier) == 0
                && java.util.Arrays.equals(areaBySize(), r.areaBySize()) && sectorsEnabled == r.sectorsEnabled
                && java.util.Objects.equals(heat, r.heat) && java.util.Arrays.equals(offset, r.offset)
                && java.util.Objects.equals(offsetLock, r.offsetLock) && java.util.Objects.equals(energy(), r.energy());
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(moduleUsed, moduleLimit, typeLock, grandfathered, ignored, collapseReason, feMargin, baseBurn,
                payableShots, matrixIntegrity, resonanceMultiplier, crystalMultiplier, heatMultiplier, typeMultiplier, powerMultiplier)
                * 31 + java.util.Arrays.hashCode(areaBySize());
    }

    public static final int MAX_IGNORED = 16;
    public static final byte DUPLICATE = 0, OVER_LIMIT = 1, FOREIGN = 2, SURPLUS_COIL = 3, SURPLUS_FIN = 4;
    public static final byte TYPE_UNKNOWN = 0, TYPE_BY_CARD = 1, TYPE_NEEDS_LENS = 2, TYPE_NEEDS_CARD = 3;
    public static final byte COLLAPSE_NONE = 0, COLLAPSE_DEPLETED = 1, COLLAPSE_UNPOWERED = 2,
            COLLAPSE_OVERHEAT = 3, COLLAPSE_PULSE = 4, COLLAPSE_UNKNOWN = 5, COLLAPSE_RESERVE = 6;
    public static final int PAYABLE_SHOTS_UNKNOWN = -2, PAYABLE_SHOTS_FREE = -1;
    public static final FieldReport EMPTY = new FieldReport((short) 0, (short) 0, TYPE_UNKNOWN, false, List.of(),
            COLLAPSE_NONE, 0, 0, PAYABLE_SHOTS_UNKNOWN, 0, 1, 1, 1, 1, 1);

    public record Ignored(byte moduleType, byte reason, BlockPos pos) {
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeShort(moduleUsed);
        buf.writeShort(moduleLimit);
        buf.writeByte(typeLock);
        buf.writeBoolean(grandfathered);
        int n = Math.min(MAX_IGNORED, ignored.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            Ignored g = ignored.get(i);
            buf.writeByte(g.moduleType());
            buf.writeByte(g.reason());
            buf.writeBlockPos(g.pos());
        }
        buf.writeByte(collapseReason);
        buf.writeFloat(feMargin);
        buf.writeFloat(baseBurn);
        buf.writeVarInt(payableShots);
        buf.writeFloat(matrixIntegrity);
        buf.writeFloat(resonanceMultiplier);
        buf.writeFloat(crystalMultiplier);
        buf.writeFloat(heatMultiplier);
        buf.writeFloat(typeMultiplier);
        buf.writeFloat(powerMultiplier);
        float[] a = areaBySize();
        buf.writeVarInt(Math.min(32, a.length));
        for (int i = 0; i < Math.min(32, a.length); i++) {
            buf.writeFloat(a[i]);
        }
        buf.writeBoolean(sectorsEnabled);
        Heat h = heat == null ? Heat.NONE : heat;
        buf.writeFloat(h.effectiveFins());
        buf.writeFloat(h.coolingCoef());
        buf.writeFloat(h.coolingPerSecond());
        buf.writeFloat(h.hotAt());
        buf.writeFloat(h.overheatAt());
        buf.writeFloat(h.hotPenalty());
        WireText.write(buf, h.cause(), 128);
        byte[] o = offset == null || offset.length != 3 ? new byte[3] : offset;
        buf.writeBytes(o);
        WireText.write(buf, offsetLock, 16);
        Energy e = energy();
        buf.writeFloat(e.hold());
        buf.writeFloat(e.burn());
        buf.writeFloat(e.intake());
        buf.writeFloat(e.fullHold());
        buf.writeFloat(e.fullBurn());
        buf.writeFloat(e.reserveSeconds());
        buf.writeFloat(e.runningPower());
        buf.writeFloat(e.sizeFactor());
        buf.writeByte(e.droppedSides());
        buf.writeByte(e.brownout());
        buf.writeBoolean(e.brownoutSet());
        buf.writeByte(e.pulsePriority());
        buf.writeBoolean(e.governing());
        buf.writeByte(e.kinetic());
        buf.writeByte(e.protocol());
        buf.writeByte(e.protocolNow());
        buf.writeBoolean(e.protocolChanging());
        buf.writeFloat(e.fallSeconds());
        buf.writeFloat(e.overheatSeconds());
        Ward w = ward();
        buf.writeBoolean(w.present());
        if (w.present()) {
            buf.writeBoolean(w.holding());
            buf.writeFloat(w.x());
            buf.writeFloat(w.y());
            buf.writeFloat(w.z());
            buf.writeFloat(w.radius());
            buf.writeFloat(w.fill());
        }
    }

    @Override
    public Energy energy() {
        return energy == null ? Energy.NONE : energy;
    }

    @Override
    public Ward ward() {
        return ward == null ? Ward.NONE : ward;
    }

    public static FieldReport read(RegistryFriendlyByteBuf buf) {
        short used = buf.readShort();
        short limit = buf.readShort();
        byte lock = buf.readByte();
        boolean gf = buf.readBoolean();
        int n = Math.min(MAX_IGNORED, Math.max(0, buf.readVarInt()));
        List<Ignored> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            l.add(new Ignored(buf.readByte(), buf.readByte(), buf.readBlockPos()));
        }
        return new FieldReport(used, limit, lock, gf, List.copyOf(l), buf.readByte(), buf.readFloat(), buf.readFloat(),
                buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), readAreas(buf), buf.readBoolean(),
                new Heat(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readUtf(128)),
                readOffset(buf), buf.readUtf(16),
                new Energy(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readByte(), buf.readByte(), buf.readBoolean(), buf.readByte(), buf.readBoolean(),
                        buf.readByte(), buf.readByte(), buf.readByte(), buf.readBoolean(), buf.readFloat(), buf.readFloat()),
                !buf.readBoolean() ? Ward.NONE : new Ward(true, buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
    }

    private static byte[] readOffset(RegistryFriendlyByteBuf buf) {
        byte[] o = new byte[3];
        buf.readBytes(o);
        return o;
    }

    private static float[] readAreas(RegistryFriendlyByteBuf buf) {
        int n = Math.min(32, Math.max(0, buf.readVarInt()));
        float[] a = new float[n];
        for (int i = 0; i < n; i++) {
            a[i] = buf.readFloat();
        }
        return a;
    }
}
